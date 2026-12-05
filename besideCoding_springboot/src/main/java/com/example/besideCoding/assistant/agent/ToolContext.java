package com.example.besideCoding.assistant.agent;

import java.util.Optional;
import java.util.function.Consumer;

import com.example.besideCoding.assistant.action.AssistantActionDTO;
import com.example.besideCoding.assistant.context.ProblemContext;

/**
 * What a tool may know about the current turn. The user id always comes from the session, so a
 * tool can only ever read the caller's own data. {@code approvals} receives write proposals so
 * the panel can show an Approve / Reject card.
 */
public record ToolContext(int userId, Optional<ProblemContext> problem, boolean locked, Consumer<AssistantActionDTO> approvals) {

    public ToolContext(int userId, Optional<ProblemContext> problem, boolean locked) {
        this(userId, problem, locked, action -> { });
    }
}
