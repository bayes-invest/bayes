package bayes.app.batch.holiday;

import bayes.domain.calendar.Holiday;
import bayes.domain.calendar.port.HolidayRepository;
import bayes.domain.calendar.port.HolidaySource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.time.LocalDate;
import java.util.List;

/** 기준일의 해와 다음 해의 공휴일을 받은 것으로 바꾼다 (REQ-DATA-16). 받지 못하면 저장된 휴일을 그대로 둔다. */
@Slf4j
@RequiredArgsConstructor
public class HolidayTasklet implements Tasklet {

    static final String PARAM_DATE = "date";

    private final HolidaySource source;
    private final HolidayRepository repository;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        int year = LocalDate.parse((String) chunkContext.getStepContext().getJobParameters().get(PARAM_DATE))
                .getYear();
        List<Holiday> thisYear = source.fetch(year);
        List<Holiday> nextYear = source.fetch(year + 1);

        repository.replaceYear(year, thisYear);
        repository.replaceYear(year + 1, nextYear);
        log.info("holidays year={} count={} next={}", year, thisYear.size(), nextYear.size());
        return RepeatStatus.FINISHED;
    }
}
