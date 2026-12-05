package com.example.besideCoding.assistant.agent;

import java.util.Optional;

import com.example.besideCoding.assistant.context.ProblemContext;

/**
 * What a tool may know about the current turn. The user id always comes from the session, so a
 * tool can only ever read the caller's own data.
 */
public record ToolContext(int userId, Optional<ProblemContext> problem, boolean locked) {
}
