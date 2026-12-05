package com.example.besideCoding.assistant.retrieval;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.example.besideCoding.assistant.kb.KbChunk;
import com.example.besideCoding.assistant.kb.KnowledgeBase;

import lombok.extern.slf4j.Slf4j;

/**
 * Hybrid help retrieval: BM25 candidates and embedding candidates are merged with Reciprocal
 * Rank Fusion, {@code score(d) = sum 1 / (k + rank_i(d))}. RRF needs no score calibration
 * between the two retrievers, which is why it is used instead of a weighted sum.
 *
 * <p>If embeddings are unavailable (no provider configured, index not built yet, or the
 * provider fails) the retriever degrades to BM25 so the assistant keeps working.
 */
@Slf4j
public class HybridRetriever {

    private final KnowledgeBase knowledgeBase;
    private final EmbeddingClient embeddings;   // null when dense retrieval is disabled
    private final VectorStore vectorStore;      // null when dense retrieval is disabled
    private final int candidates;
    private final int rrfK;
    private final String queryPrefix;
    private final Map<String, KbChunk> byId = new HashMap<>();
    private volatile boolean denseReady;

    public HybridRetriever(KnowledgeBase knowledgeBase, EmbeddingClient embeddings, VectorStore vectorStore,
                           int candidates, int rrfK, String queryPrefix) {
        this.knowledgeBase = knowledgeBase;
        this.embeddings = embeddings;
        this.vectorStore = vectorStore;
        this.candidates = candidates;
        this.rrfK = rrfK;
        this.queryPrefix = queryPrefix == null ? "" : queryPrefix;
        knowledgeBase.chunks().forEach(chunk -> byId.put(chunk.id(), chunk));
    }

    /** Embeds every chunk into the vector store. Safe to call again; it upserts. */
    public void buildIndex(String documentPrefix) {
        if (embeddings == null || vectorStore == null) {
            return;
        }
        List<KbChunk> chunks = knowledgeBase.chunks();
        String prefix = documentPrefix == null ? "" : documentPrefix;
        List<float[]> vectors = embeddings.embed(chunks.stream().map(c -> prefix + c.embeddingText()).toList());
        vectorStore.upsert(chunks.stream().map(KbChunk::id).toList(), vectors,
                chunks.stream().map(KbChunk::embeddingText).toList());
        denseReady = true;
        log.info("Assistant dense index ready: {} chunks in the {} vector store", chunks.size(), vectorStore.name());
    }

    public boolean isDenseReady() {
        return denseReady;
    }

    public String vectorStoreName() {
        return vectorStore == null ? "none" : vectorStore.name();
    }

    public List<KbChunk> search(String query, int limit, RetrievalMode mode) {
        if (mode == RetrievalMode.LEXICAL || !denseReady) {
            return knowledgeBase.search(query, limit);
        }
        List<KbChunk> dense;
        try {
            dense = denseSearch(query, mode == RetrievalMode.DENSE ? limit : candidates);
        } catch (RuntimeException ex) {
            log.warn("Dense retrieval failed, falling back to BM25: {}", ex.getMessage());
            return knowledgeBase.search(query, limit);
        }
        if (mode == RetrievalMode.DENSE) {
            return dense;
        }
        return fuse(List.of(knowledgeBase.search(query, candidates), dense), rrfK, limit);
    }

    private List<KbChunk> denseSearch(String query, int k) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<KbChunk> result = new ArrayList<>();
        for (VectorStore.Match match : vectorStore.query(embeddings.embed(queryPrefix + query), k)) {
            KbChunk chunk = byId.get(match.id());
            if (chunk != null) {
                result.add(chunk);
            }
        }
        return result;
    }

    /** Reciprocal Rank Fusion of several ranked lists (rank starts at 1). */
    static List<KbChunk> fuse(List<List<KbChunk>> rankings, int k, int limit) {
        Map<String, Double> scores = new HashMap<>();
        Map<String, KbChunk> chunks = new LinkedHashMap<>();
        for (List<KbChunk> ranking : rankings) {
            for (int rank = 0; rank < ranking.size(); rank++) {
                KbChunk chunk = ranking.get(rank);
                scores.merge(chunk.id(), 1.0 / (k + rank + 1), Double::sum);
                chunks.putIfAbsent(chunk.id(), chunk);
            }
        }
        return chunks.values().stream()
                .sorted(Comparator.comparingDouble((KbChunk c) -> scores.get(c.id())).reversed())
                .limit(limit)
                .toList();
    }
}
