package com.example.besideCoding.discussion.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.discussion.dto.DiscussionRequestDTO;
import com.example.besideCoding.discussion.model.Discussion;
import com.example.besideCoding.discussion.repository.DiscussionProjection;
import com.example.besideCoding.discussion.repository.DiscussionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DiscussionService {

    public static final Set<String> TYPES = Set.of("Question", "Article", "Contest", "Interview");

    private final DiscussionRepository discussionRepository;

    public void createDiscussion(int userId, DiscussionRequestDTO dto) {
        if (!StringUtils.hasText(dto.getTitle()) || !StringUtils.hasText(dto.getDescription())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title and content are required.");
        }
        if (!TYPES.contains(dto.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category must be Question, Article, Contest or Interview.");
        }
        Discussion d = new Discussion();
        d.setUserId(userId);
        d.setTitle(dto.getTitle().trim());
        d.setDescription(dto.getDescription());
        d.setType(dto.getType());
        d.setCreatedAt(LocalDateTime.now());
        discussionRepository.save(d);
    }

    /** {@code sort} is {@code newest} (default) or {@code mostLiked}; a blank type means all. */
    public List<DiscussionProjection> getFilteredDiscussions(String type, String sort) {
        String effectiveType = StringUtils.hasText(type) ? type : null;
        String effectiveSort = "mostLiked".equals(sort) ? "mostLiked" : "newest";
        return discussionRepository.search(effectiveType, effectiveSort);
    }
}
