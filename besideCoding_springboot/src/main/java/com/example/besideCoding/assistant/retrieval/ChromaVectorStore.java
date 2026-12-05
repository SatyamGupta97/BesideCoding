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
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Vector store backed by a ChromaDB server over its HTTP v2 API (Chroma 1.x).
 * The collection is created on first use with cosine distance; similarity = 1 - distance.
 */
public class ChromaVectorStore implements VectorStore {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final String collectionsUrl;
    private final String collectionName;
    private final HttpClient http;
    private volatile String collectionId;

    public ChromaVectorStore(String baseUrl, String tenant, String database, String collectionName) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.collectionsUrl = base + "/api/v2/tenants/" + tenant + "/databases/" + database + "/collections";
        this.collectionName = collectionName;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public void upsert(List<String> ids, List<float[]> vectors, List<String> documents) {
        post("/" + collectionId() + "/upsert", Map.of(
                "ids", ids,
                "embeddings", vectors,
                "documents", documents));
    }

    @Override
    public List<Match> query(float[] vector, int k) {
        JsonNode response = post("/" + collectionId() + "/query", Map.of(
                "query_embeddings", List.of(vector),
                "n_results", k,
                "include", List.of("distances")));
        JsonNode ids = response.path("ids").path(0);
        JsonNode distances = response.path("distances").path(0);
        List<Match> matches = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            matches.add(new Match(ids.get(i).asText(), 1.0 - distances.path(i).asDouble(1.0)));
        }
        return matches;
    }

    @Override
    public int size() {
        return send(HttpRequest.newBuilder(URI.create(collectionsUrl + "/" + collectionId() + "/count")).GET()).asInt();
    }

    @Override
    public String name() {
        return "chroma";
    }

    private String collectionId() {
        String id = collectionId;
        if (id == null) {
            synchronized (this) {
                if (collectionId == null) {
                    JsonNode created = postAbsolute(collectionsUrl, Map.of(
                            "name", collectionName,
                            "get_or_create", true,
                            "metadata", Map.of("hnsw:space", "cosine")));
                    collectionId = created.path("id").asText();
                }
                id = collectionId;
            }
        }
        return id;
    }

    private JsonNode post(String path, Object body) {
        return postAbsolute(collectionsUrl + path, body);
    }

    private JsonNode postAbsolute(String url, Object body) {
        try {
            return send(HttpRequest.newBuilder(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body), StandardCharsets.UTF_8)));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not serialise Chroma request", ex);
        }
    }

    private JsonNode send(HttpRequest.Builder request) {
        try {
            HttpResponse<String> response = http.send(request.timeout(Duration.ofSeconds(30)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Chroma returned " + response.statusCode() + ": " + response.body());
            }
            return MAPPER.readTree(response.body());
        } catch (IOException ex) {
            throw new IllegalStateException("Could not reach Chroma: " + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Chroma request interrupted", ex);
        }
    }
}
