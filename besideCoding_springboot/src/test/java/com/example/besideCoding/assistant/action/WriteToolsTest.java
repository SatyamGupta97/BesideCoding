package com.example.besideCoding.assistant.action;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

import com.example.besideCoding.assistant.agent.PostDiscussionTool;
import com.example.besideCoding.assistant.agent.ReportProblemTool;
import com.example.besideCoding.assistant.agent.ToolContext;
import com.example.besideCoding.assistant.context.ProblemContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** The agent's write tools only ever propose; they never write directly. */
class WriteToolsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AssistantActionServiceTest.CountingExecutor discussions;
    private AssistantActionService service;
    private final List<AssistantActionDTO> cards = new ArrayList<>();

    @BeforeEach
    void setUp() {
        discussions = new AssistantActionServiceTest.CountingExecutor(ActionType.POST_DISCUSSION);
        service = new AssistantActionService(new InMemoryActionRepository().repository, List.of(discussions),
                TransactionOperations.withoutTransaction(),
                new AssistantActionServiceTest.MutableClock(Instant.parse("2026-12-05T10:00:00Z")));
    }

    private ToolContext context(boolean locked, Optional<ProblemContext> problem) {
        return new ToolContext(1, problem, locked, cards::add);
    }

    private static ObjectNode post(String title, String type) {
        return MAPPER.createObjectNode().put("title", title).put("description", "How do I solve this?").put("type", type);
    }

    @Test
    void postDiscussionShowsAnApprovalCardAndDoesNotPost() {
        String reply = new PostDiscussionTool(service).execute(post("Doubt in Q12", "Question"), context(false, Optional.empty()));

        assertThat(reply).startsWith("PENDING_APPROVAL").contains("NOT been done");
        assertThat(cards).singleElement().satisfies(card -> {
            assertThat(card.type()).isEqualTo("POST_DISCUSSION");
            assertThat(card.details()).containsEntry("title", "Doubt in Q12");
        });
        assertThat(discussions.runs).isZero();
    }

    @Test
    void postDiscussionIsRefusedDuringALiveContest() {
        String reply = new PostDiscussionTool(service).execute(post("Hint for contest Q", "Question"), context(true, Optional.empty()));

        assertThat(reply).startsWith("REFUSED");
        assertThat(cards).isEmpty();
        assertThat(service.pending(1)).isEmpty();
    }

    @Test
    void postDiscussionValidatesItsArguments() {
        PostDiscussionTool tool = new PostDiscussionTool(service);
        assertThat(tool.execute(post("", "Question"), context(false, Optional.empty()))).contains("title");
        assertThat(tool.execute(post("x", "Spam"), context(false, Optional.empty()))).contains("type must be");
        assertThat(cards).isEmpty();
    }

    @Test
    void reportProblemNeedsAnOpenProblemAndOnlyProposes() {
        ReportProblemTool tool = new ReportProblemTool(service);
        ObjectNode reason = MAPPER.createObjectNode().put("reason", "The answer key says 5 but the correct answer is 6.");

        assertThat(tool.execute(reason, context(false, Optional.empty()))).contains("No problem is open");

        ProblemContext problem = new ProblemContext(12, "Q12", "2+3*2?", "Easy", "Aptitude", null, null, "Integer", List.of());
        assertThat(tool.execute(reason, context(false, Optional.of(problem)))).startsWith("PENDING_APPROVAL");
        assertThat(cards).singleElement().satisfies(card -> {
            assertThat(card.type()).isEqualTo("REPORT_PROBLEM");
            assertThat(card.summary()).contains("Q12", "answer key");
        });
    }
}
