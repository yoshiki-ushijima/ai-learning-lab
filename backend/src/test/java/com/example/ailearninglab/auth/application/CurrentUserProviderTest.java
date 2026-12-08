package com.example.ailearninglab.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.example.ailearninglab.auth.infrastructure.UserCredentialRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

@ExtendWith(MockitoExtension.class)
class CurrentUserProviderTest {
  @Mock private UserCredentialRepository repository;

  @Test
  void returnsTheLatestUserFromTheRepository() {
    CurrentUser user = new CurrentUser("U0001", "EMPLOYEE", "山田 太郎");
    when(repository.findCurrentUser("U0001")).thenReturn(Optional.of(user));

    assertThat(new CurrentUserProvider(repository).currentUser("U0001")).isSameAs(user);
  }

  @Test
  void convertsOnlyAnAbsentUserToAnAuthenticationFailure() {
    when(repository.findCurrentUser("U9999")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> new CurrentUserProvider(repository).currentUser("U9999"))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage("USER_NOT_FOUND");
  }
}
