package jp.co.ai.learning.lab.backend.security;

import java.util.Collection;
import java.util.List;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AppPrincipal implements UserDetails {
  private final String userId;
  private final String loginId;
  private final String employeeId;
  private final String userName;
  private final String passwordHash;
  private final UserRole role;

  public AppPrincipal(
      String userId, String loginId, String employeeId, String userName, String passwordHash, UserRole role) {
    this.userId = userId;
    this.loginId = loginId;
    this.employeeId = employeeId;
    this.userName = userName;
    this.passwordHash = passwordHash;
    this.role = role;
  }

  public String userId() { return userId; }
  public String employeeId() { return employeeId; }
  public String userName() { return userName; }
  public UserRole role() { return role; }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
  }

  @Override
  public String getPassword() { return passwordHash; }
  @Override
  public String getUsername() { return loginId; }
}
