package jp.co.ai.learning.lab.backend.security;

import java.util.Collection;
import java.util.List;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** 認証済み利用者の属性と権限を保持します。 */
public class AppPrincipal implements UserDetails {
  private final String userId;
  private final String loginId;
  private final String employeeId;
  private final String userName;
  private final String passwordHash;
  private final UserRole role;

  /** AppPrincipalを初期化します。 */
  public AppPrincipal(
      String userId, String loginId, String employeeId, String userName, String passwordHash, UserRole role) {
    this.userId = userId;
    this.loginId = loginId;
    this.employeeId = employeeId;
    this.userName = userName;
    this.passwordHash = passwordHash;
    this.role = role;
  }

  /** 利用者IDを返します。 */
  public String userId() { return userId; }
  /** 社員IDを返します。 */
  public String employeeId() { return employeeId; }
  /** 利用者名を返します。 */
  public String userName() { return userName; }
  /** 利用者の権限種別を返します。 */
  public UserRole role() { return role; }

  @Override
  /** 利用者に付与された権限を返します。 */
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
  }

  @Override
  /** 認証に使用するパスワードハッシュを返します。 */
  public String getPassword() { return passwordHash; }
  @Override
  /** 認証に使用するログインIDを返します。 */
  public String getUsername() { return loginId; }
}
