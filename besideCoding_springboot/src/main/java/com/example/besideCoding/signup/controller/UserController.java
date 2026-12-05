package com.example.besideCoding.signup.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.auth.SessionUser;
import com.example.besideCoding.signup.dto.AdminUserDTO;
import com.example.besideCoding.signup.dto.EditProfileRequestDTO;
import com.example.besideCoding.signup.dto.SignupRequestDTO;
import com.example.besideCoding.signup.model.Users;
import com.example.besideCoding.signup.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api")
@Slf4j
public class UserController {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final UserService userService;
    private final RestClient restClient;
    private final String googleClientId;

    public UserController(UserService userService, RestClient restClient,
                          @Value("${google.client.id:}") String googleClientId) {
        this.userService = userService;
        this.restClient = restClient;
        this.googleClientId = googleClientId;
    }

    @PostMapping("/signup")
    public ResponseEntity<Map<String, Object>> signup(@RequestBody SignupRequestDTO request, HttpServletRequest http) {
        Users savedUser = userService.createUser(request);
        SessionUser.signIn(http, savedUser);
        return ResponseEntity.ok(loginResponse("Signup successful", savedUser));
    }

    @PostMapping("/signin")
    public ResponseEntity<Map<String, Object>> signin(@RequestBody Map<String, String> request, HttpServletRequest http) {
        // "identifier" is a username or e-mail; "email" is still accepted from older clients.
        String identifier = request.get("identifier") != null ? request.get("identifier") : request.get("email");
        Optional<Users> user = userService.signIn(identifier, request.get("password"));
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Invalid credentials"));
        }
        if (user.get().getStatus() == Users.Status.banned) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "This account has been suspended."));
        }
        SessionUser.signIn(http, user.get());
        return ResponseEntity.ok(loginResponse("Login successful", user.get()));
    }

    /**
     * Google sign-in with an OAuth access token. The token is checked with Google first: it must
     * have been issued to this app's client id and carry a verified e-mail address. Without that
     * check a token issued to any other app could be replayed here to log in as its owner.
     */
    @PostMapping("/auth/google")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> googleSignIn(@RequestBody Map<String, String> payload, HttpServletRequest http) {
        String accessToken = payload.get("access_token");
        if (accessToken == null || accessToken.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Google access token is missing."));
        }
        if (googleClientId == null || googleClientId.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "Google sign-in is not configured on this server."));
        }

        try {
            Map<String, Object> tokenInfo = restClient.get()
                    .uri("https://oauth2.googleapis.com/tokeninfo?access_token={token}", accessToken)
                    .retrieve()
                    .body(Map.class);

            if (tokenInfo == null
                    || !(googleClientId.equals(tokenInfo.get("aud")) || googleClientId.equals(tokenInfo.get("azp")))) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Google token was not issued for this site."));
            }
            if (!"true".equals(String.valueOf(tokenInfo.get("email_verified")))) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Your Google e-mail address is not verified."));
            }

            Map<String, Object> userInfo = restClient.get()
                    .uri("https://www.googleapis.com/oauth2/v3/userinfo")
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(Map.class);

            String email = (String) tokenInfo.get("email");
            String name = userInfo == null ? null : (String) userInfo.get("name");
            String picture = userInfo == null ? null : (String) userInfo.get("picture");

            Users user = userService.findOrCreateGoogleUser(email, name, picture, (String) tokenInfo.get("sub"));
            if (user.getStatus() == Users.Status.banned) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "This account has been suspended."));
            }
            SessionUser.signIn(http, user);
            return ResponseEntity.ok(loginResponse("Google Sign-In successful", user));
        } catch (Exception e) {
            log.warn("Google sign-in failed", e);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Google sign-in failed."));
        }
    }

    @GetMapping("/session-user")
    public ResponseEntity<Map<String, Object>> getSessionUser(HttpSession session) {
        Optional<Users> user = SessionUser.id(session).flatMap(userService::findById);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Map<String, Object> body = new HashMap<>();
        body.put("userId", user.get().getId());
        body.put("name", user.get().getName());
        body.put("is_admin", user.get().is_admin());
        return ResponseEntity.ok(body);
    }

    @PostMapping("/profile/edit")
    public ResponseEntity<String> updateProfileMultipart(
            @RequestParam("data") String data,
            @RequestParam(value = "image", required = false) MultipartFile imageFile,
            HttpSession session) {

        int userId = SessionUser.requireId(session);
        try {
            EditProfileRequestDTO dto = MAPPER.readValue(data, EditProfileRequestDTO.class);
            userService.updateProfile(userId, dto);

            if (imageFile != null && !imageFile.isEmpty()) {
                userService.updateProfilePicture(userId, userService.uploadImageToCloudinary(imageFile));
            }
            return ResponseEntity.ok("Profile updated successfully");
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getReason());
        } catch (Exception e) {
            log.warn("Profile update failed for user {}", userId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to update profile.");
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest http) {
        HttpSession session = http.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok("Logged out");
    }

    // ---- Admin (path is restricted to ROLE_ADMIN in SecurityConfig) ----

    @GetMapping("/admin/users")
    public List<AdminUserDTO> getAllUsers() {
        return userService.getAllUsers().stream().map(AdminUserDTO::from).toList();
    }

    @PutMapping("/admin/users/{id}/status")
    public AdminUserDTO setUserStatus(@PathVariable int id, @RequestBody Map<String, String> body, HttpSession session) {
        Users.Status status;
        try {
            status = Users.Status.valueOf(String.valueOf(body.get("status")));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be active, inactive or banned.");
        }
        if (id == SessionUser.requireId(session) && status == Users.Status.banned) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot ban your own account.");
        }
        return AdminUserDTO.from(userService.setStatus(id, status));
    }

    private static Map<String, Object> loginResponse(String message, Users user) {
        Map<String, Object> response = new HashMap<>();
        response.put("message", message);
        response.put("userId", user.getId());
        response.put("is_admin", user.is_admin());
        return response;
    }
}
