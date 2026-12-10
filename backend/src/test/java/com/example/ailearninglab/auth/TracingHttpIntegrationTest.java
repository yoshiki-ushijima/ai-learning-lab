/**
 * 概要: 実HTTP境界でW3C traceparentがサーバーのトレースへ引き継がれることを確認する。
 * What: 受信したtrace-idがレスポンスのX-Trace-IDと一致し、サンプリング有効時に計測されることを検証する。
 */
package com.example.ailearninglab.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:postgresql://127.0.0.1:1/disabled}",
      "spring.datasource.username=${SPRING_DATASOURCE_USERNAME:disabled}",
      "spring.datasource.password=${SPRING_DATASOURCE_PASSWORD:}",
      "management.tracing.enabled=true",
      "management.tracing.sampling.probability=1.0",
      "management.otlp.tracing.export.enabled=false"
    })
class TracingHttpIntegrationTest {
  private static final String TRACE_ID = "0123456789abcdef0123456789abcdef";
  private static final String PARENT_SPAN_ID = "0123456789abcdef";

  @LocalServerPort int port;

  @Test
  void continuesInboundTraceContextAndExposesTraceId() throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/csrf"))
            .header("traceparent", "00-" + TRACE_ID + "-" + PARENT_SPAN_ID + "-01")
            .GET()
            .build();

    HttpResponse<String> response =
        HttpClient.newHttpClient()
            .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.headers().firstValue("X-Trace-ID")).contains(TRACE_ID);
  }
}
