package com.example.besideCoding.assistant.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.besideCoding.assistant.AssistantProperties;
import com.example.besideCoding.assistant.context.ProblemContext;
import com.example.besideCoding.assistant.llm.LlmMessage;
import com.example.besideCoding.assistant.llm.OpenAiStreamingClient;
import com.example.besideCoding.assistant.llm.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

/** Drives the tool-calling loop against a scripted OpenAI-compatible stub server. */
class AssistantAgentTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private HttpServer server;
    private final List<String> scriptedResponses = new ArrayList<>();
    private final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    private AssistantProperties properties;

    @BeforeEach
    void startStub() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            requests.add(MAPPER.readTree(exchange.getRequestBody()));
            String body = scriptedResponses.get(Math.min(requests.size() - 1, scriptedResponses.size() - 1));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();

        properties = new AssistantProperties();
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
        properties.setApiKey("test");
    }

    @AfterEach
    void stopStub() {
        server.stop(0);
    }

    private static String sse(String... events) {
        StringBuilder body = new StringBuilder();
        for (String event : events) {
            body.append("data: ").append(event).append("\n\n");
        }
        return body.append("data: [DONE]\n\n").toString();
    }

    /** A tool call streamed in two fragments, as real providers do. */
    private static String toolCallStream(String name, String argsPart1, String argsPart2) {
        return sse(
                "{\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"id\":\"call_1\",\"type\":\"function\",\"function\":{\"name\":\"" + name + "\",\"arguments\":\"" + argsPart1 + "\"}}]}}]}",
                "{\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"function\":{\"arguments\":\"" + argsPart2 + "\"}}]},\"finish_reason\":\"tool_calls\"}]}");
    }

    private static String textStream(String... tokens) {
        String[] events = new String[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            events[i] = "{\"choices\":[{\"delta\":{\"content\":\"" + tokens[i] + "\"}}]}";
        }
        return sse(events);
    }

    /** Records what it was asked and returns a fixed string. */
    static final class EchoTool implements AgentTool {
        final List<String> calls = new ArrayList<>();

        @Override
        public ToolSpec spec() {
            return new ToolSpec("search_help", "test", Map.of("type", "object", "properties", Map.of()));
        }

        @Override
        public String execute(JsonNode arguments, ToolContext context) {
            calls.add(arguments.path("query").asText());
            return "Profile - Changing your profile picture: hover the avatar and click the pencil.";
        }
    }

    @Test
    void runsAToolThenStreamsTheAnswer() {
        scriptedResponses.add(toolCallStream("search_help", "{\\\"query\\\":\\\"change ", "avatar\\\"}"));
        scriptedResponses.add(textStream("Hover the ", "avatar."));
        EchoTool tool = new EchoTool();
        AssistantAgent agent = new AssistantAgent(new OpenAiStreamingClient(properties), properties, List.of(tool));

        StringBuilder streamed = new StringBuilder();
        List<String> toolEvents = new ArrayList<>();
        String answer = agent.run(List.of(new LlmMessage("user", "how do I change my avatar?")),
                new ToolContext(7, Optional.empty(), false), streamed::append, toolEvents::add);

        assertThat(tool.calls).containsExactly("change avatar");
        assertThat(toolEvents).containsExactly("search_help");
        assertThat(answer).isEqualTo("Hover the avatar.");
        assertThat(streamed.toString()).isEqualTo("Hover the avatar.");

        // Second request carries the assistant tool call and the tool result back to the model.
        JsonNode followUp = requests.get(1).path("messages");
        JsonNode assistantTurn = followUp.get(followUp.size() - 2);
        JsonNode toolTurn = followUp.get(followUp.size() - 1);
        assertThat(assistantTurn.path("tool_calls").get(0).path("function").path("name").asText()).isEqualTo("search_help");
        assertThat(toolTurn.path("role").asText()).isEqualTo("tool");
        assertThat(toolTurn.path("tool_call_id").asText()).isEqualTo("call_1");
        assertThat(toolTurn.path("content").asText()).contains("pencil");
        assertThat(requests.get(0).path("tools").get(0).path("function").path("name").asText()).isEqualTo("search_help");
    }

    @Test
    void forcesAPlainAnswerAfterTheToolRoundLimit() {
        properties.getAgent().setMaxToolRounds(1);
        scriptedResponses.add(toolCallStream("search_help", "{}", ""));
        scriptedResponses.add(textStream("Done."));
        AssistantAgent agent = new AssistantAgent(new OpenAiStreamingClient(properties), properties, List.of(new EchoTool()));

        String answer = agent.run(List.of(new LlmMessage("user", "loop forever")),
                new ToolContext(7, Optional.empty(), false), token -> { }, name -> { });

        assertThat(answer).isEqualTo("Done.");
        assertThat(requests).hasSize(2);
        assertThat(requests.get(0).path("tool_choice").asText()).isEqualTo("auto");
        assertThat(requests.get(1).path("tool_choice").asText()).isEqualTo("none");
    }

    @Test
    void anEmptyAnswerIsReportedInsteadOfSilentlySucceeding() {
        scriptedResponses.add(sse("{\"choices\":[{\"delta\":{\"content\":\"<think>long reasoning\"},\"finish_reason\":\"length\"}]}"));
        AssistantAgent agent = new AssistantAgent(new OpenAiStreamingClient(properties), properties, List.of(new EchoTool()));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> agent.run(List.of(new LlmMessage("user", "hi")),
                        new ToolContext(7, Optional.empty(), false), token -> { }, name -> { }))
                .isInstanceOf(com.example.besideCoding.assistant.llm.LlmException.class)
                .hasMessageContaining("ran out of space");
    }

    @Test
    void unknownToolsAndBadArgumentsBecomeToolErrorsNotCrashes() {
        AssistantAgent agent = new AssistantAgent(new OpenAiStreamingClient(properties), properties, List.of(new EchoTool()));
        ToolContext context = new ToolContext(7, Optional.empty(), false);

        assertThat(agent.invoke(new LlmMessage.ToolCall("c", "drop_tables", "{}"), context)).startsWith("Unknown tool");
        assertThat(agent.invoke(new LlmMessage.ToolCall("c", "search_help", "{not json"), context)).startsWith("The tool failed");
    }

    @Test
    void theOpenProblemToolRefusesDuringALiveContestAndNeverHasTheAnswer() {
        ProblemContext problem = new ProblemContext(1, "Capital", "Capital of France?", "Easy", "CN", "Geo", null,
                "MCQ", List.of("Paris", "Rome"));
        OpenProblemTool tool = new OpenProblemTool();

        assertThat(tool.execute(MAPPER.createObjectNode(), new ToolContext(7, Optional.of(problem), true)))
                .startsWith("LOCKED");
        assertThat(tool.execute(MAPPER.createObjectNode(), new ToolContext(7, Optional.of(problem), false)))
                .contains("Capital of France?", "Paris", "Rome").doesNotContain("answer");
    }
}
