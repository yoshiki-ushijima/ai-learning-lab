/** 概要: 保護APIの30分期限判定と成功業務APIだけの延長を固定する。How: MockFilterChainで前後処理を観測し、認証APIが延長しないことを検証する。 */
package com.example.ailearninglab.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearninglab.auth.application.AuthenticatedSession;
import com.example.ailearninglab.auth.application.SessionActivityPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import tools.jackson.databind.json.JsonMapper;

class SessionExpiryFilterTest {
  private static final Instant NOW = Instant.parse("2026-11-27T00:30:00Z");

  private SessionCsrfTokenRepository csrf;
  private SessionExpiryFilter filter;
  private MockHttpServletRequest request;
  private MockHttpServletResponse response;
  private MockFilterChain chain;

  @BeforeEach
  void setUp() {
    csrf = new SessionCsrfTokenRepository(false);
    filter =
        new SessionExpiryFilter(
            new SessionActivityPolicy(),
            Clock.fixed(NOW, ZoneOffset.UTC),
            JsonMapper.builder().build(),
            csrf);
    request = new MockHttpServletRequest("GET", "/api/reports");
    response = new MockHttpServletResponse();
    chain = new MockFilterChain();
    SecurityContextHolder.clearContext();
  }

  @Test
  void rejectsARequestAtExactlyThirtyMinutesWithSessionExpired() throws Exception {
    authenticate(request, NOW.minusSeconds(30 * 60));

    filter.doFilter(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("SESSION_EXPIRED");
    assertThat(response.getContentAsString()).doesNotContain("U0001");
    assertThat(request.getSession(false)).isNull();
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(chain.getRequest()).isNull();
  }

  @Test
  void appliesTheExpiryToApiPathsUnderAContextPath() throws Exception {
    MockHttpServletRequest contextual = new MockHttpServletRequest("GET", "/app/api/reports");
    contextual.setContextPath("/app");
    authenticate(contextual, NOW.minusSeconds(30 * 60));

    filter.doFilter(contextual, response, chain);

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("SESSION_EXPIRED");
    assertThat(chain.getRequest()).isNull();
  }

  @Test
  void allowsARequestOneMillisecondBeforeTheBoundary() throws Exception {
    authenticate(request, NOW.minusSeconds(30 * 60).plusMillis(1));

    filter.doFilter(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(chain.getRequest()).isSameAs(request);
  }

  @Test
  void successfulBusinessApiUpdatesLastBusinessAccessAt() throws Exception {
    MockHttpServletRequest authenticated = request;
    authenticate(authenticated, NOW.minusSeconds(29 * 60));

    filter.doFilter(authenticated, response, chain);

    AuthenticatedSession updated =
        (AuthenticatedSession)
            authenticated.getSession(false).getAttribute(AuthenticatedSession.SESSION_ATTRIBUTE);
    assertThat(updated.lastBusinessAccessAt()).isEqualTo(NOW);
    assertThat(updated.authenticatedAt()).isEqualTo(NOW.minusSeconds(29 * 60));
  }

  @Test
  void authenticationApiDoesNotExtendTheSession() throws Exception {
    MockHttpServletRequest me = new MockHttpServletRequest("GET", "/api/auth/me");
    authenticate(me, NOW.minusSeconds(29 * 60));

    filter.doFilter(me, response, chain);

    AuthenticatedSession unchanged =
        (AuthenticatedSession)
            me.getSession(false).getAttribute(AuthenticatedSession.SESSION_ATTRIBUTE);
    assertThat(unchanged.lastBusinessAccessAt()).isEqualTo(NOW.minusSeconds(29 * 60));
  }

  @Test
  void loginAndCsrfAreNotSubjectToExpiry() throws Exception {
    for (String path : new String[] {"/api/auth/login", "/api/auth/csrf"}) {
      MockHttpServletRequest publicRequest = new MockHttpServletRequest("POST", path);
      MockHttpServletResponse publicResponse = new MockHttpServletResponse();
      MockFilterChain publicChain = new MockFilterChain();
      filter.doFilter(publicRequest, publicResponse, publicChain);
      assertThat(publicResponse.getStatus()).isEqualTo(200);
      assertThat(publicChain.getRequest()).isSameAs(publicRequest);
    }
  }

  private static void authenticate(MockHttpServletRequest request, Instant lastAccess) {
    var session = request.getSession(true);
    var auth =
        UsernamePasswordAuthenticationToken.authenticated("U0001", null, java.util.List.of());
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(auth);
    SecurityContextHolder.setContext(context);
    session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    session.setAttribute(
        AuthenticatedSession.SESSION_ATTRIBUTE,
        new AuthenticatedSession("U0001", lastAccess, lastAccess));
  }
}
