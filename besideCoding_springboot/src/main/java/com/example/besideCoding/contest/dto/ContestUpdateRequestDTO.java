package com.example.besideCoding.contest.dto;

import java.time.LocalDateTime;

import lombok.Data;

/** Admin edit of a contest's details. Problems are not changed here. */
@Data
public class ContestUpdateRequestDTO {
    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Boolean visible;
}
