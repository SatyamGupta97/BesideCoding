package com.example.besideCoding.assistant.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Talks to a real ChromaDB server: EVAL_CHROMA_URL=http://localhost:8000 ./mvnw test -Dtest=ChromaVectorStoreIT */
@EnabledIfEnvironmentVariable(named = "EVAL_CHROMA_URL", matches = ".+")
class ChromaVectorStoreIT {

    @Test
    void upsertCountAndNearestNeighbour() {
        ChromaVectorStore store = new ChromaVectorStore(System.getenv("EVAL_CHROMA_URL"),
                "default_tenant", "default_database", "it-" + UUID.randomUUID());

        store.upsert(List.of("x", "y", "z"),
                List.of(new float[] {1, 0, 0}, new float[] {0, 1, 0}, new float[] {0, 0, 1}),
                List.of("doc x", "doc y", "doc z"));
        store.upsert(List.of("y"), List.<float[]>of(new float[] {0, 1, 0}), List.of("doc y again"));

        assertThat(store.size()).isEqualTo(3);
        List<VectorStore.Match> matches = store.query(new float[] {0.1f, 0.9f, 0}, 2);
        assertThat(matches).extracting(VectorStore.Match::id).containsExactly("y", "x");
        assertThat(matches.get(0).score()).isGreaterThan(matches.get(1).score());
    }
}
