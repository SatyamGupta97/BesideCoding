package com.example.besideCoding.submission.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.submission.dto.SubmissionRequestDTO;
import com.example.besideCoding.submission.service.SubmissionService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SubmissionController {

    private final SubmissionService submissionService;

    @PostMapping("/submit")
    public ResponseEntity<Map<String, String>> submitAnswer(@RequestBody SubmissionRequestDTO request, HttpSession session) {
        int userId = SessionUser.requireId(session);
        return ResponseEntity.ok(Map.of("status", submissionService.submitAnswer(userId, request)));
    }
}
