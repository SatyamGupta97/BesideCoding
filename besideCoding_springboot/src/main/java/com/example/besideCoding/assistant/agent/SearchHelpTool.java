package com.example.besideCoding.assistant.agent;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.AssistantProperties;
import com.example.besideCoding.assistant.kb.KbChunk;
import com.example.besideCoding.assistant.llm.ToolSpec;
import com.example.besideCoding.assistant.retrieval.HybridRetriever;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/** Searches the help pages with the same hybrid retrieval used for the prompt. */
@Component
@RequiredArgsConstructor
public class SearchHelpTool implements AgentTool {

    private final HybridRetriever retriever;
    private final AssistantProperties properties;

    @Override
    public ToolSpec spec() {
        return new ToolSpec("search_help",
                "Search the besideCoding help pages (profile, problems, contests, discussions, contributing, the assistant). "
                        + "Use it whenever a question is about how the website works and the answer is not already in SITE KNOWLEDGE.",
                Map.of("type", "object",
                        "properties", Map.of("query", Map.of("type", "string", "description", "What to look up, in plain words")),
                        "required", List.of("query")));
    }

    @Override
    public String execute(JsonNode arguments, ToolContext context) {
        String query = arguments.path("query").asText("").trim();
        if (query.isEmpty()) {
            return "Provide a non-empty query.";
        }
        List<KbChunk> chunks = retriever.search(query, properties.getTopKChunks(), properties.getRetrieval().getMode());
        if (chunks.isEmpty()) {
            return "No help page matched that query.";
        }
        StringBuilder text = new StringBuilder();
        for (KbChunk chunk : chunks) {
            text.append(chunk.render()).append("\n\n");
        }
        return text.toString().trim();
    }
}
