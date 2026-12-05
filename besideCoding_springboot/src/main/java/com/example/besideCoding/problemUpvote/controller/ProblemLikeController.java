package com.example.besideCoding.problemUpvote.controller;

import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.problemUpvote.service.ProblemLikeService;

import jakarta.servlet.http.HttpSession;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
public class ProblemLikeController {

    private static final Set<String> STATUSES = Set.of("LIKE", "DISLIKE");

    private final ProblemLikeService service;

    /** Counts are public; {@code userStatus} is filled in when the caller is signed in. */
    @GetMapping("/{problemId}/interactions")
    public ResponseEntity<Map<String, Object>> getInteractions(@PathVariable Long problemId, HttpSession session) {
        Long userId = SessionUser.id(session).map(Integer::longValue).orElse(null);
        return ResponseEntity.ok(service.getInteractionData(problemId, userId));
    }

    @PostMapping("/{problemId}/interact")
    public ResponseEntity<Map<String, Object>> interact(
            @PathVariable Long problemId,
            @RequestBody InteractionRequest request,
            HttpSession session) {
        long userId = SessionUser.requireId(session);
        if (request.getStatus() != null && !STATUSES.contains(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be LIKE, DISLIKE or null.");
        }
        return ResponseEntity.ok(service.toggleInteraction(problemId, userId, request.getStatus()));
    }

    @Data
    public static class InteractionRequest {
        private String status; // "LIKE", "DISLIKE", or null to remove
    }
}
