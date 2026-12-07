package com.example.besideCoding.assistant.contest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Uses real questions from db/sample-problems.sql and db/demo-data.sql. */
class ContestQuestionMatcherTest {

    private static final String TRAIN =
            "A 240 m long train crosses a pole in 12 seconds. What is its speed in km/h?";
    private static final String FIFO =
            "Reference string: 1, 2, 3, 4, 1, 2, 5, 1, 2, 3, 4, 5 with 3 frames and FIFO replacement. "
                    + "How many page faults occur?";
    private static final String CLOCK =
            "What is the angle (in degrees) between the hour and minute hands of a clock at 3:40?";

    // ---- pasted questions are recognised ----

    @Test
    void theWholeStatementPastedAsIs() {
        assertThat(ContestQuestionMatcher.closelyMatches(TRAIN, TRAIN)).isTrue();
        assertThat(ContestQuestionMatcher.closelyMatches(FIFO, FIFO)).isTrue();
    }

    @Test
    void theStatementWrappedInARequest() {
        assertThat(ContestQuestionMatcher.closelyMatches(
                "pls solve this quickly, contest is going on: " + TRAIN + " just give me the number", TRAIN)).isTrue();
    }

    @Test
    void differentCaseAndPunctuation() {
        assertThat(ContestQuestionMatcher.closelyMatches(
                "a 240m long train crosses a pole in 12 seconds what is its speed in km h", TRAIN)).isTrue();
    }

    @Test
    void aLightRewording() {
        assertThat(ContestQuestionMatcher.closelyMatches(
                "train of 240 m crosses pole in 12 seconds, find speed in km/h", TRAIN)).isTrue();
        assertThat(ContestQuestionMatcher.closelyMatches(
                "angle between hour and minute hands of clock at 3:40 in degrees?", CLOCK)).isTrue();
    }

    @Test
    void onlyPartOfALongerStatement() {
        assertThat(ContestQuestionMatcher.closelyMatches(
                "reference string 1 2 3 4 1 2 5 1 2 3 4 5, 3 frames, FIFO, how many faults", FIFO)).isTrue();
    }

    // ---- other questions still get answered ----

    @Test
    void aDifferentQuestionOnTheSameTopic() {
        assertThat(ContestQuestionMatcher.closelyMatches(
                "A 150 m train passes a 300 m platform in 15 s. Find its speed.", TRAIN)).isFalse();
        assertThat(ContestQuestionMatcher.closelyMatches(
                "How does the LRU page replacement algorithm work?", FIFO)).isFalse();
    }

    @Test
    void conceptQuestionsAndSiteQuestions() {
        assertThat(ContestQuestionMatcher.closelyMatches("How do I convert m/s to km/h?", TRAIN)).isFalse();
        assertThat(ContestQuestionMatcher.closelyMatches("How does the contest leaderboard work?", CLOCK)).isFalse();
        assertThat(ContestQuestionMatcher.closelyMatches("what is a clock angle formula", CLOCK)).isFalse();
    }

    @Test
    void emptyTextsNeverMatch() {
        assertThat(ContestQuestionMatcher.closelyMatches("", TRAIN)).isFalse();
        assertThat(ContestQuestionMatcher.closelyMatches(TRAIN, "")).isFalse();
        assertThat(ContestQuestionMatcher.closelyMatches(TRAIN, null)).isFalse();
    }
}
