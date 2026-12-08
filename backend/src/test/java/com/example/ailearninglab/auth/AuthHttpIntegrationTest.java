/**
 * 概要: 実サーブレットコンテナと実PostgreSQLの間で認証APIの境界を確認する。
 * What: 未認証401、ログイン成功、/me、ログイン前CSRFの失効、CSRF再取得、ログアウト204、ログアウト後401をHTTPで検証する。
 */
package com.example.ailearninglab.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@EnabledIfSystemProperty(named = "run.db.tests", matches = "true")
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:postgresql://127.0.0.1:1/disabled}",
      "spring.datasource.username=${SPRING_DATASOURCE_USERNAME:disabled}",
      "spring.datasource.password=${SPRING_DATASOURCE_PASSWORD:}"
    })
class AuthHttpIntegrationTest {
  private static final String USER_ID = "IT0001";
  private static final String LOGIN_ID = "integration001";
  private static final String PASSWORD = "integration-secret";

  @LocalServerPort int port;

  @Autowired JdbcTemplate jdbc;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired ObjectMapper objectMapper;

  private CookieManager cookies;
  private HttpClient client;

  @BeforeEach
  void setUp() {
    jdbc.update("DELETE FROM users WHERE user_id = ?", USER_ID);
    jdbc.update(
        "INSERT INTO users (user_id, employee_id, login_id, password_hash, user_name, user_role)"
            + " VALUES (?, ?, ?, ?, ?, ?)",
        USER_ID,
        "ITE0001",
        LOGIN_ID,
        passwordEncoder.encode(PASSWORD),
        "統合 試験",
        "EMPLOYEE");
    cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    client =
        HttpClient.newBuilder()
            .cookieHandler(cookies)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM users WHERE user_id = ?", USER_ID);
    client.close();
  }

  @Test
  void loginMeCsrfAndLogoutCrossRealHttpBoundary() throws Exception {
    assertThat(get("/api/auth/me").statusCode()).isEqualTo(401);

    HttpResponse<String> csrfBeforeLogin = get("/api/auth/csrf");
    assertThat(csrfBeforeLogin.statusCode()).isEqualTo(200);
    String staleToken = objectMapper.readTree(csrfBeforeLogin.body()).get("token").asString();

    HttpResponse<String> login =
        post(
            "/api/auth/login",
            "{\"loginId\":\"" + LOGIN_ID + "\",\"password\":\"" + PASSWORD + "\"}",
            null);
    assertThat(login.statusCode()).isEqualTo(200);
    JsonNode loginBody = objectMapper.readTree(login.body());
    assertThat(loginBody.get("userId").asString()).isEqualTo(USER_ID);
    assertThat(loginBody.get("userRole").asString()).isEqualTo("EMPLOYEE");
    assertThat(loginBody.get("userName").asString()).isEqualTo("統合 試験");
    assertThat(hasCookie("ALSESSION")).isTrue();

    HttpResponse<String> me = get("/api/auth/me");
    assertThat(me.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(me.body()).get("userId").asString()).isEqualTo(USER_ID);

    assertThat(post("/api/auth/logout", "", staleToken).statusCode()).isEqualTo(403);

    HttpResponse<String> csrf = get("/api/auth/csrf");
    assertThat(csrf.statusCode()).isEqualTo(200);
    String token = objectMapper.readTree(csrf.body()).get("token").asString();
    assertThat(token).isNotBlank().isNotEqualTo(staleToken);

    assertThat(post("/api/auth/logout", "", token).statusCode()).isEqualTo(204);
    assertThat(get("/api/auth/me").statusCode()).isEqualTo(401);
  }

  @Test
  void loginValidationUsesFieldCodeWithoutCreatingAuthenticatedSession() throws Exception {
    HttpResponse<String> response =
        post("/api/auth/login", "{\"loginId\":null,\"password\":\"secret\"}", null);

    assertThat(response.statusCode()).isEqualTo(400);
    JsonNode body = objectMapper.readTree(response.body());
    assertThat(body.get("code").asString()).isEqualTo("LOGIN_ID_REQUIRED");
    assertThat(body.get("field").asString()).isEqualTo("loginId");
    assertThat(get("/api/auth/me").statusCode()).isEqualTo(401);
  }

  private HttpResponse<String> get(String path) throws Exception {
    return client.send(
        HttpRequest.newBuilder(uri(path)).GET().build(),
        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private HttpResponse<String> post(String path, String json, String csrfToken) throws Exception {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
    if (csrfToken != null) builder.header("X-XSRF-TOKEN", csrfToken);
    return client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private URI uri(String path) {
    return URI.create("http://127.0.0.1:" + port + path);
  }

  private boolean hasCookie(String name) {
    return cookies.getCookieStore().getCookies().stream()
        .map(HttpCookie::getName)
        .anyMatch(name::equals);
  }
}
