package com.example.besideCoding.contest.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.besideCoding.contest.dto.ContestCreateRequestDTO;
import com.example.besideCoding.contest.dto.ContestResponseDTO;
import com.example.besideCoding.contest.dto.ContestUpdateRequestDTO;
import com.example.besideCoding.contest.service.ContestService;

import lombok.RequiredArgsConstructor;

/** Restricted to ROLE_ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/contest")
@RequiredArgsConstructor
public class AdminContestController {

    private final ContestService contestService;

    @PostMapping("/create")
    public ResponseEntity<String> createContest(@RequestBody ContestCreateRequestDTO dto) {
        contestService.createContest(dto);
        return ResponseEntity.ok("Contest created successfully.");
    }

    @GetMapping("/all")
    public ResponseEntity<List<ContestResponseDTO>> getAllContests() {
        return ResponseEntity.ok(contestService.getAllContests());
    }

    @PutMapping("/{id}")
    public ContestResponseDTO updateContest(@PathVariable int id, @RequestBody ContestUpdateRequestDTO dto) {
        return contestService.updateContest(id, dto);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> deleteContest(@PathVariable int id) {
        contestService.deleteContest(id);
        return ResponseEntity.noContent().build();
    }
}
