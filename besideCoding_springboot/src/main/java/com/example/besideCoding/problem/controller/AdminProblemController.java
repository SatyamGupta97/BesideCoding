package com.example.besideCoding.problem.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.problem.dto.AdminProblemDTO;
import com.example.besideCoding.problem.model.Problems;
import com.example.besideCoding.problem.service.ProblemService;

import lombok.RequiredArgsConstructor;

/** Review queue for contributed problems. Restricted to ROLE_ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/problems")
@RequiredArgsConstructor
public class AdminProblemController {

    private final ProblemService problemService;

    @GetMapping
    public List<AdminProblemDTO> byStatus(@RequestParam(defaultValue = "Need_Approval") String status) {
        return problemService.getProblemsByStatus(parse(status)).stream().map(AdminProblemDTO::from).toList();
    }

    /** Problems users reported as wrong or unclear, most reported first. */
    @GetMapping("/reported")
    public List<AdminProblemDTO> reported() {
        return problemService.getReportedProblems().stream().map(AdminProblemDTO::from).toList();
    }

    @PutMapping("/{id}/status")
    public AdminProblemDTO setStatus(@PathVariable int id, @RequestBody Map<String, String> body) {
        return AdminProblemDTO.from(problemService.setStatus(id, parse(body.get("status"))));
    }

    private static Problems.Status parse(String status) {
        try {
            return Problems.Status.valueOf(status);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Status must be one of Live, Hold, Need_Approval, Edit_Required.");
        }
    }
}
