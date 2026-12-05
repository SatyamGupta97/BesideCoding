package com.example.besideCoding.assistant.action;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Test double for {@link AssistantActionRepository} that behaves like the real queries,
 * including the atomic "claim only if still PENDING" update that prevents double execution.
 */
final class InMemoryActionRepository {

    final Map<String, AssistantAction> rows = new ConcurrentHashMap<>();
    final AssistantActionRepository repository = mock(AssistantActionRepository.class);

    InMemoryActionRepository() {
        when(repository.save(any())).thenAnswer(call -> {
            AssistantAction action = call.getArgument(0);
            rows.put(action.getId(), copy(action));
            return action;
        });
        when(repository.findByIdAndUserId(anyString(), anyInt())).thenAnswer(call ->
                Optional.ofNullable(rows.get((String) call.getArgument(0)))
                        .filter(a -> a.getUserId() == (int) call.getArgument(1))
                        .map(InMemoryActionRepository::copy));
        when(repository.countByUserIdAndStatusAndExpiresAtAfter(anyInt(), any(), any())).thenAnswer(call ->
                rows.values().stream().filter(a -> a.getUserId() == (int) call.getArgument(0)
                        && a.getStatus() == call.getArgument(1)
                        && a.getExpiresAt().isAfter(call.getArgument(2))).count());
        when(repository.existsByUserIdAndTypeAndPayloadAndStatusIn(anyInt(), any(), anyString(), anyList())).thenAnswer(call -> {
            List<?> statuses = call.getArgument(3);
            return rows.values().stream().anyMatch(a -> a.getUserId() == (int) call.getArgument(0)
                    && a.getType() == call.getArgument(1)
                    && a.getPayload().equals(call.getArgument(2))
                    && statuses.contains(a.getStatus()));
        });
        when(repository.findByUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtAsc(anyInt(), any(), any())).thenAnswer(call ->
                rows.values().stream().filter(a -> a.getUserId() == (int) call.getArgument(0)
                                && a.getStatus() == call.getArgument(1)
                                && a.getExpiresAt().isAfter(call.getArgument(2)))
                        .sorted(Comparator.comparing(AssistantAction::getCreatedAt))
                        .map(InMemoryActionRepository::copy).toList());
        when(repository.claimForExecution(anyString(), anyInt(), any())).thenAnswer(call -> conditionalUpdate(
                call.getArgument(0), call.getArgument(1), call.getArgument(2), ActionStatus.EXECUTING, true));
        when(repository.reject(anyString(), anyInt(), any())).thenAnswer(call -> conditionalUpdate(
                call.getArgument(0), call.getArgument(1), call.getArgument(2), ActionStatus.REJECTED, false));
    }

    /** Mirrors "UPDATE ... WHERE id = ? AND user_id = ? AND status = 'PENDING' [AND expires_at > now]". */
    private synchronized int conditionalUpdate(String id, int userId, LocalDateTime now, ActionStatus to, boolean checkExpiry) {
        AssistantAction row = rows.get(id);
        if (row == null || row.getUserId() != userId || row.getStatus() != ActionStatus.PENDING
                || (checkExpiry && !row.getExpiresAt().isAfter(now))) {
            return 0;
        }
        row.setStatus(to);
        row.setDecidedAt(now);
        return 1;
    }

    ActionStatus status(String id) {
        return rows.get(id).getStatus();
    }

    private static AssistantAction copy(AssistantAction source) {
        AssistantAction a = new AssistantAction();
        a.setId(source.getId());
        a.setUserId(source.getUserId());
        a.setType(source.getType());
        a.setPayload(source.getPayload());
        a.setSummary(source.getSummary());
        a.setStatus(source.getStatus());
        a.setCreatedAt(source.getCreatedAt());
        a.setExpiresAt(source.getExpiresAt());
        a.setDecidedAt(source.getDecidedAt());
        a.setResult(source.getResult());
        return a;
    }
}
