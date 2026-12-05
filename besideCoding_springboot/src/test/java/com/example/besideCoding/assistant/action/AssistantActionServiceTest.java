package com.example.besideCoding.assistant.action;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;

/** The human-in-the-loop rules: propose never writes; only the owner, once, before expiry. */
class AssistantActionServiceTest {

    private static final int ALICE = 1;
    private static final int MALLORY = 2;

    private InMemoryActionRepository store;
    private MutableClock clock;
    private CountingExecutor discussions;
    private AssistantActionService service;

    @BeforeEach
    void setUp() {
        store = new InMemoryActionRepository();
        clock = new MutableClock(Instant.parse("2026-12-05T10:00:00Z"));
        discussions = new CountingExecutor(ActionType.POST_DISCUSSION);
        service = new AssistantActionService(store.repository, List.of(discussions),
                TransactionOperations.withoutTransaction(), clock);
    }

    private AssistantActionDTO proposePost(int userId, String title) {
        return service.propose(userId, ActionType.POST_DISCUSSION,
                Map.of("title", title, "description", "body", "type", "Question"), "Post \"" + title + "\"");
    }

    @Test
    void proposingStoresAPendingActionAndWritesNothing() {
        AssistantActionDTO action = proposePost(ALICE, "Doubt in Q12");

        assertThat(action.status()).isEqualTo("PENDING");
        assertThat(action.details()).containsEntry("title", "Doubt in Q12");
        assertThat(discussions.runs).isZero();
        assertThat(service.pending(ALICE)).extracting(AssistantActionDTO::id).containsExactly(action.id());
    }

    @Test
    void theOwnerCanApproveAndTheActionRunsOnce() {
        AssistantActionDTO action = proposePost(ALICE, "Doubt in Q12");

        AssistantActionDTO result = service.approve(action.id(), ALICE);

        assertThat(result.status()).isEqualTo("EXECUTED");
        assertThat(result.result()).contains("Doubt in Q12");
        assertThat(discussions.runs).isEqualTo(1);
        assertThat(discussions.users).containsExactly(ALICE);
        assertThat(service.pending(ALICE)).isEmpty();
    }

    @Test
    void anotherUserCannotSeeApproveOrRejectTheAction() {
        AssistantActionDTO action = proposePost(ALICE, "Doubt in Q12");

        assertStatus(() -> service.approve(action.id(), MALLORY), HttpStatus.NOT_FOUND);
        assertStatus(() -> service.reject(action.id(), MALLORY), HttpStatus.NOT_FOUND);
        assertThat(service.pending(MALLORY)).isEmpty();
        assertThat(discussions.runs).isZero();
        assertThat(store.status(action.id())).isEqualTo(ActionStatus.PENDING);
    }

    @Test
    void approvingTwiceDoesNotRunTwice() {
        AssistantActionDTO action = proposePost(ALICE, "Doubt in Q12");
        service.approve(action.id(), ALICE);

        assertStatus(() -> service.approve(action.id(), ALICE), HttpStatus.CONFLICT);
        assertThat(discussions.runs).isEqualTo(1);
    }

    @Test
    void concurrentApprovalsRunTheActionExactlyOnce() throws Exception {
        AssistantActionDTO action = proposePost(ALICE, "Race");
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger executed = new AtomicInteger();
        List<Throwable> errors = new CopyOnWriteArrayList<>();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    if ("EXECUTED".equals(service.approve(action.id(), ALICE).status())) {
                        executed.incrementAndGet();
                    }
                } catch (Throwable t) {
                    errors.add(t);
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(executed.get()).isEqualTo(1);
        assertThat(discussions.runs).isEqualTo(1);
        assertThat(errors).hasSize(threads - 1)
                .allSatisfy(e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void rejectedActionsNeverRun() {
        AssistantActionDTO action = proposePost(ALICE, "Doubt in Q12");

        assertThat(service.reject(action.id(), ALICE).status()).isEqualTo("REJECTED");
        assertStatus(() -> service.approve(action.id(), ALICE), HttpStatus.CONFLICT);
        assertThat(discussions.runs).isZero();
    }

    @Test
    void expiredActionsCannotBeApproved() {
        AssistantActionDTO action = proposePost(ALICE, "Doubt in Q12");
        clock.advance(AssistantActionService.TTL.plusSeconds(1));

        assertStatus(() -> service.approve(action.id(), ALICE), HttpStatus.GONE);
        assertThat(discussions.runs).isZero();
        assertThat(service.pending(ALICE)).isEmpty();
    }

    @Test
    void aFailedExecutionIsRecordedAndCannotBeRetriedSilently() {
        discussions.failWith = new ResponseStatusException(HttpStatus.FORBIDDEN, "You are in a live contest");
        AssistantActionDTO action = proposePost(ALICE, "Doubt in Q12");

        AssistantActionDTO result = service.approve(action.id(), ALICE);

        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(result.result()).contains("live contest");
        assertStatus(() -> service.approve(action.id(), ALICE), HttpStatus.CONFLICT);
    }

    @Test
    void identicalPendingProposalsAndFloodsAreRefused() {
        proposePost(ALICE, "Same");
        assertThatThrownBy(() -> proposePost(ALICE, "Same")).isInstanceOf(IllegalStateException.class);

        for (int i = 1; i < AssistantActionService.MAX_PENDING_PER_USER; i++) {
            proposePost(ALICE, "Post " + i);
        }
        assertThatThrownBy(() -> proposePost(ALICE, "One too many"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("waiting for approval");
    }

    @Test
    void aProblemCanBeReportedOnlyOncePerUser() {
        CountingExecutor reports = new CountingExecutor(ActionType.REPORT_PROBLEM);
        service = new AssistantActionService(store.repository, List.of(discussions, reports),
                TransactionOperations.withoutTransaction(), clock);
        Map<String, Object> payload = Map.of("problemId", 7, "problemTitle", "Q7");

        AssistantActionDTO first = service.propose(ALICE, ActionType.REPORT_PROBLEM, payload, "Report Q7");
        service.approve(first.id(), ALICE);

        assertThatThrownBy(() -> service.propose(ALICE, ActionType.REPORT_PROBLEM, payload, "Report Q7 again"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("already reported");
        assertThat(reports.runs).isEqualTo(1);
        // Another user may still report the same problem.
        assertThat(service.propose(MALLORY, ActionType.REPORT_PROBLEM, payload, "Report Q7").status()).isEqualTo("PENDING");
    }

    private static void assertStatus(Runnable call, HttpStatus expected) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ResponseStatusException.class,
                ex -> assertThat(ex.getStatusCode()).isEqualTo(expected));
    }

    static final class CountingExecutor implements ActionExecutor {
        private final ActionType type;
        volatile int runs;
        final List<Integer> users = new ArrayList<>();
        RuntimeException failWith;

        CountingExecutor(ActionType type) {
            this.type = type;
        }

        @Override
        public ActionType type() {
            return type;
        }

        @Override
        public synchronized String execute(int userId, JsonNode payload) {
            runs++;
            users.add(userId);
            if (failWith != null) {
                throw failWith;
            }
            return "Posted \"" + payload.path("title").asText(payload.path("problemTitle").asText()) + "\"";
        }
    }

    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
