package com.example.besideCoding.assistant.retrieval;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Client for any OpenAI-compatible {@code POST /embeddings} endpoint: OpenAI, Azure-style
 * gateways, or a local Ollama server ({@code http://localhost:11434/v1}).
 */
public class OpenAiEmbeddingClient implements EmbeddingClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int BATCH_SIZE = 64;

    private final URI endpoint;
    private final String apiKey;
    private final String model;
    private final HttpClient http;

    public OpenAiEmbeddingClient(String baseUrl, String apiKey, String model) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.endpoint = URI.create(base + "/embeddings");
        this.apiKey = apiKey;
        this.model = model;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        List<float[]> vectors = new ArrayList<>(texts.size());
        for (int start = 0; start < texts.size(); start += BATCH_SIZE) {
            vectors.addAll(embedBatch(texts.subList(start, Math.min(texts.size(), start + BATCH_SIZE))));
        }
        return vectors;
    }

    private List<float[]> embedBatch(List<String> texts) {
        try {
            ObjectNode body = MAPPER.createObjectNode();
            body.put("model", model);
            body.putPOJO("input", texts);

            HttpRequest.Builder request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body), StandardCharsets.UTF_8));
            if (apiKey != null && !apiKey.isBlank()) {
                request.header("Authorization", "Bearer " + apiKey);
            }

            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new EmbeddingException("Embedding endpoint returned " + response.statusCode() + ": " + response.body());
            }

            JsonNode data = MAPPER.readTree(response.body()).path("data");
            float[][] ordered = new float[texts.size()][];
            for (JsonNode item : data) {
                JsonNode values = item.path("embedding");
                float[] vector = new float[values.size()];
                for (int i = 0; i < vector.length; i++) {
                    vector[i] = (float) values.get(i).asDouble();
                }
                ordered[item.path("index").asInt()] = vector;
            }
            for (float[] vector : ordered) {
                if (vector == null) {
                    throw new EmbeddingException("Embedding endpoint returned fewer vectors than inputs.");
                }
            }
            return List.of(ordered);
        } catch (IOException ex) {
            throw new EmbeddingException("Could not reach the embedding endpoint: " + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EmbeddingException("Embedding request interrupted", ex);
        }
    }

    public static class EmbeddingException extends RuntimeException {
        public EmbeddingException(String message) {
            super(message);
        }

        public EmbeddingException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
