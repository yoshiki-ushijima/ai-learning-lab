package jp.co.ai.learning.lab.backend.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import jp.co.ai.learning.lab.backend.error.ApiFieldError;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import jp.co.ai.learning.lab.backend.web.dto.auth.AuthUserResponse;
import jp.co.ai.learning.lab.backend.web.dto.auth.CsrfResponse;
import jp.co.ai.learning.lab.backend.web.dto.auth.LoginRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private static final Pattern LOGIN_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._-]+$");
  private static final Pattern FORBIDDEN_PASSWORD_CHARS =
      Pattern.compile("[\\u0000-\\u001F\\u007F-\\u009F\\u2028\\u2029]");

  private final AuthenticationManager authenticationManager;
  private final UserRepository userRepository;

  public AuthController(AuthenticationManager authenticationManager, UserRepository userRepository) {
    this.authenticationManager = authenticationManager;
    this.userRepository = userRepository;
  }

  @GetMapping("/csrf")
  public CsrfResponse csrf(CsrfToken csrfToken) {
    return new CsrfResponse(csrfToken.getToken(), csrfToken.getHeaderName(), csrfToken.getParameterName());
  }

  @PostMapping("/login")
  public AuthUserResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
    validateLoginInput(request);
    try {
      Authentication authentication = authenticationManager.authenticate(
          new UsernamePasswordAuthenticationToken(request.loginId(), request.password()));
      SecurityContextHolder.getContext().setAuthentication(authentication);
      HttpSession session = httpRequest.getSession(true);
      httpRequest.changeSessionId();
      session = httpRequest.getSession(false);
      session.setAttribute("SPRING_SECURITY_CONTEXT", SecurityContextHolder.getContext());
      session.setAttribute("LAST_SUCCESSFUL_BUSINESS_ACCESS", java.time.Instant.now());
      AppPrincipal principal = (AppPrincipal) authentication.getPrincipal();
      return authUserResponse(principal);
    } catch (BadCredentialsException ex) {
      throw new ApiValidationException(
          "Authentication failed",
          List.of(new ApiFieldError("loginId", "loginId or password is invalid")));
    }
  }

  @GetMapping("/me")
  public AuthUserResponse me(Authentication authentication) {
    AppPrincipal principal = (AppPrincipal) authentication.getPrincipal();
    return authUserResponse(principal);
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }

  private void validateLoginInput(LoginRequest request) {
    List<ApiFieldError> errors = new java.util.ArrayList<>();
    if (!LOGIN_ID_PATTERN.matcher(request.loginId()).matches()) {
      errors.add(new ApiFieldError("loginId", "loginId contains invalid characters"));
    }
    if (FORBIDDEN_PASSWORD_CHARS.matcher(request.password()).find()) {
      errors.add(new ApiFieldError("password", "password contains forbidden control characters"));
    }
    if (request.password().codePointCount(0, request.password().length()) > 72) {
      errors.add(new ApiFieldError("password", "password must be 72 Unicode characters or less"));
    }
    if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
      errors.add(new ApiFieldError("password", "password must be 72 UTF-8 bytes or less"));
    }
    if (!errors.isEmpty()) {
      throw new ApiValidationException("Request validation failed", errors);
    }
  }

  private AuthUserResponse authUserResponse(AppPrincipal principal) {
    var user = userRepository.findById(principal.userId())
        .orElseThrow(() -> new IllegalStateException("Authenticated user does not exist"));
    return new AuthUserResponse(
        user.getUserId(),
        user.getEmployeeId(),
        user.getLoginId(),
        user.getUserName(),
        user.getUserRole(),
        user.getGroupId(),
        user.getGroupName(),
        user.getBreakTypeId(),
        user.getBreakTypeName(),
        user.getWorkTimeTypeId(),
        user.getWorkTimeTypeName());
  }
}
