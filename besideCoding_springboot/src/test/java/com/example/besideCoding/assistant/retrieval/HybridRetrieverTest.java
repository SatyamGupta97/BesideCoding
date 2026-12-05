package com.example.besideCoding.assistant.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.example.besideCoding.assistant.kb.KbChunk;
import com.example.besideCoding.assistant.kb.KnowledgeBase;
import com.example.besideCoding.assistant.kb.KnowledgeBaseTestSupport;

class HybridRetrieverTest {

    private static KnowledgeBase kb;

    @BeforeAll
    static void load() {
        kb = KnowledgeBaseTestSupport.loaded();
    }

    private static KbChunk chunk(String id) {
        String[] parts = id.split("#");
        return new KbChunk(parts[0], parts[1], "body");
    }

    @Test
    void reciprocalRankFusionRewardsAgreementBetweenRetrievers() {
        List<KbChunk> lexical = List.of(chunk("A#1"), chunk("B#1"), chunk("C#1"));
        List<KbChunk> dense = List.of(chunk("C#1"), chunk("B#1"), chunk("D#1"));

        List<KbChunk> fused = HybridRetriever.fuse(List.of(lexical, dense), 60, 4);

        // B is 2nd in both lists, C is 3rd + 1st: both beat items that only one retriever found.
        assertThat(fused).extracting(KbChunk::id).startsWith("C#1", "B#1").contains("A#1", "D#1");
    }

    @Test
    void withoutEmbeddingsTheRetrieverIsPureBm25() {
        HybridRetriever retriever = new HybridRetriever(kb, null, null, 20, 60, "");
        assertThat(retriever.isDenseReady()).isFalse();
        assertThat(retriever.search("change profile picture", 4, RetrievalMode.HYBRID))
                .isEqualTo(kb.search("change profile picture", 4));
    }

    @Test
    void denseAndHybridModesUseTheVectorStoreOnceIndexed() {
        HybridRetriever retriever = new HybridRetriever(kb, new HashingEmbeddings(), new InMemoryVectorStore(), 20, 60, "");
        retriever.buildIndex("");

        assertThat(retriever.isDenseReady()).isTrue();
        assertThat(retriever.search("avatar profile picture upload", 5, RetrievalMode.DENSE)).isNotEmpty();
        assertThat(retriever.search("avatar profile picture upload", 5, RetrievalMode.HYBRID))
                .extracting(KbChunk::id).contains("Profile#Changing your profile picture");
    }

    @Test
    void aFailingEmbeddingProviderFallsBackToBm25() {
        HashingEmbeddings flaky = new HashingEmbeddings();
        HybridRetriever retriever = new HybridRetriever(kb, flaky, new InMemoryVectorStore(), 20, 60, "");
        retriever.buildIndex("");
        flaky.fail = true;

        assertThat(retriever.search("join a contest", 4, RetrievalMode.HYBRID))
                .isEqualTo(kb.search("join a contest", 4));
    }

    /**
     * Test double only: a deterministic bag-of-words hash, not a semantic model. It exercises the
     * dense code path without a network call. Real numbers come from RetrievalEvalIT.
     */
    static final class HashingEmbeddings implements EmbeddingClient {
        boolean fail;

        @Override
        public List<float[]> embed(List<String> texts) {
            if (fail) {
                throw new IllegalStateException("provider down");
            }
            return texts.stream().map(HashingEmbeddings::vector).toList();
        }

        private static float[] vector(String text) {
            float[] v = new float[256];
            for (String token : KnowledgeBase.tokenize(text.toLowerCase(Locale.ROOT))) {
                v[Math.floorMod(token.hashCode(), v.length)] += 1;
            }
            return v;
        }
    }
}
