package com.example.besideCoding.submission.service;

import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.assistant.contest.ContestLockService;
import com.example.besideCoding.problem.AnswerKey;
import com.example.besideCoding.problem.model.Problems;
import com.example.besideCoding.problem.repository.ProblemRepository;
import com.example.besideCoding.submission.dto.SubmissionRequestDTO;
import com.example.besideCoding.submission.model.ProblemSubmitted;
import com.example.besideCoding.submission.repository.SubmissionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final ProblemRepository problemRepository;
    private final ContestLockService contestLockService;

    /** Grades a practice submission and returns {@code "solved"} or {@code "unsolved"}. */
    public String submitAnswer(int userId, SubmissionRequestDTO request) {
        if (request.getAnswer() == null || request.getAnswer().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter or select an answer.");
        }
        Problems problem = problemRepository.findById(request.getProblemId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Problem not found."));

        // Practice grading would reveal the answer of a live contest problem one guess at a time.
        if (contestLockService.isProblemLocked(problem.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "This problem is part of a live contest. Submit it from the contest page.");
        }

        String correctAnswer = AnswerKey.of(problem.getAdditionalInfo())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "This problem has no answer configured yet."));

        boolean isCorrect = AnswerKey.matches(correctAnswer, request.getAnswer());

        ProblemSubmitted submitted = new ProblemSubmitted();
        submitted.setUserId(userId);
        submitted.setProblemId(problem.getId());
        submitted.setSubmittedTime(LocalDateTime.now());
        submitted.setSubmittedStatus(isCorrect ? "solved" : "unsolved");
        submissionRepository.save(submitted);

        return submitted.getSubmittedStatus();
    }
}
