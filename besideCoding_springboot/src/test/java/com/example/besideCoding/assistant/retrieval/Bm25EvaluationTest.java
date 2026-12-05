package com.example.besideCoding.assistant.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.besideCoding.assistant.kb.KbChunk;
import com.example.besideCoding.assistant.kb.KnowledgeBase;
import com.example.besideCoding.assistant.kb.KnowledgeBaseTestSupport;

/**
 * Offline regression gate for the lexical retriever: runs on every build, needs no network.
 * Dense and hybrid numbers need an embedding model, see RetrievalEvalIT.
 */
class Bm25EvaluationTest {

    @Test
    void bm25MeetsTheRecallFloorOnTheLabelledSet() {
        KnowledgeBase kb = KnowledgeBaseTestSupport.loaded();
        List<RetrievalEvaluation.Case> cases = RetrievalEvaluation.loadCases();

        RetrievalEvaluation.Report report = RetrievalEvaluation.evaluate("BM25", cases,
                query -> kb.search(query, 5).stream().map(KbChunk::id).toList(), 5);

        System.out.println(RetrievalEvaluation.TABLE_HEADER + "\n" + report.row());
        System.out.println("BM25 misses: " + report.misses());

        assertThat(cases).hasSizeGreaterThanOrEqualTo(30);
        assertThat(report.recall()).isGreaterThanOrEqualTo(BM25_RECALL_FLOOR);
        assertThat(report.mrr()).isGreaterThanOrEqualTo(BM25_MRR_FLOOR);
    }

    // Set slightly below the measured values so the test catches regressions, not noise.
    static final double BM25_RECALL_FLOOR = 0.80; // measured 0.844
    static final double BM25_MRR_FLOOR = 0.62;   // measured 0.681
}
