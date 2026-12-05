package com.example.besideCoding.dashboard.service;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.besideCoding.contest.model.Contest;
import com.example.besideCoding.contest.repository.ContestRepository;
import com.example.besideCoding.contestsubmission.repository.ContestSubmissionRepository;
import com.example.besideCoding.dashboard.dto.DashboardStatsDTO;
import com.example.besideCoding.problem.repository.ProblemRepository;
import com.example.besideCoding.problem.service.ProblemService;
import com.example.besideCoding.signup.repository.UserRepository;
import com.example.besideCoding.submission.repository.SubmissionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final UserRepository userRepository;
    private final ProblemRepository problemRepository;
    private final ContestRepository contestRepository;
    private final SubmissionRepository submissionRepository;
    private final ContestSubmissionRepository contestSubmissionRepository;
    private final ProblemService problemService;

    public DashboardStatsDTO getDashboardStats() {
        Map<String, Long> problemCounts = problemService.getProblemCountsByDifficulty();

        return DashboardStatsDTO.builder()
                .totalUsers(userRepository.count())
                .totalProblems(problemRepository.count())
                .totalContests(contestRepository.count())
                .totalSubmissions(submissionRepository.count() + contestSubmissionRepository.count())
                .problemCountsByDifficulty(problemCounts)
                .contestCounts(calculateContestCounts())
                .build();
    }

    /** Uses the same clock and zone as the contest endpoints (server time, UTC). */
    private DashboardStatsDTO.ContestCounts calculateContestCounts() {
        LocalDateTime now = LocalDateTime.now();
        long upcoming = 0;
        long active = 0;
        long past = 0;

        for (Contest contest : contestRepository.findAll()) {
            if (now.isBefore(contest.getStartTime())) {
                upcoming++;
            } else if (now.isAfter(contest.getEndTime())) {
                past++;
            } else {
                active++;
            }
        }
        return DashboardStatsDTO.ContestCounts.builder().upcoming(upcoming).active(active).past(past).build();
    }
}
