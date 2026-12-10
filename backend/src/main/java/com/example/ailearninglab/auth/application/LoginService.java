/** 概要: ログイン入力検査・資格情報照合・成功時セッション確立を一箇所で行う。How: 固定順の検証、BCrypt照合、利用者不在時のダミー照合を同じ処理にまとめる。 */
package com.example.ailearninglab.auth.application;

import com.example.ailearninglab.auth.domain.UserCredential;
import com.example.ailearninglab.auth.infrastructure.UserCredentialRepository;
import com.example.ailearninglab.shared.application.exception.InputValidationException;
import com.example.ailearninglab.shared.application.exception.InputValidationException.Code;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger.Event;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class LoginService {
  private static final int LOGIN_ID_MAX = 80;
  private static final int PASSWORD_MAX = 72;
  private static final int PASSWORD_MAX_BYTES = 72;
  private static final String LOGIN_ID_PATTERN = "[A-Za-z0-9._-]+";

  private final UserCredentialRepository repository;
  private final PasswordEncoder passwordEncoder;
  private final LoginSessionRegistrar sessionRegistrar;
  private final ApplicationEventLogger events;
  private final ObservationRegistry observations;
  private final Clock clock;
  private final String dummyPasswordHash;

  public LoginService(
      UserCredentialRepository repository,
      PasswordEncoder passwordEncoder,
      LoginSessionRegistrar sessionRegistrar,
      ApplicationEventLogger events,
      ObservationRegistry observations,
      Clock clock) {
    this.repository = repository;
    this.passwordEncoder = passwordEncoder;
    this.sessionRegistrar = sessionRegistrar;
    this.events = events;
    this.observations = observations;
    this.clock = clock;
    this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
  }

  /** 概要: ログインを検証・照合し、成功時だけセッションを確立する。How: loginId→passwordの順に検査し、0件でもダミー照合して同じ401へ揃える。 */
  public CurrentUser login(
      String loginId, String password, HttpServletRequest request, HttpServletResponse response) {
    return Observation.createNotStarted("auth.login", observations)
        .observe(() -> authenticate(loginId, password, request, response));
  }

  private CurrentUser authenticate(
      String loginId, String password, HttpServletRequest request, HttpServletResponse response) {
    validate(loginId, password);
    Optional<UserCredential> found = repository.findByLoginId(loginId);
    if (found.isEmpty()) {
      matches(password, dummyPasswordHash);
      reject();
    }

    UserCredential credential = found.orElseThrow();
    if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
      matches(password, dummyPasswordHash);
      reject();
    }
    if (!matches(password, credential.passwordHash())) reject();

    Instant now = clock.instant();
    sessionRegistrar.register(credential.userId(), now, request, response);
    events.success(Event.LOGIN_SUCCEEDED, credential.userId());
    return new CurrentUser(
        credential.userId(), credential.userRole().name(), credential.userName());
  }

  private void validate(String loginId, String password) {
    validateLoginId(loginId);
    validatePassword(password);
  }

  private void validateLoginId(String loginId) {
    if (loginId == null || loginId.isEmpty()) {
      throw new InputValidationException(Code.LOGIN_ID_REQUIRED, "loginId");
    }
    if (loginId.codePointCount(0, loginId.length()) > LOGIN_ID_MAX) {
      throw new InputValidationException(Code.LOGIN_ID_TOO_LONG, "loginId");
    }
    if (!loginId.matches(LOGIN_ID_PATTERN)) {
      throw new InputValidationException(Code.LOGIN_ID_INVALID_CHARACTERS, "loginId");
    }
  }

  private void validatePassword(String password) {
    if (password == null || password.isEmpty()) {
      throw new InputValidationException(Code.PASSWORD_REQUIRED, "password");
    }
    if (password.codePointCount(0, password.length()) > PASSWORD_MAX) {
      throw new InputValidationException(Code.PASSWORD_TOO_LONG, "password");
    }
    if (password.codePoints().anyMatch(LoginService::isForbiddenPasswordCharacter)) {
      throw new InputValidationException(Code.PASSWORD_INVALID_CHARACTERS, "password");
    }
  }

  private static boolean isForbiddenPasswordCharacter(int codePoint) {
    return (codePoint >= 0x0000 && codePoint <= 0x001F)
        || (codePoint >= 0x007F && codePoint <= 0x009F)
        || codePoint == 0x2028
        || codePoint == 0x2029;
  }

  private boolean matches(String rawPassword, String passwordHash) {
    return Observation.createNotStarted("auth.password.match", observations)
        .observe(() -> passwordEncoder.matches(rawPassword, passwordHash));
  }

  private void reject() {
    events.rejected(Event.LOGIN_REJECTED, "INVALID_CREDENTIALS");
    throw new InvalidCredentialsException();
  }
}
