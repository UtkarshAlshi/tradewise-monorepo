package com.tradewise.notificationservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.Principal;

/**
 * The API gateway validates the JWT (header or {@code ?token=} for SockJS) and forwards the
 * user's email in {@code X-User-Email}. Exposing it as the request principal lets Spring bind
 * each STOMP session to that user, which {@code convertAndSendToUser} relies on.
 * WebSocket requests without an authenticated user are rejected.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UserPrincipalFilter extends OncePerRequestFilter {

    public static final String USER_HEADER = "X-User-Email";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/ws");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String email = request.getHeader(USER_HEADER);
        if (email == null || email.isBlank()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Authentication required");
            return;
        }
        Principal principal = () -> email;
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public Principal getUserPrincipal() {
                return principal;
            }
        }, response);
    }
}
