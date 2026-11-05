package bayes.module.collector.dto;

import bayes.domain.disclosure.RawDisclosure;

import java.util.List;

public record PageStep(List<RawDisclosure> toRegister, boolean hasNext) {
}
