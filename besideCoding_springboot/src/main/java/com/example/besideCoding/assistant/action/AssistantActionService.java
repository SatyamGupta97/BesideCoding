package com.example.besideCoding.assistant.action;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import lombok.extern.slf4j.Slf4j;

/**
 * Human-in-the-loop gate for assistant write actions.
 *
 * <p>The agent can only <em>propose</em>: a proposal is stored as PENDING and shown to the user.
 * It runs only when the same user approves it, before it expires, and at most once. All of this
 * is enforced here on the server, so calling the API directly cannot skip the approval.
 */
@Service
@Slf4j
public class AssistantActionService {

    static final Duration TTL = Duration.ofMinutes(15);
    static final int MAX_PENDING_PER_USER = 5;

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);

    private final AssistantActionRepository repository;
    private final Map<ActionType, ActionExecutor> executors = new EnumMap<>(ActionType.class);
    private final TransactionOperations transactions;
    private final Clock clock;

    public AssistantActionService(AssistantActionRepository repository, List<ActionExecutor> executors,
                                  TransactionOperations transactions, Clock clock) {
        this.repository = repository;
        executors.forEach(executor -> this.executors.put(executor.type(), executor));
        this.transactions = transactions;
        this.clock = clock;
    }

    /**
     * Stores a proposal. Nothing is written to the site here.
     *
     * @throws IllegalStateException with a message for the model when the proposal is not allowed
     */
    public AssistantActionDTO propose(int userId, ActionType type, Map<String, Object> payload, String summary) {
        LocalDateTime now = now();
        String json = toJson(payload);

        if (repository.countByUserIdAndStatusAndExpiresAtAfter(userId, ActionStatus.PENDING, now) >= MAX_PENDING_PER_USER) {
            throw new IllegalStateException("The user already has " + MAX_PENDING_PER_USER
                    + " actions waiting for approval. Ask them to approve or reject those first.");
        }
        List<ActionStatus> duplicateStatuses = type == ActionType.REPORT_PROBLEM
                ? List.of(ActionStatus.PENDING, ActionStatus.EXECUTING, ActionStatus.EXECUTED) // one report per problem
                : List.of(ActionStatus.PENDING);
        if (repository.existsByUserIdAndTypeAndPayloadAndStatusIn(userId, type, json, duplicateStatuses)) {
            throw new IllegalStateException(type == ActionType.REPORT_PROBLEM
                    ? "The user has already reported this problem."
                    : "An identical action is already waiting for the user's approval.");
        }

        AssistantAction action = new AssistantAction();
        action.setId(UUID.randomUUID().toString());
        action.setUserId(userId);
        action.setType(type);
        action.setPayload(json);
        action.setSummary(summary);
        action.setStatus(ActionStatus.PENDING);
        action.setCreatedAt(now);
        action.setExpiresAt(now.plus(TTL));
        return toDto(repository.save(action));
    }

    /** Runs a pending action for its owner. Another user's action is reported as not found. */
    public AssistantActionDTO approve(String id, int userId) {
        AssistantAction action = findOwned(id, userId);
        LocalDateTime now = now();
        if (action.getStatus() != ActionStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This action was already " + action.getStatus().name().toLowerCase() + ".");
        }
        if (!action.getExpiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.GONE, "This action expired. Ask the assistant again.");
        }

        // The claim commits on its own: concurrent approvals race here and only one wins.
        Integer claimed = transactions.execute(status -> repository.claimForExecution(id, userId, now));
        if (claimed == null || claimed == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This action is already being processed.");
        }

        ActionExecutor executor = executors.get(action.getType());
        try {
            if (executor == null) {
                throw new IllegalStateException("No executor for " + action.getType());
            }
            String result = executor.execute(userId, MAPPER.readTree(action.getPayload()));
            return finish(action, ActionStatus.EXECUTED, result);
        } catch (ResponseStatusException ex) {
            return finish(action, ActionStatus.FAILED, ex.getReason());
        } catch (Exception ex) {
            log.warn("Assistant action {} ({}) failed", id, action.getType(), ex);
            return finish(action, ActionStatus.FAILED, "The action could not be completed.");
        }
    }

    public AssistantActionDTO reject(String id, int userId) {
        AssistantAction action = findOwned(id, userId);
        Integer rejected = transactions.execute(status -> repository.reject(id, userId, now()));
        if (rejected == null || rejected == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This action was already " + action.getStatus().name().toLowerCase() + ".");
        }
        action.setStatus(ActionStatus.REJECTED);
        return toDto(action);
    }

    public List<AssistantActionDTO> pending(int userId) {
        return repository.findByUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtAsc(userId, ActionStatus.PENDING, now())
                .stream().map(this::toDto).toList();
    }

    private AssistantAction findOwned(String id, int userId) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Action not found."));
    }

    private AssistantActionDTO finish(AssistantAction action, ActionStatus status, String result) {
        action.setStatus(status);
        action.setResult(result);
        action.setDecidedAt(now());
        return toDto(repository.save(action));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private AssistantActionDTO toDto(AssistantAction action) {
        Map<String, Object> details;
        try {
            details = MAPPER.readValue(action.getPayload(), new TypeReference<Map<String, Object>>() { });
        } catch (Exception ex) {
            details = Map.of();
        }
        return new AssistantActionDTO(action.getId(), action.getType().name(), action.getSummary(), details,
                action.getStatus().name(), action.getExpiresAt(), action.getResult());
    }

    private static String toJson(Map<String, Object> payload) {
        try {
            return MAPPER.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not store the proposed action.", ex);
        }
    }
}
