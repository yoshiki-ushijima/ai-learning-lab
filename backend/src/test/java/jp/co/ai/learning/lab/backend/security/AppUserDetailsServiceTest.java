package jp.co.ai.learning.lab.backend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.Optional;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/** 利用者詳細サービスを検証します。 */
@ExtendWith(MockitoExtension.class)
class AppUserDetailsServiceTest {

  @Mock private UserRepository userRepository;

  private AppUserDetailsService service;

  /** テスト対象を初期化します。 */
  @BeforeEach
  void setUp() {
    service = new AppUserDetailsService(userRepository);
  }

  /** 取得した利用者が認証主体に変換されることを検証します。 */
  @Test
  void loadUserByUsername_mapsToPrincipal() {
    UserEntity user = new UserEntity();
    user.setUserId("U1");
    user.setLoginId("login1");
    user.setEmployeeId("E1");
    user.setUserName("利用者1");
    user.setPasswordHash("hash");
    user.setUserRole(UserRole.ADMIN);
    when(userRepository.findByLoginId("login1")).thenReturn(Optional.of(user));

    AppPrincipal principal = (AppPrincipal) service.loadUserByUsername("login1");

    assertEquals("U1", principal.userId());
    assertEquals(UserRole.ADMIN, principal.role());
  }

  /** 存在しないログインIDを拒否することを検証します。 */
  @Test
  void loadUserByUsername_throwsWhenUserNotFound() {
    when(userRepository.findByLoginId("missing")).thenReturn(Optional.empty());

    assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("missing"));
  }
}
