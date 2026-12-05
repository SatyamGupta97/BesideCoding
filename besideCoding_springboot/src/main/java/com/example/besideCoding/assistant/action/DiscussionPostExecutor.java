package com.example.besideCoding.assistant.action;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.assistant.contest.ContestLockService;
import com.example.besideCoding.discussion.dto.DiscussionRequestDTO;
import com.example.besideCoding.discussion.service.DiscussionService;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/** Posts a discussion as the approving user. */
@Component
@RequiredArgsConstructor
public class DiscussionPostExecutor implements ActionExecutor {

    private final DiscussionService discussionService;
    private final ContestLockService contestLockService;

    @Override
    public ActionType type() {
        return ActionType.POST_DISCUSSION;
    }

    @Override
    public String execute(int userId, JsonNode payload) {
        // Re-checked at approval time: the user may have joined a contest after the proposal.
        if (contestLockService.isUserInLiveContest(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are in a live contest, so posting to Discussions is paused until it ends.");
        }
        DiscussionRequestDTO dto = new DiscussionRequestDTO();
        dto.setTitle(payload.path("title").asText());
        dto.setDescription(payload.path("description").asText());
        dto.setType(payload.path("type").asText());
        discussionService.createDiscussion(userId, dto);
        return "Posted \"" + dto.getTitle() + "\" to Discussions (" + dto.getType() + ").";
    }
}
