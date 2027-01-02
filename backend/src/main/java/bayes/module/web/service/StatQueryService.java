package bayes.module.web.service;

import bayes.module.web.dto.StatListView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StatQueryService {

    private final StatListChooser statChooser;

    public StatListView findAll() {
        return StatListView.from(statChooser.choose());
    }
}
