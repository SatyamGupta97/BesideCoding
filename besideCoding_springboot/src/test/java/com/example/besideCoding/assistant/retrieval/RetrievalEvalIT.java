package com.example.besideCoding.assistant.retrieval;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import com.example.besideCoding.assistant.kb.KbChunk;
import com.example.besideCoding.assistant.kb.KnowledgeBase;
import com.example.besideCoding.assistant.kb.KnowledgeBaseTestSupport;

/**
 * Compares BM25, dense and hybrid retrieval on the labelled help queries with a real embedding
 * model, and writes the table to target/retrieval-eval.md.
 *
 * <pre>
 * EVAL_EMBEDDING_BASE_URL=http://localhost:11434/v1 EVAL_EMBEDDING_MODEL=nomic-embed-text \
 * EVAL_QUERY_PREFIX="search_query: " EVAL_DOCUMENT_PREFIX="search_document: " \
 * EVAL_CHROMA_URL=http://localhost:8000 ./mvnw test -Dtest=RetrievalEvalIT
 * </pre>
 * EVAL_EMBEDDING_API_KEY is needed for hosted providers; EVAL_CHROMA_URL is optional.
 */
@EnabledIfEnvironmentVariable(named = "EVAL_EMBEDDING_BASE_URL", matches = ".+")
class RetrievalEvalIT {

    private static final int K = 5;

    @Test
    void compareRetrievers() throws Exception {
        KnowledgeBase kb = KnowledgeBaseTestSupport.loaded();
        List<RetrievalEvaluation.Case> cases = RetrievalEvaluation.loadCases();
        String model = env("EVAL_EMBEDDING_MODEL", "text-embedding-3-small");
        EmbeddingClient embeddings = new OpenAiEmbeddingClient(
                env("EVAL_EMBEDDING_BASE_URL", ""), env("EVAL_EMBEDDING_API_KEY", ""), model);
        String queryPrefix = env("EVAL_QUERY_PREFIX", "");
        String documentPrefix = env("EVAL_DOCUMENT_PREFIX", "");

        List<RetrievalEvaluation.Report> reports = new ArrayList<>();
        reports.add(RetrievalEvaluation.evaluate("BM25", cases, ids(q -> kb.search(q, K)), K));

        HybridRetriever memory = new HybridRetriever(kb, embeddings, new InMemoryVectorStore(), 20, 60, queryPrefix);
        memory.buildIndex(documentPrefix);
        reports.add(RetrievalEvaluation.evaluate("Dense (" + model + ")", cases,
                ids(q -> memory.search(q, K, RetrievalMode.DENSE)), K));
        reports.add(RetrievalEvaluation.evaluate("Hybrid BM25 + dense (RRF)", cases,
                ids(q -> memory.search(q, K, RetrievalMode.HYBRID)), K));

        String chromaUrl = env("EVAL_CHROMA_URL", "");
        if (!chromaUrl.isBlank()) {
            HybridRetriever chroma = new HybridRetriever(kb, embeddings,
                    new ChromaVectorStore(chromaUrl, "default_tenant", "default_database", "besidecoding-eval"),
                    20, 60, queryPrefix);
            chroma.buildIndex(documentPrefix);
            reports.add(RetrievalEvaluation.evaluate("Hybrid via ChromaDB", cases,
                    ids(q -> chroma.search(q, K, RetrievalMode.HYBRID)), K));
        }

        StringBuilder table = new StringBuilder(RetrievalEvaluation.TABLE_HEADER).append('\n');
        reports.forEach(r -> table.append(r.row()).append('\n'));
        StringBuilder misses = new StringBuilder();
        reports.forEach(r -> misses.append("- ").append(r.name()).append(": ").append(r.misses()).append('\n'));

        String markdown = "# Help retrieval evaluation\n\n"
                + cases.size() + " labelled queries, k = " + K + ", embedding model `" + model + "`.\n\n"
                + table + "\nMisses (no relevant chunk in the top " + K + "):\n" + misses;
        Files.writeString(Path.of("target", "retrieval-eval.md"), markdown);
        System.out.println(markdown);
    }

    private static Function<String, List<String>> ids(Function<String, List<KbChunk>> retriever) {
        return query -> retriever.apply(query).stream().map(KbChunk::id).toList();
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null ? fallback : value;
    }
}
