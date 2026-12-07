package com.example.besideCoding.contestparticipation.controller;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.contest.model.Contest;
import com.example.besideCoding.contest.repository.ContestRepository;
import com.example.besideCoding.contestparticipation.service.ContestParticipantService;
import com.example.besideCoding.signup.model.Users;
import com.example.besideCoding.signup.repository.UserRepository;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/** Participation always applies to the signed-in user. */
@RestController
@RequestMapping("/api/contest-participant")
@RequiredArgsConstructor
public class ContestParticipantController {

    private final ContestParticipantService service;
    private final UserRepository userRepo;
    private final ContestRepository contestRepo;

    @PostMapping("/join")
    public ResponseEntity<String> joinContest(@RequestParam Integer contestId, HttpSession session) {
        Users user = currentUser(session);
        Contest contest = contest(contestId);

        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(contest.getStartTime()) || now.isAfter(contest.getEndTime())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("This contest is not running.");
        }
        if (service.hasUserEndedContest(user, contest)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("User already ended this contest");
        }
        service.markUserJoined(user.getId(), contest.getId());
        return ResponseEntity.ok("User joined contest");
    }

    @PostMapping("/end")
    public ResponseEntity<String> endContest(@RequestParam Integer contestId, HttpSession session) {
        if (service.markUserEnded(currentUser(session), contest(contestId))) {
            return ResponseEntity.ok("User contest participation marked as ended");
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Participation record not found for this user and contest.");
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getParticipationStatus(@RequestParam Integer contestId, HttpSession session) {
        Users user = currentUser(session);
        return contestRepo.findById(contestId)
                .map(contest -> ResponseEntity.ok(Map.<String, Object>of(
                        "hasEnded", service.hasUserEndedContest(user, contest),
                        "hasJoined", service.hasUserJoined(user, contest))))
                .orElseGet(() -> ResponseEntity.ok(Map.of("hasEnded", false, "hasJoined", false)));
    }

    private Users currentUser(HttpSession session) {
        return userRepo.findById(SessionUser.requireId(session))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first."));
    }

    private Contest contest(Integer contestId) {
        return contestRepo.findById(contestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contest not found."));
    }
}
