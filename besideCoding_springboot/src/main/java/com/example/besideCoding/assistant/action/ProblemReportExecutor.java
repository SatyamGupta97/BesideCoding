package com.example.besideCoding.assistant.action;

import org.springframework.stereotype.Component;

import com.example.besideCoding.problem.service.ProblemService;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/** Flags a problem for admin review (increments its report count). */
@Component
@RequiredArgsConstructor
public class ProblemReportExecutor implements ActionExecutor {

    private final ProblemService problemService;

    @Override
    public ActionType type() {
        return ActionType.REPORT_PROBLEM;
    }

    @Override
    public String execute(int userId, JsonNode payload) {
        int problemId = payload.path("problemId").asInt();
        problemService.reportProblem(problemId);
        return "Reported \"" + payload.path("problemTitle").asText() + "\" to the admins for review.";
    }
}
