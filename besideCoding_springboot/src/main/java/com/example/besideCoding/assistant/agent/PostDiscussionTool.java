package com.example.besideCoding.assistant.agent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.action.ActionType;
import com.example.besideCoding.assistant.action.AssistantActionDTO;
import com.example.besideCoding.assistant.action.AssistantActionService;
import com.example.besideCoding.assistant.llm.ToolSpec;
import com.example.besideCoding.discussion.service.DiscussionService;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/** Proposes a discussion post. It is only published after the user approves it. */
@Component
@RequiredArgsConstructor
public class PostDiscussionTool implements AgentTool {

    static final int MAX_TITLE = 150;
    static final int MAX_BODY = 4000;

    private final AssistantActionService actions;

    @Override
    public ToolSpec spec() {
        return new ToolSpec("post_discussion",
                "Draft a Discussions post on the user's behalf. Call this whenever the user asks you to post, create, "
                        + "write or share something in Discussions; write the title and body yourself if they did not give them. "
                        + "It is NOT published until the user approves it in the chat.",
                Map.of("type", "object",
                        "properties", Map.of(
                                "title", Map.of("type", "string", "description", "Short title"),
                                "description", Map.of("type", "string", "description", "The post body"),
                                "type", Map.of("type", "string", "enum", List.copyOf(DiscussionService.TYPES),
                                        "description", "Question, Article, Contest or Interview")),
                        "required", List.of("title", "description", "type")));
    }

    @Override
    public String execute(JsonNode arguments, ToolContext context) {
        if (context.locked()) {
            return "REFUSED: the user is in a live contest, so posting to Discussions is paused until it ends.";
        }
        String title = arguments.path("title").asText("").trim();
        String body = arguments.path("description").asText("").trim();
        String type = arguments.path("type").asText("Question").trim();
        if (title.isEmpty() || body.isEmpty()) {
            return "Provide both a title and a description.";
        }
        if (!DiscussionService.TYPES.contains(type)) {
            return "type must be one of " + DiscussionService.TYPES + ".";
        }
        if (title.length() > MAX_TITLE || body.length() > MAX_BODY) {
            return "Keep the title under " + MAX_TITLE + " and the body under " + MAX_BODY + " characters.";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("description", body);
        payload.put("type", type);
        return propose(context, ActionType.POST_DISCUSSION, payload, "Post \"" + title + "\" to Discussions (" + type + ")");
    }

    String propose(ToolContext context, ActionType type, Map<String, Object> payload, String summary) {
        try {
            AssistantActionDTO action = actions.propose(context.userId(), type, payload, summary);
            context.approvals().accept(action);
            return "PENDING_APPROVAL: \"" + summary + "\" is waiting for the user to click Approve or Reject in the chat. "
                    + "It has NOT been done yet; do not say it was posted.";
        } catch (IllegalStateException ex) {
            return "NOT PROPOSED: " + ex.getMessage();
        }
    }
}
