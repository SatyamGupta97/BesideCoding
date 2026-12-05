package com.example.besideCoding.assistant.retrieval;

import java.util.List;

/** Turns text into dense vectors. Implementations must return one vector per input, in order. */
public interface EmbeddingClient {

    List<float[]> embed(List<String> texts);

    default float[] embed(String text) {
        return embed(List.of(text)).get(0);
    }
}
