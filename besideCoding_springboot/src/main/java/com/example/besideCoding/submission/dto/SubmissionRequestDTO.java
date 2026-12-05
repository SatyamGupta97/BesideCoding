package com.example.besideCoding.submission.dto;

import lombok.Data;

/** The submitting user is taken from the session, never from this body. */
@Data
public class SubmissionRequestDTO {
    private int problemId;
    private String answer;
}
