package bayes.module.web.dto;

import bayes.domain.stats.StatChoice;

/** 표본이 모자란 기간은 choice가 null이고 sampleN은 전체 시장의 표본 수다. */
public record WindowStat(int win, StatChoice choice, int sampleN) {
}
