/** 概要: users の検索SQL・完全一致・最新利用者取得を実DBで確認する。How: 事前投入した開発データを使い、0件はemptyとして扱う。 */
package com.example.ailearninglab.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearninglab.auth.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@EnabledIfSystemProperty(named = "run.db.tests", matches = "true")
@SpringBootTest(
    properties = {
      "spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:postgresql://127.0.0.1:1/disabled}",
      "spring.datasource.username=${SPRING_DATASOURCE_USERNAME:disabled}",
      "spring.datasource.password=${SPRING_DATASOURCE_PASSWORD:}"
    })
@Transactional
class UserCredentialRepositoryTest {
  @Autowired private UserCredentialRepository repository;

  @Test
  void findsCredentialByExactLoginId() {
    var credential = repository.findByLoginId("employee001").orElseThrow();

    assertThat(credential.userId()).isEqualTo("U0001");
    assertThat(credential.loginId()).isEqualTo("employee001");
    assertThat(credential.userRole()).isEqualTo(UserRole.EMPLOYEE);
    assertThat(credential.userName()).isEqualTo("山田 太郎");
    assertThat(credential.passwordHash()).startsWith("$2a$10$");
  }

  @Test
  void doesNotTrimOrCaseFoldTheLoginId() {
    assertThat(repository.findByLoginId(" employee001").orElseThrow().userId()).isEqualTo("U0004");
    assertThat(repository.findByLoginId("EMPLOYEE001")).isEmpty();
    assertThat(repository.findByLoginId("employee001 ")).isEmpty();
  }

  @Test
  void returnsEmptyForAnUnknownLoginId() {
    assertThat(repository.findByLoginId("not-a-user")).isEmpty();
  }

  @Test
  void findsTheLatestRoleAndNameByUserId() {
    var user = repository.findCurrentUser("U0002").orElseThrow();

    assertThat(user.userId()).isEqualTo("U0002");
    assertThat(user.userRole()).isEqualTo("MANAGER");
    assertThat(user.userName()).isEqualTo("佐藤 花子");
  }

  @Test
  void returnsEmptyForAnUnknownUserId() {
    assertThat(repository.findCurrentUser("U9999")).isEmpty();
  }
}
