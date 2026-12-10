/**
 * 概要: ログイン入力検査・資格情報照合・成功時セッション確立の契約を固定する。
 * How: 実DBを使わず、Repository・セッション登録・監査ログの呼び出しを観測する。
 */
package com.example.ailearninglab.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.ailearninglab.auth.domain.UserCredential;
import com.example.ailearninglab.auth.domain.UserRole;
import com.example.ailearninglab.auth.infrastructure.UserCredentialRepository;
import com.example.ailearninglab.shared.application.exception.InputValidationException;
import com.example.ailearninglab.shared.application.exception.InputValidationException.Code;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger.Event;
import io.micrometer.observation.ObservationRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {
  private static final Instant NOW = Instant.parse("2026-11-27T00:00:00Z");

  @Mock private UserCredentialRepository repository;
  @Mock private LoginSessionRegistrar registrar;
  @Mock private ApplicationEventLogger events;

  private PasswordEncoder encoder;
  private LoginService service;
  private MockHttpServletRequest request;
  private MockHttpServletResponse response;

  @BeforeEach
  void setUp() {
    encoder = spy(new BCryptPasswordEncoder(4));
    service =
        new LoginService(
            repository,
            encoder,
            registrar,
            events,
            ObservationRegistry.NOOP,
            Clock.fixed(NOW, ZoneOffset.UTC));
    request = new MockHttpServletRequest();
    response = new MockHttpServletResponse();
  }

  @Test
  void rejectsMissingLoginIdBeforeLookingUpUser() {
    for (String loginId : new String[] {null, ""}) {
      assertThatThrownBy(() -> service.login(loginId, "secret", request, response))
          .as(String.valueOf(loginId))
          .isInstanceOfSatisfying(
              InputValidationException.class,
              error -> {
                assertThat(error.code()).isEqualTo(Code.LOGIN_ID_REQUIRED);
                assertThat(error.field()).isEqualTo("loginId");
              });
    }

    verifyNoInteractions(repository);
    verifyNoInteractions(registrar);
  }

  @Test
  void rejectsLoginIdLongerThanEightyCodePoints() {
    assertThatThrownBy(() -> service.login("a".repeat(81), "secret", request, response))
        .isInstanceOfSatisfying(
            InputValidationException.class,
            error -> {
              assertThat(error.code()).isEqualTo(Code.LOGIN_ID_TOO_LONG);
              assertThat(error.field()).isEqualTo("loginId");
            });

    verifyNoInteractions(repository);
  }

  @Test
  void acceptsEightyLoginIdCharactersWithoutConvertingThem() {
    UserCredential credential = credential("employee001", encoder.encode("secret"));
    when(repository.findByLoginId("a".repeat(80))).thenReturn(Optional.of(credential));

    CurrentUser user = service.login("a".repeat(80), "secret", request, response);

    assertThat(user.userId()).isEqualTo("U0001");
    verify(registrar).register(eq("U0001"), eq(NOW), eq(request), eq(response));
    verify(events).success(Event.LOGIN_SUCCEEDED, "U0001");
  }

  @Test
  void returnsEveryDefinedRoleAndNameOnSuccessfulLogin() {
    String hash = encoder.encode("secret");
    when(repository.findByLoginId("employee001"))
        .thenReturn(
            Optional.of(
                new UserCredential("U0001", "employee001", hash, UserRole.EMPLOYEE, "山田 太郎")),
            Optional.of(
                new UserCredential("U0001", "employee001", hash, UserRole.MANAGER, "佐藤 花子")),
            Optional.of(
                new UserCredential("U0001", "employee001", hash, UserRole.ADMIN, "管理者 一郎")));

    for (UserRole role : UserRole.values()) {
      CurrentUser user = service.login("employee001", "secret", request, response);
      assertThat(user.userId()).isEqualTo("U0001");
      assertThat(user.userRole()).isEqualTo(role.name());
      assertThat(user.userName()).isNotBlank();
    }

    verify(registrar, times(3)).register(eq("U0001"), eq(NOW), eq(request), eq(response));
  }

  @Test
  void rejectsLoginIdWithWhitespaceOrUnsupportedCharacters() {
    for (String loginId : new String[] {" employee001 ", "user@example.com", "ｕｓｅｒ０１", "user/01"}) {
      assertThatThrownBy(() -> service.login(loginId, "secret", request, response))
          .as(loginId)
          .isInstanceOfSatisfying(
              InputValidationException.class,
              error -> {
                assertThat(error.code()).isEqualTo(Code.LOGIN_ID_INVALID_CHARACTERS);
                assertThat(error.field()).isEqualTo("loginId");
              });
    }

    verifyNoInteractions(repository);
  }

  @Test
  void rejectsMissingOrControlCharacterPassword() {
    for (String password : new String[] {null, ""}) {
      assertThatThrownBy(() -> service.login("employee001", password, request, response))
          .as(String.valueOf(password))
          .isInstanceOfSatisfying(
              InputValidationException.class,
              error -> {
                assertThat(error.code()).isEqualTo(Code.PASSWORD_REQUIRED);
                assertThat(error.field()).isEqualTo("password");
              });
    }

    assertThatThrownBy(() -> service.login("employee001", "pass\u0000word", request, response))
        .isInstanceOfSatisfying(
            InputValidationException.class,
            error -> {
              assertThat(error.code()).isEqualTo(Code.PASSWORD_INVALID_CHARACTERS);
              assertThat(error.field()).isEqualTo("password");
            });

    verifyNoInteractions(repository);
  }

  @Test
  void rejectsPasswordLongerThanSeventyTwoCodePoints() {
    assertThatThrownBy(() -> service.login("employee001", "a".repeat(73), request, response))
        .isInstanceOfSatisfying(
            InputValidationException.class,
            error -> {
              assertThat(error.code()).isEqualTo(Code.PASSWORD_TOO_LONG);
              assertThat(error.field()).isEqualTo("password");
            });

    verifyNoInteractions(repository);
  }

  @Test
  void acceptsExactlySeventyTwoAsciiPasswordCodePoints() {
    String password = "a".repeat(72);
    UserCredential credential = credential("employee001", encoder.encode(password));
    when(repository.findByLoginId("employee001")).thenReturn(Optional.of(credential));

    CurrentUser user = service.login("employee001", password, request, response);

    assertThat(user.userId()).isEqualTo("U0001");
    verify(registrar).register(eq("U0001"), eq(NOW), eq(request), eq(response));
  }

  @Test
  void rejectsEveryForbiddenControlCodePointInThePassword() {
    for (int codePoint :
        new int[] {
          0x0000, 0x0009, 0x000A, 0x000D, 0x001F, 0x007F, 0x0080, 0x009F, 0x2028, 0x2029
        }) {
      String password = "a" + new String(Character.toChars(codePoint)) + "b";
      assertThatThrownBy(() -> service.login("employee001", password, request, response))
          .as("U+%04X", codePoint)
          .isInstanceOfSatisfying(
              InputValidationException.class,
              error -> {
                assertThat(error.code()).isEqualTo(Code.PASSWORD_INVALID_CHARACTERS);
                assertThat(error.field()).isEqualTo("password");
              });
    }

    verifyNoInteractions(repository);
  }

  @Test
  void keepsSurroundingSpacesAsPartOfThePassword() {
    UserCredential credential = credential("employee001", encoder.encode(" secret "));
    when(repository.findByLoginId("employee001")).thenReturn(Optional.of(credential));

    CurrentUser user = service.login("employee001", " secret ", request, response);

    assertThat(user.userId()).isEqualTo("U0001");
    verify(registrar).register(eq("U0001"), eq(NOW), eq(request), eq(response));
  }

  @Test
  void treatsPasswordLongerThanSeventyTwoUtf8BytesAsInvalidCredentialsWithoutUsingStoredHash() {
    UserCredential credential = credential("employee001", encoder.encode("secret"));
    when(repository.findByLoginId("employee001")).thenReturn(Optional.of(credential));

    assertThatThrownBy(() -> service.login("employee001", "あ".repeat(25), request, response))
        .isInstanceOf(InvalidCredentialsException.class);

    verify(encoder, never()).matches(anyString(), eq(credential.passwordHash()));
    verify(registrar, never()).register(any(), any(), any(), any());
    verify(events).rejected(Event.LOGIN_REJECTED, "INVALID_CREDENTIALS");
  }

  @Test
  void unknownUserAndWrongPasswordShareTheSameRejection() {
    when(repository.findByLoginId("unknownuser01")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.login("unknownuser01", "secret", request, response))
        .isInstanceOf(InvalidCredentialsException.class);

    UserCredential credential = credential("employee001", encoder.encode("secret"));
    when(repository.findByLoginId("employee001")).thenReturn(Optional.of(credential));
    assertThatThrownBy(() -> service.login("employee001", "wrong", request, response))
        .isInstanceOf(InvalidCredentialsException.class);

    verify(events, org.mockito.Mockito.times(2))
        .rejected(Event.LOGIN_REJECTED, "INVALID_CREDENTIALS");
    verify(registrar, never()).register(any(), any(), any(), any());
  }

  @Test
  void databaseInconsistencyIsNotConvertedToInvalidCredentials() {
    when(repository.findByLoginId("employee001"))
        .thenThrow(new IncorrectResultSizeDataAccessException(1, 2));

    assertThatThrownBy(() -> service.login("employee001", "secret", request, response))
        .isInstanceOf(IncorrectResultSizeDataAccessException.class);

    verify(events, never()).rejected(any(), anyString());
  }

  private static UserCredential credential(String loginId, String hash) {
    return new UserCredential("U0001", loginId, hash, UserRole.EMPLOYEE, "山田 太郎");
  }
}
