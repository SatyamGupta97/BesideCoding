package com.example.besideCoding.assistant.contest;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.example.besideCoding.contest.repository.ContestProblemRepository;
import com.example.besideCoding.contestparticipation.repository.ContestParticipantRepository;
import com.example.besideCoding.problem.model.Problems;

import lombok.RequiredArgsConstructor;

/**
 * Single source of truth for "may this user get problem help right now?".
 *
 * <p>Three rules, all enforced server-side:
 * <ul>
 *   <li>a <b>user</b> taking part in a running contest gets no assistant at all until it ends,
 *       so there is nothing to talk the model into;</li>
 *   <li>a <b>message</b> that closely matches the statement of a problem in any running contest
 *       is refused for everyone, so a friend outside the contest can't solve it either;</li>
 *   <li>a <b>problem</b> is locked while it belongs to a running contest: no hints on its page.</li>
 * </ul>
 * Hidden contests count too: the lock errs on the side of protecting the contest.
 */
@Service
@RequiredArgsConstructor
public class ContestLockService {

    private final ContestProblemRepository contestProblemRepository;
    private final ContestParticipantRepository contestParticipantRepository;

    public boolean isProblemLocked(int problemId) {
        return contestProblemRepository.isProblemInActiveContest(problemId, LocalDateTime.now());
    }

    public boolean isUserInLiveContest(int userId) {
        return contestParticipantRepository.isUserInActiveContest(userId, LocalDateTime.now());
    }

    /**
     * True when any of the texts (the new message, or something the user said earlier in the
     * chat) closely matches the statement of a problem in a contest running right now.
     */
    public boolean mentionsLiveContestProblem(Collection<String> texts) {
        List<String> candidates = texts.stream().filter(StringUtils::hasText).toList();
        if (candidates.isEmpty()) {
            return false;
        }
        List<String> statements = contestProblemRepository.findProblemsInActiveContests(LocalDateTime.now()).stream()
                .map(ContestLockService::statement)
                .filter(Objects::nonNull)
                .toList();
        for (String statement : statements) {
            for (String text : candidates) {
                if (ContestQuestionMatcher.closelyMatches(text, statement)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The question text; the options and answer key are deliberately not used. */
    private static String statement(Problems problem) {
        if (StringUtils.hasText(problem.getDescription())) {
            return problem.getDescription();
        }
        return StringUtils.hasText(problem.getTitle()) ? problem.getTitle() : null;
    }
}
