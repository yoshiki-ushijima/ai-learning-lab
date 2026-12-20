package jp.co.ai.learning.lab.backend.security;

import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {

  private final UserRepository userRepository;

  public AppUserDetailsService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Override
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    UserEntity user = userRepository.findByLoginId(username)
        .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    return new AppPrincipal(
        user.getUserId(),
        user.getLoginId(),
        user.getEmployeeId(),
        user.getUserName(),
        user.getPasswordHash(),
        user.getUserRole());
  }
}
