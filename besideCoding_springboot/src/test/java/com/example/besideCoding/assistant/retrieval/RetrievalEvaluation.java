package com.example.besideCoding.assistant.retrieval;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Runs a retriever over the labelled help queries and reports Recall@k and MRR@k. */
final class RetrievalEvaluation {

    record Case(String query, Set<String> relevant) {
    }

    record Report(String name, int k, int queries, double recall, double mrr, double hitRate, List<String> misses) {
        String row() {
            return String.format("| %-28s | %d | %.3f | %.3f | %.3f |", name, queries, recall, mrr, hitRate);
        }
    }

    static final String TABLE_HEADER = "| Retriever                    | Queries | Recall@5 | MRR@5 | Hit@5 |\n"
            + "|------------------------------|---------|----------|-------|-------|";

    private RetrievalEvaluation() {
    }

    static List<Case> loadCases() {
        try (InputStream input = RetrievalEvaluation.class.getResourceAsStream("/assistant/eval/help-retrieval.json")) {
            JsonNode root = new ObjectMapper().readTree(input);
            List<Case> cases = new ArrayList<>();
            for (JsonNode node : root.path("cases")) {
                Set<String> relevant = new LinkedHashSet<>();
                node.path("relevant").forEach(id -> relevant.add(id.asText()));
                cases.add(new Case(node.path("query").asText(), relevant));
            }
            return cases;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not load the evaluation set", ex);
        }
    }

    static Report evaluate(String name, List<Case> cases, Function<String, List<String>> retriever, int k) {
        List<Double> recall = new ArrayList<>();
        List<Double> rr = new ArrayList<>();
        List<Double> hits = new ArrayList<>();
        List<String> misses = new ArrayList<>();
        for (Case c : cases) {
            List<String> ranked = retriever.apply(c.query());
            recall.add(RetrievalMetrics.recallAtK(ranked, c.relevant(), k));
            rr.add(RetrievalMetrics.reciprocalRankAtK(ranked, c.relevant(), k));
            double hit = RetrievalMetrics.hitAtK(ranked, c.relevant(), k);
            hits.add(hit);
            if (hit == 0) {
                misses.add(c.query());
            }
        }
        return new Report(name, k, cases.size(), RetrievalMetrics.mean(recall), RetrievalMetrics.mean(rr),
                RetrievalMetrics.mean(hits), misses);
    }
}
