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
/** 認証関連のAPIを提供します。 */
public class AuthController {

  private static final Pattern LOGIN_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._-]+$");
  private static final Pattern FORBIDDEN_PASSWORD_CHARS =
      Pattern.compile("[\\u0000-\\u001F\\u007F-\\u009F\\u2028\\u2029]");

  private final AuthenticationManager authenticationManager;
  private final UserRepository userRepository;

  /** AuthControllerを初期化します。 */
  public AuthController(AuthenticationManager authenticationManager, UserRepository userRepository) {
    this.authenticationManager = authenticationManager;
    this.userRepository = userRepository;
  }

  @GetMapping("/csrf")
  /** CSRFトークンを返します。 */
  public CsrfResponse csrf(CsrfToken csrfToken) {
    return new CsrfResponse(csrfToken.getToken(), csrfToken.getHeaderName(), csrfToken.getParameterName());
  }

  @PostMapping("/login")
  /** 認証を行い利用者セッションを開始します。 */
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
          "認証に失敗しました",
          List.of(new ApiFieldError("loginId", "ログインIDまたはパスワードが正しくありません")));
    }
  }

  @GetMapping("/me")
  /** 現在認証中の利用者情報を返します。 */
  public AuthUserResponse me(Authentication authentication) {
    AppPrincipal principal = (AppPrincipal) authentication.getPrincipal();
    return authUserResponse(principal);
  }

  @PostMapping("/logout")
  /** 認証セッションを終了します。 */
  public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }

  /** ログイン入力の形式と長さを検証します。 */
  private void validateLoginInput(LoginRequest request) {
    List<ApiFieldError> errors = new java.util.ArrayList<>();
    if (!LOGIN_ID_PATTERN.matcher(request.loginId()).matches()) {
      errors.add(new ApiFieldError("loginId", "ログインIDに使用できない文字が含まれています"));
    }
    if (FORBIDDEN_PASSWORD_CHARS.matcher(request.password()).find()) {
      errors.add(new ApiFieldError("password", "パスワードに使用できない制御文字が含まれています"));
    }
    if (request.password().codePointCount(0, request.password().length()) > 72) {
      errors.add(new ApiFieldError("password", "パスワードは72文字以内にしてください"));
    }
    if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
      errors.add(new ApiFieldError("password", "パスワードはUTF-8で72バイト以内にしてください"));
    }
    if (!errors.isEmpty()) {
      throw new ApiValidationException("入力内容に誤りがあります", errors);
    }
  }

  /** 認証主体からAPIレスポンスを生成します。 */
  private AuthUserResponse authUserResponse(AppPrincipal principal) {
    var user = userRepository.findById(principal.userId())
        .orElseThrow(() -> new IllegalStateException("認証済み利用者が存在しません"));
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
