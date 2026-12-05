package com.example.besideCoding.discussion.dto;

import lombok.Data;

/** The author is the signed-in user; it is not part of the request. */
@Data
public class DiscussionRequestDTO {
    private String title;
    private String description;
    private String type; // Question, Article, Contest or Interview
}
