package com.example.besideCoding.auth;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;

import com.example.besideCoding.config.SecurityConfig;
import com.example.besideCoding.signup.controller.UserController;
import com.example.besideCoding.signup.model.Users;
import com.example.besideCoding.signup.repository.UserRepository;
import com.example.besideCoding.signup.service.UserService;

@WebMvcTest(controllers = UserController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:5173")
class SecurityRulesTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private RestClient restClient;

    private final Users member = user(1, false, Users.Status.active);
    private final Users admin = user(2, true, Users.Status.active);
    private final Users banned = user(3, false, Users.Status.banned);

    @BeforeEach
    void users() {
        when(userRepository.findById(anyInt())).thenReturn(Optional.empty());
        when(userRepository.findById(1)).thenReturn(Optional.of(member));
        when(userRepository.findById(2)).thenReturn(Optional.of(admin));
        when(userRepository.findById(3)).thenReturn(Optional.of(banned));
        when(userService.getAllUsers()).thenReturn(List.of(member, admin));
    }

    @Test
    void anonymousCallersCannotReachAdminRoutes() throws Exception {
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void ordinaryUsersAreForbiddenFromAdminRoutes() throws Exception {
        mvc.perform(get("/api/admin/users").sessionAttr(SessionUser.USER_ID, 1)).andExpect(status().isForbidden());
    }

    @Test
    void adminsCanListUsers() throws Exception {
        mvc.perform(get("/api/admin/users").sessionAttr(SessionUser.USER_ID, 2)).andExpect(status().isOk());
    }

    @Test
    void bannedUsersLoseTheirSessionImmediately() throws Exception {
        mvc.perform(post("/api/profile/edit").param("data", "{}").sessionAttr(SessionUser.USER_ID, 3)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void writesFromForeignOriginsAreRejected() throws Exception {
        mvc.perform(post("/api/logout").header("Origin", "https://evil.example")).andExpect(status().isForbidden());
        mvc.perform(post("/api/logout").header("Origin", "http://localhost:5173")).andExpect(status().isOk());
    }

    @Test
    void signInStaysPublic() throws Exception {
        mvc.perform(post("/api/signin").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"x\"}"))
                .andExpect(status().isUnauthorized()); // reaches the controller: bad credentials, not blocked
    }

    private static Users user(int id, boolean isAdmin, Users.Status status) {
        Users user = new Users();
        user.setId(id);
        user.setName("user" + id);
        user.setEmail("user" + id + "@example.com");
        user.set_admin(isAdmin);
        user.setStatus(status);
        return user;
    }
}
