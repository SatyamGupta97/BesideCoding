package com.example.besideCoding.contestsubmission.service;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.contest.model.Contest;
import com.example.besideCoding.contest.repository.ContestProblemRepository;
import com.example.besideCoding.contest.repository.ContestRepository;
import com.example.besideCoding.contestparticipation.repository.ContestParticipantRepository;
import com.example.besideCoding.contestsubmission.dto.ContestSubmissionRequest;
import com.example.besideCoding.contestsubmission.model.ContestSubmission;
import com.example.besideCoding.contestsubmission.repository.ContestSubmissionRepository;
import com.example.besideCoding.problem.AnswerKey;
import com.example.besideCoding.problem.model.Problems;
import com.example.besideCoding.problem.repository.ProblemRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ContestSubmissionService {

    private final ContestSubmissionRepository submissionRepository;
    private final ContestRepository contestRepository;
    private final ContestProblemRepository contestProblemRepository;
    private final ContestParticipantRepository participantRepository;
    private final ProblemRepository problemRepository;

    /**
     * Records (or replaces) the user's answer to one contest problem. Only accepted while the
     * contest is running, for a problem that belongs to it, from a user who joined and has not
     * ended their attempt.
     */
    @Transactional
    public void submitAnswer(int userId, ContestSubmissionRequest req) {
        if (req.getAnswer() == null || req.getAnswer().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide an answer.");
        }
        Contest contest = contestRepository.findById(req.getContestId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contest not found."));

        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(contest.getStartTime()) || now.isAfter(contest.getEndTime())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This contest is not running.");
        }
        if (!contestProblemRepository.existsByContest_IdAndProblem_Id(contest.getId(), req.getProblemId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That problem is not part of this contest.");
        }
        var participation = participantRepository.findByUser_IdAndContest_Id(userId, contest.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Join the contest before submitting."));
        if (participation.isEnded()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You have already ended this contest.");
        }

        Problems problem = problemRepository.findById(req.getProblemId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Problem not found."));
        String correctAnswer = AnswerKey.of(problem.getAdditionalInfo())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "This problem has no answer configured."));
        boolean isCorrect = AnswerKey.matches(correctAnswer, req.getAnswer());

        ContestSubmission submission = submissionRepository
                .findFirstByUserIdAndContestIdAndProblemId(userId, contest.getId(), problem.getId())
                .orElseGet(() -> ContestSubmission.builder()
                        .userId(userId)
                        .contestId(contest.getId())
                        .problemId(problem.getId())
                        .build());
        submission.setAnswer(req.getAnswer().trim());
        submission.setCorrect(isCorrect);
        submission.setSubmittedAt(Timestamp.valueOf(now));
        submissionRepository.save(submission);
    }
}
