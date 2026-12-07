package com.example.besideCoding.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.besideCoding.assistant.agent.AssistantAgent;
import com.example.besideCoding.assistant.context.ProblemContextService;
import com.example.besideCoding.assistant.contest.ContestLockService;
import com.example.besideCoding.assistant.retrieval.HybridRetriever;

/**
 * The contest guards must refuse before the model is ever called, and must not use up the
 * user's hourly allowance.
 */
class AssistantContestGuardTest {

    private static final int USER = 7;
    private static final String PASTED =
            "A 240 m long train crosses a pole in 12 seconds. What is its speed in km/h?";

    private ContestLockService contestLock;
    private AssistantAgent agent;
    private AssistantRateLimiter rateLimiter;
    private AssistantService service;

    @BeforeEach
    void setUp() {
        AssistantProperties properties = new AssistantProperties();
        properties.setApiKey("test-key");
        contestLock = mock(ContestLockService.class);
        agent = mock(AssistantAgent.class);
        rateLimiter = mock(AssistantRateLimiter.class);
        when(rateLimiter.tryAcquire(anyInt(), anyInt())).thenReturn(true);
        HybridRetriever retriever = mock(HybridRetriever.class);
        when(retriever.search(any(), anyInt(), any())).thenReturn(List.of());
        ProblemContextService problems = mock(ProblemContextService.class);
        when(problems.load(any())).thenReturn(Optional.empty());

        service = new AssistantService(properties, retriever, problems, contestLock,
                new AssistantPromptBuilder(properties), agent, rateLimiter, Runnable::run);
    }

    @Test
    void aContestantGetsNoAssistantAtAll() throws Exception {
        when(contestLock.isUserInLiveContest(USER)).thenReturn(true);

        RecordingEmitter emitter = ask("How do I change my profile picture?");   // even a site question

        assertThat(emitter.events()).anyMatch(e -> e.contains("blocked") && e.contains(AssistantService.PAUSED_DURING_CONTEST));
        verify(agent, never()).run(any(), any(), any(), any());
        verify(rateLimiter, never()).tryAcquire(anyInt(), anyInt());
    }

    @Test
    void anyoneElsePastingALiveContestQuestionIsRefused() throws Exception {
        when(contestLock.isUserInLiveContest(USER)).thenReturn(false);
        when(contestLock.mentionsLiveContestProblem(any())).thenReturn(true);

        RecordingEmitter emitter = ask(PASTED);

        assertThat(emitter.events()).anyMatch(e -> e.contains("blocked") && e.contains(AssistantService.LIVE_CONTEST_QUESTION));
        verify(agent, never()).run(any(), any(), any(), any());
        verify(rateLimiter, never()).tryAcquire(anyInt(), anyInt());
    }

    @Test
    void earlierMessagesInTheChatAreCheckedToo() throws Exception {
        when(contestLock.isUserInLiveContest(USER)).thenReturn(false);
        when(contestLock.mentionsLiveContestProblem(List.of("solve the above", PASTED))).thenReturn(true);

        RecordingEmitter emitter = ask("solve the above",
                List.of(new AssistantChatRequest.ChatTurn("user", PASTED),
                        new AssistantChatRequest.ChatTurn("assistant", "Sorry, I can't help with that.")));

        assertThat(emitter.events()).anyMatch(e -> e.contains(AssistantService.LIVE_CONTEST_QUESTION));
        verify(agent, never()).run(any(), any(), any(), any());
    }

    @Test
    void otherQuestionsStillReachTheModel() throws Exception {
        when(contestLock.isUserInLiveContest(USER)).thenReturn(false);
        when(contestLock.mentionsLiveContestProblem(any())).thenReturn(false);

        ask("How do I convert m/s to km/h?");

        verify(agent).run(any(), any(), any(), any());
    }

    private RecordingEmitter ask(String message) {
        return ask(message, List.of());
    }

    private RecordingEmitter ask(String message, List<AssistantChatRequest.ChatTurn> history) {
        RecordingEmitter emitter = new RecordingEmitter();
        service.stream(new AssistantChatRequest(message, null, history), USER, emitter);
        return emitter;
    }

    /** Captures what would be streamed to the browser. */
    static class RecordingEmitter extends SseEmitter {
        private final List<String> events = new ArrayList<>();

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            StringBuilder text = new StringBuilder();
            builder.build().forEach(part -> text.append(part.getData()));
            events.add(text.toString());
        }

        List<String> events() {
            return events;
        }
    }
}
