package com.example.besideCoding.assistant.agent;

import com.example.besideCoding.assistant.llm.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;

/** A function the assistant model can call. Implementations return plain text for the model. */
public interface AgentTool {

    ToolSpec spec();

    String execute(JsonNode arguments, ToolContext context);

    default String name() {
        return spec().name();
    }
}
