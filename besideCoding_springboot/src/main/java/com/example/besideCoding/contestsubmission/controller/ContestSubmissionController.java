package com.example.besideCoding.contestsubmission.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.contestsubmission.dto.ContestSubmissionRequest;
import com.example.besideCoding.contestsubmission.service.ContestSubmissionService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ContestSubmissionController {

    private final ContestSubmissionService submissionService;

    @PostMapping("/submit-contest")
    public ResponseEntity<String> submitContestAnswer(@RequestBody ContestSubmissionRequest request, HttpSession session) {
        submissionService.submitAnswer(SessionUser.requireId(session), request);
        return ResponseEntity.ok("Submission recorded");
    }
}
