package com.example.besideCoding.problem;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AnswerKeyTest {

    @Test
    void readsTheAnswerFromAdditionalInfo() {
        assertThat(AnswerKey.of("{\"options\":[\"a\",\"b\"],\"answer\":\"b\"}")).contains("b");
        assertThat(AnswerKey.of("{\"answer\":42}")).contains("42");
    }

    @Test
    void missingOrBrokenAnswersAreEmpty() {
        assertThat(AnswerKey.of(null)).isEmpty();
        assertThat(AnswerKey.of("{\"options\":[]}")).isEmpty();
        assertThat(AnswerKey.of("not json")).isEmpty();
    }

    @Test
    void comparisonIgnoresCaseAndSurroundingSpace() {
        assertThat(AnswerKey.matches("Paris", "  paris ")).isTrue();
        assertThat(AnswerKey.matches("12", "13")).isFalse();
        assertThat(AnswerKey.matches("12", null)).isFalse();
    }
}
