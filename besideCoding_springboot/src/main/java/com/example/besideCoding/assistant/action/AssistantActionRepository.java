package com.example.besideCoding.assistant.action;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssistantActionRepository extends JpaRepository<AssistantAction, String> {

    /** Ownership is part of the lookup, so another user's action is indistinguishable from a missing one. */
    Optional<AssistantAction> findByIdAndUserId(String id, int userId);

    List<AssistantAction> findByUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtAsc(
            int userId, ActionStatus status, LocalDateTime now);

    long countByUserIdAndStatusAndExpiresAtAfter(int userId, ActionStatus status, LocalDateTime now);

    boolean existsByUserIdAndTypeAndPayloadAndStatusIn(int userId, ActionType type, String payload, List<ActionStatus> statuses);

    /**
     * Atomically moves one PENDING, unexpired action owned by the user to EXECUTING.
     * Returns 1 for the single caller that wins; concurrent or repeated approvals get 0,
     * so an action can never run twice.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update AssistantAction a
               set a.status = com.example.besideCoding.assistant.action.ActionStatus.EXECUTING,
                   a.decidedAt = :now
             where a.id = :id
               and a.userId = :userId
               and a.status = com.example.besideCoding.assistant.action.ActionStatus.PENDING
               and a.expiresAt > :now
            """)
    int claimForExecution(@Param("id") String id, @Param("userId") int userId, @Param("now") LocalDateTime now);

    /** Same guard as {@link #claimForExecution} but for a rejection. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update AssistantAction a
               set a.status = com.example.besideCoding.assistant.action.ActionStatus.REJECTED,
                   a.decidedAt = :now
             where a.id = :id
               and a.userId = :userId
               and a.status = com.example.besideCoding.assistant.action.ActionStatus.PENDING
            """)
    int reject(@Param("id") String id, @Param("userId") int userId, @Param("now") LocalDateTime now);
}
