package com.example.besideCoding.assistant.action;

import com.fasterxml.jackson.databind.JsonNode;

/** Carries out one approved action type. Called only after the owner approved it. */
public interface ActionExecutor {

    ActionType type();

    /**
     * Performs the write and returns a short result for the user.
     * Throwing marks the action FAILED; nothing is retried automatically.
     */
    String execute(int userId, JsonNode payload);
}
