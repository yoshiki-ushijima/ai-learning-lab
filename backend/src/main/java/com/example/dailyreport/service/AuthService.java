package com.example.dailyreport.service;

import com.example.dailyreport.api.ApiDtos.CurrentUserResponse;
import com.example.dailyreport.exception.ApiException;
import com.example.dailyreport.security.SessionActivityFilter;
import com.example.dailyreport.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class AuthService {

    private static final String SECURITY_CONTEXT_KEY =
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;

    private final AuthenticationManager authenticationManager;
    private final com.example.dailyreport.security.CurrentUserService currentUserService;
    private final PasswordPolicy passwordPolicy;

    public AuthService(
            AuthenticationManager authenticationManager,
            com.example.dailyreport.security.CurrentUserService currentUserService,
            PasswordPolicy passwordPolicy
    ) {
        this.authenticationManager = authenticationManager;
        this.currentUserService = currentUserService;
        this.passwordPolicy = passwordPolicy;
    }

    public CurrentUserResponse login(
            String loginId,
            String password,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        passwordPolicy.validateForLogin(password);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(loginId, password)
            );
        } catch (AuthenticationException exception) {
            throw new ApiException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED,
                    "AUTHENTICATION_FAILED",
                    "ログインIDまたはパスワードが正しくありません。"
            );
        }

        HttpSession existing = request.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        HttpSession session = request.getSession(true);
        session.setAttribute(SECURITY_CONTEXT_KEY, context);
        session.setAttribute(SessionActivityFilter.LAST_SUCCESSFUL_BUSINESS_API, Instant.now());
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);

        return toCurrentUser(currentUserService.requireCurrentUser());
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    private CurrentUserResponse toCurrentUser(com.example.dailyreport.domain.AppUser user) {
        return new CurrentUserResponse(
                user.userId(),
                user.employeeId(),
                user.employeeName(),
                user.role().name(),
                user.groupId(),
                user.groupName(),
                user.breakTypeId(),
                user.breakTypeName(),
                user.workTimeTypeId(),
                user.workTimeTypeName()
        );
    }
}
