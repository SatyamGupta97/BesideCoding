package com.example.besideCoding.assistant.agent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.action.ActionType;
import com.example.besideCoding.assistant.action.AssistantActionDTO;
import com.example.besideCoding.assistant.action.AssistantActionService;
import com.example.besideCoding.assistant.context.ProblemContext;
import com.example.besideCoding.assistant.llm.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/** Proposes reporting the open problem to the admins. Only sent after the user approves it. */
@Component
@RequiredArgsConstructor
public class ReportProblemTool implements AgentTool {

    private final AssistantActionService actions;

    @Override
    public ToolSpec spec() {
        return new ToolSpec("report_problem",
                "Draft a report that the open problem is wrong or unclear (wrong answer key, typo, ambiguous options). "
                        + "Use only when the user asks to report it. It is NOT sent until the user approves it.",
                Map.of("type", "object",
                        "properties", Map.of("reason", Map.of("type", "string", "description", "What is wrong, in one or two sentences")),
                        "required", List.of("reason")));
    }

    @Override
    public String execute(JsonNode arguments, ToolContext context) {
        if (context.problem().isEmpty()) {
            return "No problem is open. Ask the user to open the problem they want to report.";
        }
        String reason = arguments.path("reason").asText("").trim();
        if (reason.isEmpty()) {
            return "Provide a reason for the report.";
        }
        ProblemContext problem = context.problem().get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("problemId", problem.id());
        payload.put("problemTitle", problem.title());
        String summary = "Report \"" + problem.title() + "\" to the admins: " + reason;
        try {
            // The reason is shown on the card; the payload stays per-problem so a user reports a problem once.
            AssistantActionDTO action = actions.propose(context.userId(), ActionType.REPORT_PROBLEM, payload, summary);
            context.approvals().accept(action);
            return "PENDING_APPROVAL: the report is waiting for the user to click Approve or Reject in the chat. "
                    + "It has NOT been sent yet.";
        } catch (IllegalStateException ex) {
            return "NOT PROPOSED: " + ex.getMessage();
        }
    }
}
