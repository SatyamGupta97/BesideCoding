package com.example.besideCoding.assistant.action;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.besideCoding.auth.SessionUser;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/** The user's side of the approval step. Always scoped to the session user. */
@RestController
@RequestMapping("/api/assistant/actions")
@RequiredArgsConstructor
public class AssistantActionController {

    private final AssistantActionService actions;

    @GetMapping("/pending")
    public List<AssistantActionDTO> pending(HttpSession session) {
        return actions.pending(SessionUser.requireId(session));
    }

    @PostMapping("/{id}/approve")
    public AssistantActionDTO approve(@PathVariable String id, HttpSession session) {
        return actions.approve(id, SessionUser.requireId(session));
    }

    @PostMapping("/{id}/reject")
    public AssistantActionDTO reject(@PathVariable String id, HttpSession session) {
        return actions.reject(id, SessionUser.requireId(session));
    }
}
