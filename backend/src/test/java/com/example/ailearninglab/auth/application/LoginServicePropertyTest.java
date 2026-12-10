package com.example.ailearninglab.auth.application;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.quicktheories.QuickTheory.qt;
import static org.quicktheories.generators.SourceDSL.integers;
import static org.quicktheories.generators.SourceDSL.longs;
import static org.quicktheories.generators.SourceDSL.strings;

import com.example.ailearninglab.auth.infrastructure.UserCredentialRepository;
import com.example.ailearninglab.shared.application.exception.InputValidationException;
import com.example.ailearninglab.shared.application.exception.InputValidationException.Code;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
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
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class LoginServicePropertyTest {
  private static final String VALID_LOGIN_ID = "[A-Za-z0-9._-]+";
  private static final String VALID_LOGIN_ID_ALPHABET =
      "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789._-";

  @Mock private UserCredentialRepository repository;
  @Mock private LoginSessionRegistrar registrar;
  @Mock private ApplicationEventLogger events;
  @Mock private PasswordEncoder encoder;

  private LoginService service;
  private MockHttpServletRequest request;
  private MockHttpServletResponse response;

  @BeforeEach
  void setUp() {
    when(encoder.encode(anyString())).thenReturn("dummy-hash");
    service =
        new LoginService(
            repository,
            encoder,
            registrar,
            events,
            ObservationRegistry.NOOP,
            Clock.fixed(Instant.parse("2026-11-27T00:00:00Z"), ZoneOffset.UTC));
    request = new MockHttpServletRequest();
    response = new MockHttpServletResponse();
  }

  private static String validLoginId(int length, long seed) {
    StringBuilder value = new StringBuilder(length);
    long state = seed;
    for (int index = 0; index < length; index++) {
      state = state * 6364136223846793005L + 1442695040888963407L;
      value.append(
          VALID_LOGIN_ID_ALPHABET.charAt(Math.floorMod(state, VALID_LOGIN_ID_ALPHABET.length())));
    }
    return value.toString();
  }

  @Test
  void anyValidLoginIdReachesCredentialCheckInsteadOfInputValidation() {
    when(repository.findByLoginId(anyString())).thenReturn(Optional.empty());
    when(encoder.matches(anyString(), anyString())).thenReturn(false);

    qt().withFixedSeed(20261122L)
        .withExamples(100)
        .forAll(
            integers().between(1, 80).zip(longs().all(), LoginServicePropertyTest::validLoginId))
        .check(
            loginId -> {
              try {
                service.login(loginId, "secret", request, response);
                return false;
              } catch (InvalidCredentialsException expected) {
                return true;
              } catch (InputValidationException unexpected) {
                return false;
              }
            });
  }

  @Test
  void anyLoginIdLongerThanEightyCodePointsIsRejectedForLength() {
    qt().withFixedSeed(20261122L)
        .withExamples(200)
        .forAll(strings().ascii().ofLengthBetween(81, 120))
        .check(
            loginId -> {
              try {
                service.login(loginId, "secret", request, response);
                return false;
              } catch (InputValidationException error) {
                return error.code() == Code.LOGIN_ID_TOO_LONG && "loginId".equals(error.field());
              }
            });
  }

  @Test
  void anyAsciiLoginIdWithADisallowedCharacterIsRejectedForCharacters() {
    qt().withFixedSeed(20261122L)
        .withExamples(200)
        .forAll(
            strings()
                .ascii()
                .ofLengthBetween(1, 80)
                .assuming(value -> !value.matches(VALID_LOGIN_ID)))
        .check(
            loginId -> {
              try {
                service.login(loginId, "secret", request, response);
                return false;
              } catch (InputValidationException error) {
                return error.code() == Code.LOGIN_ID_INVALID_CHARACTERS
                    && "loginId".equals(error.field());
              }
            });
  }

  @Test
  void anyPasswordLongerThanSeventyTwoCodePointsIsRejectedForLength() {
    qt().withFixedSeed(20261122L)
        .withExamples(200)
        .forAll(strings().ascii().ofLengthBetween(73, 100))
        .check(
            password -> {
              try {
                service.login("employee001", password, request, response);
                return false;
              } catch (InputValidationException error) {
                return error.code() == Code.PASSWORD_TOO_LONG && "password".equals(error.field());
              }
            });
  }
}
