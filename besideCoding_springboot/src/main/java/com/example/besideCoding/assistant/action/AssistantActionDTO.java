package com.example.besideCoding.assistant.action;

import java.time.LocalDateTime;
import java.util.Map;

/** What the approval card shows. The payload is shown verbatim so the user approves exactly what runs. */
public record AssistantActionDTO(
        String id,
        String type,
        String summary,
        Map<String, Object> details,
        String status,
        LocalDateTime expiresAt,
        String result) {
}
