package jp.co.ai.learning.lab.backend.security;

import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
/** 利用者情報から認証主体を構築します。 */
public class AppUserDetailsService implements UserDetailsService {

  private final UserRepository userRepository;

  /** AppUserDetailsServiceを初期化します。 */
  public AppUserDetailsService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Override
  /** ログインIDから認証利用者情報を読み込みます。 */
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    UserEntity user = userRepository.findByLoginId(username)
        .orElseThrow(() -> new UsernameNotFoundException("利用者が見つかりません"));
    return new AppPrincipal(
        user.getUserId(),
        user.getLoginId(),
        user.getEmployeeId(),
        user.getUserName(),
        user.getPasswordHash(),
        user.getUserRole());
  }
}
