package com.example.dailyreport.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

public class SessionActivityFilter extends OncePerRequestFilter {

    public static final String LAST_SUCCESSFUL_BUSINESS_API =
            SessionActivityFilter.class.getName() + ".LAST_SUCCESSFUL_BUSINESS_API";

    private final Duration idleTimeout;

    public SessionActivityFilter(Duration idleTimeout) {
        this.idleTimeout = idleTimeout;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!request.getRequestURI().startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserPrincipal)) {
            filterChain.doFilter(request, response);
            return;
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            SecurityContextHolder.clearContext();
            SecurityJsonResponse.unauthenticated(response);
            return;
        }
        Instant lastSuccessful = attributeAsInstant(
                session.getAttribute(LAST_SUCCESSFUL_BUSINESS_API)
        );
        if (lastSuccessful == null) {
            lastSuccessful = Instant.now();
            session.setAttribute(LAST_SUCCESSFUL_BUSINESS_API, lastSuccessful);
        }
        if (lastSuccessful.plus(idleTimeout).isBefore(Instant.now())) {
            session.invalidate();
            SecurityContextHolder.clearContext();
            SecurityJsonResponse.sessionExpired(response);
            return;
        }

        filterChain.doFilter(request, response);
        if (isBusinessApi(request)
                && response.getStatus() >= 200
                && response.getStatus() < 300) {
            HttpSession activeSession = request.getSession(false);
            if (activeSession != null
                    && SecurityContextHolder.getContext().getAuthentication() instanceof Authentication
                    && SecurityContextHolder.getContext().getAuthentication()
                    .getPrincipal() instanceof UserPrincipal) {
                activeSession.setAttribute(LAST_SUCCESSFUL_BUSINESS_API, Instant.now());
            }
        }
    }

    private boolean isBusinessApi(HttpServletRequest request) {
        return request.getRequestURI().equals("/api/master-data")
                || request.getRequestURI().equals("/api/reports")
                || request.getRequestURI().startsWith("/api/reports/");
    }

    private Instant attributeAsInstant(Object value) {
        return value instanceof Instant instant ? instant : null;
    }
}
