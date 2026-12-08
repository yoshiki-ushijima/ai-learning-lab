/** 概要: SecurityFilterChainによる未認証401・CSRF403・/me・/csrf・/logoutの境界を固定する。How: WebMvcスライスに実SecurityFilterChainを組み込み、セッションを直接構築する。 */
package com.example.ailearninglab.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.ailearninglab.auth.application.AuthenticatedSession;
import com.example.ailearninglab.auth.application.CurrentUser;
import com.example.ailearninglab.auth.application.CurrentUserProvider;
import com.example.ailearninglab.auth.application.LoginService;
import com.example.ailearninglab.auth.infrastructure.AuthSecurityConfig;
import com.example.ailearninglab.auth.infrastructure.SessionCsrfTokenRepository;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {LoginController.class, AuthController.class})
@AutoConfigureMockMvc
@Import({
  AuthSecurityConfig.class,
  LoginExceptionHandler.class,
  ApplicationEventLogger.class,
  com.example.ailearninglab.auth.application.SessionActivityPolicy.class
})
class AuthSecurityTest {
  @Autowired private MockMvc mockMvc;
  @MockitoBean private LoginService loginService;
  @MockitoBean private CurrentUserProvider currentUserProvider;

  @Test
  void unauthenticatedApiReturnsTheCommon401() throws Exception {
    mockMvc
        .perform(get("/api/auth/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        .andExpect(jsonPath("$.message").value("ログインしてください。"));
  }

  @Test
  void loginIsAllowedWithoutCsrfOrSessionAndUsesTheSuccessContract() throws Exception {
    when(loginService.login(any(), any(), any(), any()))
        .thenReturn(new CurrentUser("U0001", "EMPLOYEE", "山田 太郎"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"employee001\",\"password\":\"secret\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userId").value("U0001"));
  }

  @Test
  void csrfEndpointReturnsTheSessionTokenAndANonHttpOnlyCookie() throws Exception {
    mockMvc
        .perform(get("/api/auth/csrf"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(cookie().exists(SessionCsrfTokenRepository.COOKIE_NAME))
        .andExpect(cookie().httpOnly(SessionCsrfTokenRepository.COOKIE_NAME, false));
  }

  @Test
  void authenticatedMeReturnsTheLatestUser() throws Exception {
    when(currentUserProvider.currentUser("U0001"))
        .thenReturn(new CurrentUser("U0001", "MANAGER", "佐藤 花子"));
    MockHttpSession session = authenticatedSession("U0001", Instant.now());

    mockMvc
        .perform(get("/api/auth/me").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userId").value("U0001"))
        .andExpect(jsonPath("$.userRole").value("MANAGER"))
        .andExpect(jsonPath("$.userName").value("佐藤 花子"));
  }

  @Test
  void deletedUserReturnsUnauthenticatedAndInvalidatesTheSession() throws Exception {
    when(currentUserProvider.currentUser("U0001"))
        .thenThrow(new AuthenticationCredentialsNotFoundException("USER_NOT_FOUND"));
    MockHttpSession session = authenticatedSession("U0001", Instant.now());

    mockMvc
        .perform(get("/api/auth/me").session(session))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void expiredSessionReturnsSessionExpiredBeforeTheController() throws Exception {
    when(currentUserProvider.currentUser(any()))
        .thenReturn(new CurrentUser("U0001", "EMPLOYEE", "山田 太郎"));
    MockHttpSession session = authenticatedSession("U0001", Instant.now().minusSeconds(30 * 60));

    mockMvc
        .perform(get("/api/auth/me").session(session))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("SESSION_EXPIRED"));
  }

  @Test
  void logoutRequiresCsrfAndReturns204WhenTheTokenMatches() throws Exception {
    MockHttpSession session = authenticatedSession("U0001", Instant.now());
    session.setAttribute(SessionCsrfTokenRepository.SESSION_ATTRIBUTE, "csrf-value");

    mockMvc
        .perform(
            post("/api/auth/logout")
                .session(session)
                .header(SessionCsrfTokenRepository.HEADER_NAME, "csrf-value"))
        .andExpect(status().isNoContent())
        .andExpect(cookie().maxAge(SessionCsrfTokenRepository.COOKIE_NAME, 0));
  }

  @Test
  void logoutWithoutCsrfIsForbidden() throws Exception {
    MockHttpSession session = authenticatedSession("U0001", Instant.now());

    mockMvc
        .perform(post("/api/auth/logout").session(session))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  private static MockHttpSession authenticatedSession(String userId, Instant lastAccess) {
    MockHttpSession session = new MockHttpSession();
    var authentication = UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of());
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    session.setAttribute(
        AuthenticatedSession.SESSION_ATTRIBUTE,
        new AuthenticatedSession(userId, lastAccess, lastAccess));
    return session;
  }
}
