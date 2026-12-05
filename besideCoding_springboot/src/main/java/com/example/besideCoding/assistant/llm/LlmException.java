package com.example.besideCoding.assistant.llm;

/** A model call failed; the message is safe to show to the user. */
public class LlmException extends RuntimeException {
    public LlmException(String userMessage) {
        super(userMessage);
    }
}
