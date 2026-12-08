package com.example.ailearninglab.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UserRoleTest {
  @Test
  void convertsEveryDefinedDatabaseValue() {
    for (UserRole role : UserRole.values()) {
      assertThat(UserRole.fromDb(role.name())).isEqualTo(role);
    }
  }

  @Test
  void rejectsAnUnknownDatabaseValueInsteadOfUsingADefault() {
    assertThatThrownBy(() -> UserRole.fromDb("ROOT"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("UNKNOWN_USER_ROLE");
  }
}
