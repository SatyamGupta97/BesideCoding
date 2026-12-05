package com.example.besideCoding.assistant.retrieval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class RetrievalMetricsTest {

    private final List<String> ranked = List.of("a", "b", "c", "d", "e", "f");

    @Test
    void recallCountsRelevantIdsInsideTheCutOff() {
        assertThat(RetrievalMetrics.recallAtK(ranked, Set.of("b", "f"), 5)).isEqualTo(0.5);
        assertThat(RetrievalMetrics.recallAtK(ranked, Set.of("b", "f"), 6)).isEqualTo(1.0);
        assertThat(RetrievalMetrics.recallAtK(ranked, Set.of(), 5)).isZero();
    }

    @Test
    void reciprocalRankUsesTheFirstRelevantHit() {
        assertThat(RetrievalMetrics.reciprocalRankAtK(ranked, Set.of("c", "a"), 5)).isEqualTo(1.0);
        assertThat(RetrievalMetrics.reciprocalRankAtK(ranked, Set.of("c"), 5)).isCloseTo(1.0 / 3, within(1e-9));
        assertThat(RetrievalMetrics.reciprocalRankAtK(ranked, Set.of("f"), 5)).isZero();
    }

    @Test
    void hitRateIsBinary() {
        assertThat(RetrievalMetrics.hitAtK(ranked, Set.of("e"), 5)).isEqualTo(1.0);
        assertThat(RetrievalMetrics.hitAtK(ranked, Set.of("z"), 5)).isZero();
    }
}
