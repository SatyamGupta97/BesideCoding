package com.example.besideCoding.contest.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.contest.dto.ContestLeaderboardDTO;
import com.example.besideCoding.contest.model.Contest;
import com.example.besideCoding.contest.repository.ContestRepository;
import com.example.besideCoding.contestsubmission.model.ContestSubmission;
import com.example.besideCoding.contestsubmission.repository.ContestSubmissionRepository;
import com.example.besideCoding.signup.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Ranks contest participants: +4 per correct answer, -1 per wrong one; ties are broken by the
 * earlier last submission. Computed in Java so it does not depend on database-specific SQL.
 */
@Service
@RequiredArgsConstructor
public class ContestLeaderboardService {

    static final int POINTS_CORRECT = 4;
    static final int POINTS_WRONG = -1;

    private final ContestSubmissionRepository submissionRepository;
    private final ContestRepository contestRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<ContestLeaderboardDTO> getLeaderboard(Integer contestId) {
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contest not found."));
        int totalProblems = contest.getContestProblems() == null ? 0 : contest.getContestProblems().size();

        List<ContestSubmission> submissions = submissionRepository.findByContestId(contestId);
        Map<Integer, String> names = new HashMap<>();
        userRepository.findAllById(submissions.stream().map(ContestSubmission::getUserId).distinct().toList())
                .forEach(user -> names.put(user.getId(), user.getName()));

        return rank(submissions, names, contest.getStartTime(), totalProblems);
    }

    static List<ContestLeaderboardDTO> rank(
            List<ContestSubmission> submissions,
            Map<Integer, String> names,
            LocalDateTime contestStart,
            int totalProblems) {

        Map<Integer, Entry> byUser = new LinkedHashMap<>();
        for (ContestSubmission submission : submissions) {
            Entry entry = byUser.computeIfAbsent(submission.getUserId(), Entry::new);
            if (submission.isCorrect()) {
                entry.correct++;
                entry.score += POINTS_CORRECT;
            } else {
                entry.score += POINTS_WRONG;
            }
            LocalDateTime at = submission.getSubmittedAt() == null ? null : submission.getSubmittedAt().toLocalDateTime();
            if (at != null && (entry.lastSubmission == null || at.isAfter(entry.lastSubmission))) {
                entry.lastSubmission = at;
            }
        }

        List<Entry> entries = new ArrayList<>(byUser.values());
        entries.sort(Comparator.comparingInt((Entry e) -> -e.score)
                .thenComparingLong(e -> elapsedSeconds(contestStart, e.lastSubmission)));

        List<ContestLeaderboardDTO> result = new ArrayList<>();
        int rank = 1;
        for (Entry entry : entries) {
            String name = names.getOrDefault(entry.userId, "User " + entry.userId);
            result.add(new ContestLeaderboardDTO(rank++, name, entry.correct, totalProblems, entry.score,
                    format(elapsedSeconds(contestStart, entry.lastSubmission))));
        }
        return result;
    }

    private static long elapsedSeconds(LocalDateTime start, LocalDateTime last) {
        if (start == null || last == null) {
            return Long.MAX_VALUE;
        }
        return Math.max(0, Duration.between(start, last).getSeconds());
    }

    private static String format(long seconds) {
        if (seconds == Long.MAX_VALUE) {
            return "--:--:--";
        }
        return String.format("%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
    }

    private static final class Entry {
        final int userId;
        int correct;
        int score;
        LocalDateTime lastSubmission;

        Entry(int userId) {
            this.userId = userId;
        }
    }

}
