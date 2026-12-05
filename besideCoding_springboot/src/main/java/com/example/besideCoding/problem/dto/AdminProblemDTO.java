package com.example.besideCoding.problem.dto;

import java.sql.Timestamp;

import com.example.besideCoding.problem.model.Problems;

/** Review view for admins: includes the status and report count but still no answer key. */
public record AdminProblemDTO(
        int id,
        String title,
        String description,
        String problemType,
        String category,
        String subCategory,
        String difficulty,
        String company,
        String status,
        int reports,
        Timestamp createdAt) {

    public static AdminProblemDTO from(Problems problem) {
        return new AdminProblemDTO(
                problem.getId(),
                problem.getTitle(),
                problem.getDescription(),
                problem.getProblemType() == null ? null : problem.getProblemType().name(),
                problem.getCategory(),
                problem.getSubCategory(),
                problem.getDifficulty(),
                problem.getCompany(),
                problem.getStatus() == null ? null : problem.getStatus().name(),
                problem.getReports(),
                problem.getCreatedAt());
    }
}
