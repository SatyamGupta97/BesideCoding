package com.example.besideCoding.discussion.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.discussion.dto.DiscussionFilterRequestDTO;
import com.example.besideCoding.discussion.dto.DiscussionRequestDTO;
import com.example.besideCoding.discussion.repository.DiscussionProjection;
import com.example.besideCoding.discussion.service.DiscussionService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/discussions")
@RequiredArgsConstructor
public class DiscussionController {

    private final DiscussionService discussionService;

    @PostMapping
    public ResponseEntity<Void> create(@RequestBody DiscussionRequestDTO dto, HttpSession session) {
        discussionService.createDiscussion(SessionUser.requireId(session), dto);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public List<DiscussionProjection> getAll() {
        return discussionService.getFilteredDiscussions(null, "newest");
    }

    @GetMapping("/type/{type}")
    public List<DiscussionProjection> getByType(@PathVariable String type) {
        return discussionService.getFilteredDiscussions(type, "newest");
    }

    @GetMapping("/newest")
    public List<DiscussionProjection> getNewest() {
        return discussionService.getFilteredDiscussions(null, "newest");
    }

    @GetMapping("/most-liked")
    public List<DiscussionProjection> getMostLiked() {
        return discussionService.getFilteredDiscussions(null, "mostLiked");
    }

    @PostMapping("/filter")
    public List<DiscussionProjection> getFilteredDiscussions(@RequestBody(required = false) DiscussionFilterRequestDTO filterDto) {
        if (filterDto == null) {
            return discussionService.getFilteredDiscussions(null, null);
        }
        return discussionService.getFilteredDiscussions(filterDto.getType(), filterDto.getSort());
    }
}
