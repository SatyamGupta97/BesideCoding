package com.example.besideCoding.assistant.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.besideCoding.contest.repository.ContestProblemRepository;
import com.example.besideCoding.contestparticipation.repository.ContestParticipantRepository;
import com.example.besideCoding.problem.model.Problems;

class ContestLockServiceTest {

    private static final String LIVE_STATEMENT =
            "A 240 m long train crosses a pole in 12 seconds. What is its speed in km/h?";

    private ContestProblemRepository contestProblems;
    private ContestLockService service;

    @BeforeEach
    void setUp() {
        contestProblems = mock(ContestProblemRepository.class);
        service = new ContestLockService(contestProblems, mock(ContestParticipantRepository.class));
    }

    @Test
    void aPastedLiveContestQuestionIsRecognised() {
        liveProblems(problem("Train crossing a pole", LIVE_STATEMENT));

        assertThat(service.mentionsLiveContestProblem(List.of("solve: " + LIVE_STATEMENT))).isTrue();
    }

    @Test
    void aStatementPastedEarlierInTheChatIsRecognisedToo() {
        liveProblems(problem("Train crossing a pole", LIVE_STATEMENT));

        assertThat(service.mentionsLiveContestProblem(List.of("now solve the above", LIVE_STATEMENT))).isTrue();
    }

    @Test
    void ordinaryQuestionsPassWhenAContestIsRunning() {
        liveProblems(problem("Train crossing a pole", LIVE_STATEMENT));

        assertThat(service.mentionsLiveContestProblem(List.of("How do contests work?", "how do I convert m/s to km/h"))).isFalse();
    }

    @Test
    void nothingIsBlockedWhenNoContestIsRunning() {
        liveProblems();

        assertThat(service.mentionsLiveContestProblem(List.of(LIVE_STATEMENT))).isFalse();
    }

    @Test
    void aProblemWithoutADescriptionFallsBackToItsTitle() {
        liveProblems(problem("Probability of exactly two heads when three fair coins are tossed", null));

        assertThat(service.mentionsLiveContestProblem(
                List.of("probability of exactly two heads when three fair coins are tossed?"))).isTrue();
    }

    @Test
    void blankMessagesDoNotQueryTheDatabase() {
        assertThat(service.mentionsLiveContestProblem(List.of("", "  "))).isFalse();
        verify(contestProblems, never()).findProblemsInActiveContests(any());
    }

    private void liveProblems(Problems... problems) {
        when(contestProblems.findProblemsInActiveContests(any())).thenReturn(List.of(problems));
    }

    private static Problems problem(String title, String description) {
        Problems problem = new Problems();
        problem.setTitle(title);
        problem.setDescription(description);
        return problem;
    }
}
