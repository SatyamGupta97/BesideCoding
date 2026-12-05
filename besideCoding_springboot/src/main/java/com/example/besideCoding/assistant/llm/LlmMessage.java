package com.example.besideCoding.assistant.llm;

import java.util.List;

/**
 * One chat message. Assistant messages may carry {@code toolCalls}; tool results are sent back
 * with role {@code tool} and the {@code toolCallId} they answer.
 */
public record LlmMessage(String role, String content, String toolCallId, List<ToolCall> toolCalls) {

    public LlmMessage(String role, String content) {
        this(role, content, null, List.of());
    }

    public static LlmMessage assistantToolCalls(String content, List<ToolCall> toolCalls) {
        return new LlmMessage("assistant", content, null, toolCalls);
    }

    public static LlmMessage toolResult(String toolCallId, String content) {
        return new LlmMessage("tool", content, toolCallId, List.of());
    }

    public record ToolCall(String id, String name, String arguments) {
    }
}
