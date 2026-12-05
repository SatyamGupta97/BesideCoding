package com.example.besideCoding.auth;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.signup.model.Users;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * The only place that knows how the signed-in user is stored in the HTTP session.
 * Controllers must take the acting user from here, never from the request body or query.
 */
public final class SessionUser {

    public static final String USER_ID = "userId";

    private SessionUser() {
    }

    public static Optional<Integer> id(HttpSession session) {
        if (session == null) {
            return Optional.empty();
        }
        Object value = session.getAttribute(USER_ID);
        return value instanceof Number number ? Optional.of(number.intValue()) : Optional.empty();
    }

    public static int requireId(HttpSession session) {
        return id(session).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first."));
    }

    /** Starts an authenticated session, rotating the session id to prevent session fixation. */
    public static void signIn(HttpServletRequest request, Users user) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(USER_ID, user.getId());
    }
}
