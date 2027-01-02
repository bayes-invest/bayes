package bayes.module.web.service;

import bayes.domain.stats.TypeStatLookup;
import bayes.module.web.dto.TypeStats;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class StatListChooser {

    private final TypeStatLookup lookup;

    public List<TypeStats> choose() {
        throw new UnsupportedOperationException();
    }
}
