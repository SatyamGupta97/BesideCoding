package com.example.besideCoding.assistant.retrieval;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Ranking metrics for retrieval evaluation. Ranks start at 1. */
public final class RetrievalMetrics {

    private RetrievalMetrics() {
    }

    /** Share of the relevant ids that appear in the first {@code k} results. */
    public static double recallAtK(List<String> ranked, Set<String> relevant, int k) {
        if (relevant.isEmpty()) {
            return 0;
        }
        long hits = ranked.stream().limit(k).filter(relevant::contains).count();
        return (double) hits / relevant.size();
    }

    /** 1 / rank of the first relevant id within the first {@code k} results, else 0. */
    public static double reciprocalRankAtK(List<String> ranked, Set<String> relevant, int k) {
        for (int i = 0; i < Math.min(k, ranked.size()); i++) {
            if (relevant.contains(ranked.get(i))) {
                return 1.0 / (i + 1);
            }
        }
        return 0;
    }

    /** 1 when any relevant id is in the first {@code k} results. */
    public static double hitAtK(List<String> ranked, Set<String> relevant, int k) {
        return ranked.stream().limit(k).anyMatch(relevant::contains) ? 1 : 0;
    }

    public static double mean(Collection<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }
}
