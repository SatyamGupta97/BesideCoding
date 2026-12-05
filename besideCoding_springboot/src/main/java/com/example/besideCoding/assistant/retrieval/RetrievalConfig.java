package com.example.besideCoding.assistant.retrieval;

import java.util.concurrent.Executor;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

import com.example.besideCoding.assistant.AssistantProperties;
import com.example.besideCoding.assistant.kb.KnowledgeBase;

import lombok.extern.slf4j.Slf4j;

@Configuration
@Slf4j
public class RetrievalConfig {

    @Bean
    public HybridRetriever hybridRetriever(KnowledgeBase knowledgeBase, AssistantProperties properties) {
        AssistantProperties.Embedding embedding = properties.getEmbedding();
        AssistantProperties.Retrieval retrieval = properties.getRetrieval();

        EmbeddingClient client = null;
        VectorStore store = null;
        if (embeddingsUsable(properties)) {
            String baseUrl = notBlank(embedding.getBaseUrl()) ? embedding.getBaseUrl() : properties.getBaseUrl();
            String apiKey = notBlank(embedding.getApiKey()) ? embedding.getApiKey() : properties.getApiKey();
            client = new OpenAiEmbeddingClient(baseUrl, apiKey, embedding.getModel());
            store = "chroma".equalsIgnoreCase(retrieval.getVectorStore())
                    ? new ChromaVectorStore(retrieval.getChromaUrl(), retrieval.getChromaTenant(),
                            retrieval.getChromaDatabase(), retrieval.getChromaCollection())
                    : new InMemoryVectorStore();
        } else {
            log.info("Assistant embeddings not configured; help retrieval uses BM25 only.");
        }
        return new HybridRetriever(knowledgeBase, client, store,
                retrieval.getCandidates(), retrieval.getRrfK(), embedding.getQueryPrefix());
    }

    /** Builds the dense index after start-up, off the main thread, so a slow provider never blocks boot. */
    @EventListener(ApplicationReadyEvent.class)
    public void indexHelpCorpus(ApplicationReadyEvent event) {
        HybridRetriever retriever = event.getApplicationContext().getBean(HybridRetriever.class);
        AssistantProperties properties = event.getApplicationContext().getBean(AssistantProperties.class);
        Executor executor = event.getApplicationContext().getBean("assistantExecutor", Executor.class);
        if (!embeddingsUsable(properties) || properties.getRetrieval().getMode() == RetrievalMode.LEXICAL) {
            return;
        }
        executor.execute(() -> {
            try {
                retriever.buildIndex(properties.getEmbedding().getDocumentPrefix());
            } catch (RuntimeException ex) {
                log.warn("Could not build the assistant dense index; using BM25 only: {}", ex.getMessage());
            }
        });
    }

    static boolean embeddingsUsable(AssistantProperties properties) {
        AssistantProperties.Embedding embedding = properties.getEmbedding();
        if (!embedding.isEnabled()) {
            return false;
        }
        String baseUrl = notBlank(embedding.getBaseUrl()) ? embedding.getBaseUrl() : properties.getBaseUrl();
        String apiKey = notBlank(embedding.getApiKey()) ? embedding.getApiKey() : properties.getApiKey();
        return notBlank(apiKey) || (baseUrl != null && !baseUrl.contains("api.openai.com"));
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
