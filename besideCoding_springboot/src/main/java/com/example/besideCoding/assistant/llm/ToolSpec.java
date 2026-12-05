package com.example.besideCoding.assistant.llm;

import java.util.Map;

/** A function the model may call, described with a JSON Schema for its arguments. */
public record ToolSpec(String name, String description, Map<String, Object> parameters) {
}
