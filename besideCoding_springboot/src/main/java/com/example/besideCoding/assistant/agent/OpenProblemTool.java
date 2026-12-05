package com.example.besideCoding.assistant.agent;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.context.ProblemContext;
import com.example.besideCoding.assistant.llm.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * The problem open in the app: statement and metadata only. The answer key never reaches this
 * class, and during a live contest the tool refuses instead of describing the problem.
 */
@Component
public class OpenProblemTool implements AgentTool {

    @Override
    public ToolSpec spec() {
        return new ToolSpec("get_open_problem",
                "Get the statement, difficulty, topics and options of the problem the user currently has open. "
                        + "It never contains the answer.",
                Map.of("type", "object", "properties", Map.of()));
    }

    @Override
    public String execute(JsonNode arguments, ToolContext context) {
        if (context.locked()) {
            return "LOCKED: a contest containing this problem (or one the user is taking part in) is running. "
                    + "Do not give hints, approaches or answers; only explain how the website works.";
        }
        if (context.problem().isEmpty()) {
            return "No problem is open. Ask the user to open the problem page first.";
        }
        ProblemContext p = context.problem().get();
        StringBuilder text = new StringBuilder();
        text.append("Title: ").append(p.title()).append('\n');
        text.append("Difficulty: ").append(p.difficulty()).append('\n');
        if (p.subCategory() != null) {
            text.append("Topics: ").append(p.subCategory()).append('\n');
        }
        text.append("Type: ").append(p.problemType()).append('\n');
        text.append("Statement:\n").append(p.description()).append('\n');
        if (!p.options().isEmpty()) {
            text.append("Options:\n");
            p.options().forEach(option -> text.append("- ").append(option).append('\n'));
        }
        return text.toString();
    }
}
