package com.example.besideCoding.assistant.action;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

/**
 * A write the assistant wants to make on the user's behalf. It is stored, shown to the user and
 * only carried out after the same user approves it.
 */
@Entity
@Table(name = "assistant_actions")
@Data
public class AssistantAction {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "user_id", nullable = false)
    private int userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ActionType type;

    /** JSON arguments for the executor, exactly as the user will see them. */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String payload;

    /** One-line description shown on the approval card. */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ActionStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    /** What happened when it ran (or why it failed). */
    @Column(columnDefinition = "TEXT")
    private String result;
}
