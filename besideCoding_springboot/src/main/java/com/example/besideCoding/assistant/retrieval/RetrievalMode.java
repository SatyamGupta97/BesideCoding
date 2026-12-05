package com.example.besideCoding.assistant.retrieval;

public enum RetrievalMode {
    /** BM25 only. */
    LEXICAL,
    /** Embedding similarity only. */
    DENSE,
    /** BM25 and embeddings fused with Reciprocal Rank Fusion. */
    HYBRID
}
