package com.example.besideCoding.problem;

import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Reads the answer stored in {@code problems.additional_info} and compares answers. */
public final class AnswerKey {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AnswerKey() {
    }

    public static Optional<String> of(String additionalInfo) {
        if (additionalInfo == null || additionalInfo.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode answer = MAPPER.readTree(additionalInfo).get("answer");
            if (answer == null || answer.isNull() || answer.isContainerNode()) {
                return Optional.empty();
            }
            return Optional.of(answer.asText());
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    /** Case-insensitive, whitespace-trimmed comparison; the client uses the same rule. */
    public static boolean matches(String correctAnswer, String given) {
        return correctAnswer != null && given != null
                && correctAnswer.trim().equalsIgnoreCase(given.trim());
    }
}
