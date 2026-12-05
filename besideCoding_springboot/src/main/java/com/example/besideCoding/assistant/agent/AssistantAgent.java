package com.example.besideCoding.assistant.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.AssistantProperties;
import com.example.besideCoding.assistant.llm.LlmException;
import com.example.besideCoding.assistant.llm.LlmMessage;
import com.example.besideCoding.assistant.llm.OpenAiStreamingClient;
import com.example.besideCoding.assistant.llm.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * Tool-calling loop: stream a completion; if the model asks for tools, run them, append the
 * results and ask again; stop at the first plain answer or after {@code maxToolRounds}, when the
 * model is forced to answer without tools.
 */
@Component
@Slf4j
public class AssistantAgent {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_TOOL_RESULT_CHARS = 4000;

    private final OpenAiStreamingClient client;
    private final AssistantProperties properties;
    private final Map<String, AgentTool> tools = new LinkedHashMap<>();

    public AssistantAgent(OpenAiStreamingClient client, AssistantProperties properties, List<AgentTool> tools) {
        this.client = client;
        this.properties = properties;
        tools.forEach(tool -> this.tools.put(tool.name(), tool));
    }

    /**
     * Runs one assistant turn. Answer text is streamed to {@code onToken}; {@code onTool} is told
     * the name of each tool before it runs so the UI can show progress.
     *
     * @return the final answer text
     */
    public String run(List<LlmMessage> conversation, ToolContext context, Consumer<String> onToken, Consumer<String> onTool) {
        List<LlmMessage> messages = new ArrayList<>(conversation);
        boolean agentEnabled = properties.getAgent().isEnabled() && !tools.isEmpty();
        List<ToolSpec> specs = agentEnabled ? tools.values().stream().map(AgentTool::spec).toList() : List.of();
        int maxRounds = Math.max(0, properties.getAgent().getMaxToolRounds());

        for (int round = 0; ; round++) {
            boolean allowTools = agentEnabled && round < maxRounds;
            OpenAiStreamingClient.Completion completion = client.complete(messages, specs, allowTools, onToken);
            if (!completion.wantsTools() || !allowTools) {
                if (completion.content().isBlank()) {
                    // Typical with "thinking" models that spend the whole max_tokens budget reasoning.
                    log.warn("Assistant produced no visible answer (finish_reason={})", completion.finishReason());
                    throw new LlmException("length".equals(completion.finishReason())
                            ? "The assistant ran out of space before it could answer. Please try again or ask a shorter question."
                            : "The assistant did not return an answer. Please try again.");
                }
                return completion.content();
            }

            messages.add(LlmMessage.assistantToolCalls(
                    completion.content().isBlank() ? null : completion.content(), completion.toolCalls()));
            for (LlmMessage.ToolCall call : completion.toolCalls()) {
                onTool.accept(call.name());
                messages.add(LlmMessage.toolResult(call.id(), invoke(call, context)));
            }
        }
    }

    String invoke(LlmMessage.ToolCall call, ToolContext context) {
        AgentTool tool = tools.get(call.name());
        if (tool == null) {
            return "Unknown tool: " + call.name();
        }
        try {
            String raw = call.arguments() == null || call.arguments().isBlank() ? "{}" : call.arguments();
            JsonNode arguments = MAPPER.readTree(raw);
            String result = tool.execute(arguments, context);
            return result.length() > MAX_TOOL_RESULT_CHARS ? result.substring(0, MAX_TOOL_RESULT_CHARS) + "..." : result;
        } catch (Exception ex) {
            log.warn("Assistant tool {} failed", call.name(), ex);
            return "The tool failed: " + ex.getClass().getSimpleName();
        }
    }

    public List<String> toolNames() {
        return List.copyOf(tools.keySet());
    }
}
