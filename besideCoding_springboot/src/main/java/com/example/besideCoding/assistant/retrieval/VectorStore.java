package com.example.besideCoding.assistant.retrieval;

import java.util.List;

/** Nearest-neighbour search over chunk embeddings. */
public interface VectorStore {

    /** Inserts or replaces vectors; {@code ids}, {@code vectors} and {@code documents} align by index. */
    void upsert(List<String> ids, List<float[]> vectors, List<String> documents);

    /** Ids of the {@code k} closest vectors, most similar first. */
    List<Match> query(float[] vector, int k);

    int size();

    String name();

    record Match(String id, double score) {
    }
}
