package com.example.besideCoding.contestsubmission.dto;

import lombok.Data;

/** The submitting user comes from the session. */
@Data
public class ContestSubmissionRequest {
    private int contestId;
    private int problemId;
    private String answer;
}
