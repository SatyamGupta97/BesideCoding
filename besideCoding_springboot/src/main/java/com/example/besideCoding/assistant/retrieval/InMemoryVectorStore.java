package com.example.besideCoding.assistant.retrieval;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Exact cosine search held in memory. Fine for a help corpus of a few dozen chunks. */
public class InMemoryVectorStore implements VectorStore {

    private final Map<String, float[]> vectors = new ConcurrentHashMap<>();

    @Override
    public void upsert(List<String> ids, List<float[]> embeddings, List<String> documents) {
        for (int i = 0; i < ids.size(); i++) {
            vectors.put(ids.get(i), normalize(embeddings.get(i)));
        }
    }

    @Override
    public List<Match> query(float[] vector, int k) {
        float[] query = normalize(vector);
        List<Match> matches = new ArrayList<>();
        vectors.forEach((id, candidate) -> matches.add(new Match(id, dot(query, candidate))));
        matches.sort(Comparator.comparingDouble(Match::score).reversed());
        return matches.subList(0, Math.min(k, matches.size()));
    }

    @Override
    public int size() {
        return vectors.size();
    }

    @Override
    public String name() {
        return "memory";
    }

    static float[] normalize(float[] vector) {
        double norm = 0;
        for (float value : vector) {
            norm += value * value;
        }
        norm = Math.sqrt(norm);
        float[] result = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            result[i] = norm == 0 ? 0 : (float) (vector[i] / norm);
        }
        return result;
    }

    private static double dot(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }
}
