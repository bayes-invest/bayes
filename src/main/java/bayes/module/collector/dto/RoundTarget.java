package bayes.module.collector.dto;

import java.time.LocalDate;

public record RoundTarget(LocalDate date, boolean fullSweep) {
}
