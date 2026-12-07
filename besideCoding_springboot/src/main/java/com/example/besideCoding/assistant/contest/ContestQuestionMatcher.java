package com.example.besideCoding.assistant.contest;

import java.util.HashSet;
import java.util.Set;

import com.example.besideCoding.assistant.kb.KnowledgeBase;

/**
 * Decides whether a chat message is (part of) a contest problem's statement, so the assistant can
 * refuse to solve questions from a contest that is running right now, no matter who pastes them.
 *
 * <p>Both texts are reduced to sets of distinct words (lower-cased, stop words removed, numbers
 * kept, because "240" and "12" are what make a question specific). A message matches when either:
 * <ul>
 *   <li><b>it contains most of the problem</b>: at least {@value #PROBLEM_COVERAGE} of the
 *       problem's words appear in the message (a whole statement pasted, perhaps with
 *       "solve this:" around it), or</li>
 *   <li><b>it is mostly made of the problem</b>: at least {@value #MIN_SHARED_FOR_PARTIAL} shared
 *       words, and at least {@value #MESSAGE_COVERAGE} of the message's words come from the
 *       problem (half a statement pasted, or a light rewording).</li>
 * </ul>
 * A different question on the same topic shares only a few words ("train", "speed") and passes.
 */
public final class ContestQuestionMatcher {

    static final double PROBLEM_COVERAGE = 0.6;
    static final double MESSAGE_COVERAGE = 0.8;
    static final int MIN_SHARED_FOR_PARTIAL = 6;
    /** Statements with fewer distinct words are too short to recognise reliably. */
    static final int MIN_STATEMENT_WORDS = 4;

    private ContestQuestionMatcher() {
    }

    public static boolean closelyMatches(String message, String statement) {
        Set<String> problemWords = words(statement);
        Set<String> messageWords = words(message);
        if (problemWords.size() < MIN_STATEMENT_WORDS || messageWords.isEmpty()) {
            return false;
        }
        Set<String> shared = new HashSet<>(messageWords);
        shared.retainAll(problemWords);

        boolean containsMostOfProblem = shared.size() >= PROBLEM_COVERAGE * problemWords.size();
        boolean mostlyMadeOfProblem = shared.size() >= MIN_SHARED_FOR_PARTIAL
                && shared.size() >= MESSAGE_COVERAGE * messageWords.size();
        return containsMostOfProblem || mostlyMadeOfProblem;
    }

    private static Set<String> words(String text) {
        return new HashSet<>(KnowledgeBase.tokenize(text));
    }
}
