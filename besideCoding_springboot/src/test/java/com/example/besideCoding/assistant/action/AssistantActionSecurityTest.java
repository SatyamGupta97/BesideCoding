package com.example.besideCoding.assistant.action;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.auth.ApiExceptionHandler;
import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.config.SecurityConfig;
import com.example.besideCoding.signup.model.Users;
import com.example.besideCoding.signup.repository.UserRepository;

/** Access rules for the approval endpoints at the HTTP layer. */
@WebMvcTest(controllers = AssistantActionController.class)
@Import({SecurityConfig.class, ApiExceptionHandler.class})
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:5173")
class AssistantActionSecurityTest {

    private static final String ORIGIN = "http://localhost:5173";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AssistantActionService actions;

    @MockitoBean
    private UserRepository userRepository;

    @BeforeEach
    void users() {
        Users alice = new Users();
        alice.setId(1);
        alice.setStatus(Users.Status.active);
        when(userRepository.findById(anyInt())).thenReturn(Optional.empty());
        when(userRepository.findById(1)).thenReturn(Optional.of(alice));
    }

    @Test
    void anonymousUsersCannotApprove() throws Exception {
        mvc.perform(post("/api/assistant/actions/abc/approve").header("Origin", ORIGIN)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/assistant/actions/pending")).andExpect(status().isUnauthorized());
        verify(actions, never()).approve(anyString(), anyInt());
    }

    @Test
    void approvalFromAForeignSiteIsRejected() throws Exception {
        mvc.perform(post("/api/assistant/actions/abc/approve").header("Origin", "https://evil.example")
                        .sessionAttr(SessionUser.USER_ID, 1))
                .andExpect(status().isForbidden());
        verify(actions, never()).approve(anyString(), anyInt());
    }

    @Test
    void theSessionUserIsThePersonApproving() throws Exception {
        when(actions.approve("abc", 1)).thenReturn(new AssistantActionDTO("abc", "POST_DISCUSSION", "Post",
                Map.of(), "EXECUTED", LocalDateTime.now(), "Posted"));

        mvc.perform(post("/api/assistant/actions/abc/approve").header("Origin", ORIGIN).sessionAttr(SessionUser.USER_ID, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTED"));
        verify(actions).approve("abc", 1);
    }

    @Test
    void someoneElsesActionLooksLikeItDoesNotExist() throws Exception {
        when(actions.approve("not-mine", 1)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Action not found."));

        mvc.perform(post("/api/assistant/actions/not-mine/approve").header("Origin", ORIGIN).sessionAttr(SessionUser.USER_ID, 1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Action not found."));
    }
}
