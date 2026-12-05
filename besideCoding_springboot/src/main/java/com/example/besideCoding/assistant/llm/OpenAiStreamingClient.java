package com.example.besideCoding.assistant.llm;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.AssistantProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import lombok.extern.slf4j.Slf4j;

/**
 * Minimal streaming client for any OpenAI-compatible {@code /chat/completions} endpoint,
 * including function calling.
 *
 * <p>Deliberately not Spring AI: the site runs Spring Boot 3.5 on Java 17, and a single
 * streaming call does not justify the extra dependency surface.
 */
@Component
@Slf4j
public class OpenAiStreamingClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AssistantProperties properties;
    private final HttpClient httpClient;

    public OpenAiStreamingClient(AssistantProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    }

    /** What one streamed completion produced: visible text and/or tool calls. */
    public record Completion(String content, List<LlmMessage.ToolCall> toolCalls, String finishReason) {
        public boolean wantsTools() {
            return !toolCalls.isEmpty();
        }
    }

    /**
     * Streams one completion. Text deltas go to {@code onToken} as they arrive; tool-call deltas
     * are assembled and returned. Blocks until the stream ends, so run it off the request thread.
     *
     * @param tools      functions the model may call; empty for a plain answer
     * @param allowTools false sends {@code tool_choice: none} to force a text answer
     */
    public Completion complete(List<LlmMessage> messages, List<ToolSpec> tools, boolean allowTools, Consumer<String> onToken) {
        HttpRequest request;
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint())
                    .timeout(Duration.ofSeconds(150))
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(payload(messages, tools, allowTools), StandardCharsets.UTF_8));
            if (properties.getApiKey() != null && !properties.getApiKey().isBlank()) {
                builder.header("Authorization", "Bearer " + properties.getApiKey());
            }
            request = builder.build();
        } catch (Exception ex) {
            throw new LlmException("The assistant is not configured correctly.");
        }

        HttpResponse<InputStream> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException ex) {
            log.warn("Assistant request failed", ex);
            throw new LlmException("Could not reach the assistant service.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new LlmException("The request was interrupted.");
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.warn("Assistant provider returned {}: {}", response.statusCode(), readQuietly(response.body()));
            throw new LlmException("The assistant service returned an error (" + response.statusCode() + ").");
        }

        StringBuilder content = new StringBuilder();
        Map<Integer, PartialCall> calls = new TreeMap<>();
        ThinkFilter thinkFilter = new ThinkFilter(token -> {
            content.append(token);
            onToken.accept(token);
        });
        String finishReason = null;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(data)) {
                    break;
                }
                JsonNode choice = MAPPER.readTree(data).path("choices").path(0);
                JsonNode delta = choice.path("delta");

                JsonNode text = delta.path("content");
                if (text.isTextual() && !text.asText().isEmpty()) {
                    thinkFilter.accept(text.asText());
                }
                for (JsonNode callDelta : delta.path("tool_calls")) {
                    PartialCall call = calls.computeIfAbsent(callDelta.path("index").asInt(calls.size()), i -> new PartialCall());
                    if (callDelta.hasNonNull("id")) {
                        call.id = callDelta.get("id").asText();
                    }
                    JsonNode function = callDelta.path("function");
                    if (function.hasNonNull("name")) {
                        call.name.append(function.get("name").asText());
                    }
                    if (function.hasNonNull("arguments")) {
                        call.arguments.append(function.get("arguments").asText());
                    }
                }
                if (choice.hasNonNull("finish_reason")) {
                    finishReason = choice.get("finish_reason").asText();
                }
            }
        } catch (Exception ex) {
            log.warn("Assistant stream failed", ex);
            throw new LlmException("The answer was interrupted.");
        }

        List<LlmMessage.ToolCall> toolCalls = new ArrayList<>();
        int n = 0;
        for (PartialCall call : calls.values()) {
            if (call.name.length() > 0) {
                String id = call.id != null ? call.id : "call_" + n;
                toolCalls.add(new LlmMessage.ToolCall(id, call.name.toString(), call.arguments.toString()));
                n++;
            }
        }
        return new Completion(content.toString(), toolCalls, finishReason);
    }

    private URI endpoint() {
        String base = properties.getBaseUrl() == null ? "" : properties.getBaseUrl().trim();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return URI.create(base + "/chat/completions");
    }

    String payload(List<LlmMessage> messages, List<ToolSpec> tools, boolean allowTools) throws Exception {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("model", properties.getModel());
        root.put("stream", true);
        root.put("temperature", properties.getTemperature());
        root.put("max_tokens", properties.getMaxTokens());

        ArrayNode array = root.putArray("messages");
        for (LlmMessage message : messages) {
            ObjectNode node = array.addObject();
            node.put("role", message.role());
            if (message.content() == null) {
                node.putNull("content");
            } else {
                node.put("content", message.content());
            }
            if (message.toolCallId() != null) {
                node.put("tool_call_id", message.toolCallId());
            }
            if (message.toolCalls() != null && !message.toolCalls().isEmpty()) {
                ArrayNode calls = node.putArray("tool_calls");
                for (LlmMessage.ToolCall call : message.toolCalls()) {
                    ObjectNode callNode = calls.addObject();
                    callNode.put("id", call.id());
                    callNode.put("type", "function");
                    callNode.putObject("function").put("name", call.name()).put("arguments", call.arguments());
                }
            }
        }

        if (tools != null && !tools.isEmpty()) {
            ArrayNode toolArray = root.putArray("tools");
            for (ToolSpec tool : tools) {
                ObjectNode function = toolArray.addObject().put("type", "function").putObject("function");
                function.put("name", tool.name());
                function.put("description", tool.description());
                function.set("parameters", MAPPER.valueToTree(tool.parameters()));
            }
            root.put("tool_choice", allowTools ? "auto" : "none");
        }
        return MAPPER.writeValueAsString(root);
    }

    private static String readQuietly(InputStream stream) {
        try (InputStream input = stream) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return "(unreadable body)";
        }
    }

    private static final class PartialCall {
        String id;
        final StringBuilder name = new StringBuilder();
        final StringBuilder arguments = new StringBuilder();
    }

    /**
     * Drops {@code <think>...</think>} reasoning that some open models (e.g. Qwen3 via Ollama)
     * stream inline, even when the tags are split across chunks.
     */
    static final class ThinkFilter {
        private static final String OPEN = "<think>";
        private static final String CLOSE = "</think>";

        private final Consumer<String> downstream;
        private final StringBuilder pending = new StringBuilder();
        private boolean inside;

        ThinkFilter(Consumer<String> downstream) {
            this.downstream = downstream;
        }

        void accept(String chunk) {
            pending.append(chunk);
            while (true) {
                String marker = inside ? CLOSE : OPEN;
                int at = pending.indexOf(marker);
                if (at >= 0) {
                    if (!inside && at > 0) {
                        emit(pending.substring(0, at));
                    }
                    pending.delete(0, at + marker.length());
                    inside = !inside;
                    continue;
                }
                // Keep a possible partial marker at the end for the next chunk.
                int keep = partialSuffix(pending, marker);
                if (!inside && pending.length() - keep > 0) {
                    emit(pending.substring(0, pending.length() - keep));
                }
                pending.delete(0, pending.length() - keep);
                return;
            }
        }

        private void emit(String text) {
            if (!text.isEmpty()) {
                downstream.accept(text);
            }
        }

        private static int partialSuffix(CharSequence text, String marker) {
            for (int len = Math.min(marker.length() - 1, text.length()); len > 0; len--) {
                if (marker.startsWith(text.subSequence(text.length() - len, text.length()).toString())) {
                    return len;
                }
            }
            return 0;
        }
    }
}
