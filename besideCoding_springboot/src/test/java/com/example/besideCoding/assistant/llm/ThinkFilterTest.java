package com.example.besideCoding.assistant.llm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ThinkFilterTest {

    private static String run(String... chunks) {
        StringBuilder out = new StringBuilder();
        OpenAiStreamingClient.ThinkFilter filter = new OpenAiStreamingClient.ThinkFilter(out::append);
        for (String chunk : chunks) {
            filter.accept(chunk);
        }
        return out.toString();
    }

    @Test
    void passesPlainTextThrough() {
        assertThat(run("Hello ", "world")).isEqualTo("Hello world");
    }

    @Test
    void dropsReasoningEvenWhenTagsAreSplitAcrossChunks() {
        assertThat(run("<thi", "nk>secret plan</th", "ink>Answer")).isEqualTo("Answer");
        assertThat(run("Before <think>x</think> after")).isEqualTo("Before  after");
    }

    @Test
    void doesNotSwallowTextThatOnlyLooksLikeATagStart() {
        assertThat(run("a < b and <t", "able>")).isEqualTo("a < b and <table>");
    }
}
