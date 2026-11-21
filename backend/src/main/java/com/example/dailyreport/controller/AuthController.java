package com.example.dailyreport.controller;

import com.example.dailyreport.api.ApiDtos.CsrfResponse;
import com.example.dailyreport.api.ApiDtos.CurrentUserResponse;
import com.example.dailyreport.api.ApiDtos.LoginRequest;
import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.security.CurrentUserService;
import com.example.dailyreport.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUserService currentUserService;

    public AuthController(AuthService authService, CurrentUserService currentUserService) {
        this.authService = authService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/login")
    public CurrentUserResponse login(
            @Valid @RequestBody LoginRequest requestBody,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        return authService.login(
                requestBody.loginId(),
                requestBody.password(),
                request,
                response
        );
    }

    @GetMapping("/csrf")
    public CsrfResponse getCsrf(CsrfToken token) {
        return toCsrfResponse(token);
    }

    @PostMapping("/csrf")
    public CsrfResponse postCsrf(CsrfToken token) {
        return toCsrfResponse(token);
    }

    @GetMapping("/me")
    public CurrentUserResponse me() {
        return toCurrentUser(currentUserService.requireCurrentUser());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }

    private CsrfResponse toCsrfResponse(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName(), token.getParameterName());
    }

    private CurrentUserResponse toCurrentUser(AppUser user) {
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
