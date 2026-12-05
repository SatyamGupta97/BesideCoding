package com.example.besideCoding.contest.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.contest.dto.ContestProblemDTO;
import com.example.besideCoding.contest.dto.ContestResponseDTO;
import com.example.besideCoding.contest.dto.ContestSolutionDTO;
import com.example.besideCoding.contest.service.ContestService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/contests")
@RequiredArgsConstructor
public class PublicContestController {

    private final ContestService contestService;

    @GetMapping("/upcoming")
    public ResponseEntity<List<ContestResponseDTO>> getUpcomingContests() {
        return ResponseEntity.ok(contestService.getUpcomingContests());
    }

    @GetMapping("/active")
    public ResponseEntity<List<ContestResponseDTO>> getActiveContests() {
        return ResponseEntity.ok(contestService.getActiveContests());
    }

    @GetMapping("/past")
    public ResponseEntity<List<ContestResponseDTO>> getPastContests() {
        return ResponseEntity.ok(contestService.getPastContests());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ContestResponseDTO> getContestById(@PathVariable("id") Integer id) {
        return ResponseEntity.ok(contestService.getContestById(id));
    }

    @GetMapping("/{contestId}/problems")
    public ResponseEntity<List<ContestProblemDTO>> getContestProblems(@PathVariable Integer contestId, HttpServletRequest request) {
        return ResponseEntity.ok(contestService.getContestProblems(contestId, request.isUserInRole("ADMIN")));
    }

    @GetMapping("/{contestId}/problem/{index}")
    public ContestProblemDTO getProblemByIndex(@PathVariable Integer contestId, @PathVariable int index, HttpServletRequest request) {
        return contestService.getProblemByIndex(contestId, index, request.isUserInRole("ADMIN"));
    }

    /** The signed-in user's answers with the official solutions, after the contest ends. */
    @GetMapping("/{contestId}/submissions")
    public List<ContestSolutionDTO> getUserSubmissionsForContest(@PathVariable Integer contestId, HttpServletRequest request) {
        int userId = SessionUser.requireId(request.getSession(false));
        return contestService.getUserSolutions(contestId, userId, request.isUserInRole("ADMIN"));
    }
}
