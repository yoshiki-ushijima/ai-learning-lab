/** 概要: 30分期限の境界と延長対象を固定する。How: 29分59秒999・ちょうど30分・30分1秒を明示的に検証する。 */
package com.example.ailearninglab.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class SessionActivityPolicyTest {
  private final SessionActivityPolicy policy = new SessionActivityPolicy();

  @Test
  void expiresExactlyThirtyMinutesAfterTheLastBusinessAccess() {
    Instant last = Instant.parse("2026-11-27T00:00:00Z");
    assertThat(policy.isExpired(last, last.plusSeconds(29 * 60 + 59).plusMillis(999))).isFalse();
    assertThat(policy.isExpired(last, last.plusSeconds(30 * 60))).isTrue();
    assertThat(policy.isExpired(last, last.plusSeconds(30 * 60 + 1))).isTrue();
  }

  @Test
  void onlySuccessfulBusinessApisExtendTheSession() {
    assertThat(policy.extendsSession("/api/reports", 200)).isTrue();
    assertThat(policy.extendsSession("/api/reports", 204)).isTrue();
    assertThat(policy.extendsSession("/api/reports", 400)).isFalse();
    assertThat(policy.extendsSession("/api/reports", 500)).isFalse();
    assertThat(policy.extendsSession("/api/auth/me", 200)).isFalse();
    assertThat(policy.extendsSession("/api/auth/csrf", 200)).isFalse();
    assertThat(policy.extendsSession("/api/auth/logout", 204)).isFalse();
    assertThat(policy.extendsSession("/reports", 200)).isFalse();
  }
}
