package com.example.besideCoding.assistant;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.retrieval.RetrievalMode;

import lombok.Data;

/**
 * Configuration for the "Ask Beside" assistant. Every value has a safe default so the
 * application still starts when the assistant has not been configured yet.
 */
@Component
@ConfigurationProperties(prefix = "assistant")
@Data
public class AssistantProperties {

    private boolean enabled = true;
    private String apiKey = "";
    private String baseUrl = "https://api.openai.com/v1";
    private String model = "gpt-4o-mini";
    private double temperature = 0.3;
    private int maxTokens = 700;
    private int maxHistoryMessages = 8;
    private int requestsPerHour = 30;
    private int topKChunks = 4;
    private int maxProblemDescriptionChars = 4000;
    private int maxKbChunkChars = 1400;
    /** How long one answer may stream before the user gets a "took too long" error. */
    private int streamTimeoutSeconds = 180;

    private Agent agent = new Agent();
    private Retrieval retrieval = new Retrieval();
    private Embedding embedding = new Embedding();

    /**
     * The chat endpoint is usable with a key, or without one when it points somewhere other than
     * api.openai.com (for example a local Ollama server).
     */
    public boolean isConfigured() {
        boolean hasKey = apiKey != null && !apiKey.isBlank();
        boolean customEndpoint = baseUrl != null && !baseUrl.contains("api.openai.com");
        return enabled && (hasKey || customEndpoint);
    }

    @Data
    public static class Agent {
        /** Let the model call tools (help search, open problem, progress, contests). */
        private boolean enabled = true;
        /** Tool-calling rounds before the model must answer. */
        private int maxToolRounds = 3;
    }

    @Data
    public static class Retrieval {
        private RetrievalMode mode = RetrievalMode.HYBRID;
        /** Candidates taken from each retriever before fusion. */
        private int candidates = 20;
        /** Reciprocal Rank Fusion constant. */
        private int rrfK = 60;
        /** memory | chroma */
        private String vectorStore = "memory";
        private String chromaUrl = "http://localhost:8000";
        private String chromaTenant = "default_tenant";
        private String chromaDatabase = "default_database";
        private String chromaCollection = "besidecoding-help";
    }

    @Data
    public static class Embedding {
        private boolean enabled = true;
        /** Defaults to assistant.base-url. */
        private String baseUrl = "";
        /** Defaults to assistant.api-key. */
        private String apiKey = "";
        private String model = "text-embedding-3-small";
        /** Task prefixes some models expect, e.g. "search_query: " for nomic-embed-text. */
        private String queryPrefix = "";
        private String documentPrefix = "";
    }
}
