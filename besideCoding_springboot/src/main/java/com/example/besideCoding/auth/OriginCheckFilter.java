package com.example.besideCoding.auth;

import java.io.IOException;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * CSRF defence for a cookie-session API that has to use {@code SameSite=None}.
 *
 * <p>Browsers always attach an {@code Origin} header to cross-site state-changing requests, so a
 * write that carries a foreign origin is rejected before it reaches a controller.
 */
public class OriginCheckFilter extends OncePerRequestFilter {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final Set<String> allowedOrigins;

    public OriginCheckFilter(Set<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String origin = request.getHeader("Origin");
        if (!SAFE_METHODS.contains(request.getMethod()) && origin != null && !allowedOrigins.contains(origin)) {
            response.sendError(HttpStatus.FORBIDDEN.value(), "Origin not allowed");
            return;
        }
        chain.doFilter(request, response);
    }
}
