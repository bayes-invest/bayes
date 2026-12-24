package bayes.module.web.service;

import bayes.domain.calendar.ClosureCalendar;
import bayes.domain.calendar.port.HolidayRepository;
import bayes.module.web.dto.ClosureView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

import static java.time.temporal.TemporalAdjusters.firstDayOfYear;
import static java.time.temporal.TemporalAdjusters.lastDayOfYear;

@Service
@RequiredArgsConstructor
public class ClosureQueryService {

    private final HolidayRepository holidays;

    /** 휴일을 모르면 다음 접수일을 틀리게 알릴 수 있어 빈 값을 준다. */
    @Transactional(readOnly = true)
    public Optional<ClosureView> findByDate(LocalDate date) {
        ClosureCalendar calendar = ClosureCalendar.of(
                holidays.findBetween(date.with(firstDayOfYear()), date.plusYears(1).with(lastDayOfYear())));
        boolean known = calendar.covers(date.getYear())
                && (calendar.reasonFor(date).isEmpty() || calendar.nextFilingDate(date).isPresent());
        return known ? Optional.of(ClosureView.of(date, calendar)) : Optional.empty();
    }
}
