package com.example.ailearninglab.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.quicktheories.QuickTheory.qt;
import static org.quicktheories.generators.SourceDSL.integers;
import static org.quicktheories.generators.SourceDSL.longs;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class SessionActivityPolicyPropertyTest {
  private static final Instant LAST = Instant.parse("2026-11-27T00:00:00Z");
  private final SessionActivityPolicy policy = new SessionActivityPolicy();

  @Test
  void expiryMatchesTheThirtyMinuteBoundaryForAnyElapsedMilliseconds() {
    qt().withFixedSeed(20261122L)
        .withExamples(200)
        .forAll(longs().between(0L, 60L * 60L * 1000L))
        .check(
            elapsed ->
                policy.isExpired(LAST, LAST.plusMillis(elapsed)) == (elapsed >= 30L * 60L * 1000L));
  }

  @Test
  void onlySuccessfulBusinessApiStatusesExtendTheSession() {
    qt().withFixedSeed(20261122L)
        .withExamples(200)
        .forAll(integers().between(100, 599))
        .check(status -> policy.extendsSession("/api/reports", status) == (status < 400));
  }

  @Test
  void authenticationApiPathsNeverExtendTheSession() {
    qt().withFixedSeed(20261122L)
        .withExamples(200)
        .forAll(integers().between(200, 399))
        .check(
            status ->
                !policy.extendsSession("/api/auth/me", status)
                    && !policy.extendsSession("/api/auth/csrf", status)
                    && !policy.extendsSession("/api/auth/logout", status));
  }

  @Test
  void aBoundaryExampleIsKeptAsAConcreteRegression() {
    assertThat(policy.isExpired(LAST, LAST.plusSeconds(30 * 60))).isTrue();
    assertThat(policy.isExpired(LAST, LAST.plusSeconds(30 * 60 - 1))).isFalse();
  }
}
