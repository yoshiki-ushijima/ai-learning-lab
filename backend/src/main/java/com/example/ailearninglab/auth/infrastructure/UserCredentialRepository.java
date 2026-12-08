/** 概要: users からログイン照合・最新利用者情報に必要な行を取得する。How: SQLと行変換をRepositoryに閉じ込め、DataAccessの件数契約をそのまま使う。 */
package com.example.ailearninglab.auth.infrastructure;

import com.example.ailearninglab.auth.application.CurrentUser;
import com.example.ailearninglab.auth.domain.UserCredential;
import com.example.ailearninglab.auth.domain.UserRole;
import com.example.ailearninglab.shared.infrastructure.persistence.DataAccess;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class UserCredentialRepository {
  private static final RowMapper<UserCredential> CREDENTIAL_MAPPER =
      (rows, rowNumber) ->
          new UserCredential(
              rows.getString("user_id"),
              rows.getString("login_id"),
              rows.getString("password_hash"),
              UserRole.fromDb(rows.getString("user_role")),
              rows.getString("user_name"));

  private final DataAccess dataAccess;

  public UserCredentialRepository(DataAccess dataAccess) {
    this.dataAccess = dataAccess;
  }

  /** 概要: ログインIDの完全一致で照合行を取得する。How: 大小文字変換をせず、0件はempty、複数件はDataAccessの例外に委ねる。 */
  public Optional<UserCredential> findByLoginId(String loginId) {
    return dataAccess.selectOne(
        "SELECT user_id, login_id, password_hash, user_role, user_name FROM users WHERE login_id = ?",
        CREDENTIAL_MAPPER,
        loginId);
  }

  /** 概要: 利用者IDから最新の表示情報を取得する。How: ロール・氏名だけを選び、未知ロールは変換時に拒否する。 */
  public Optional<CurrentUser> findCurrentUser(String userId) {
    return dataAccess.selectOne(
        "SELECT user_id, user_role, user_name FROM users WHERE user_id = ?",
        (rows, rowNumber) ->
            new CurrentUser(
                rows.getString("user_id"),
                UserRole.fromDb(rows.getString("user_role")).name(),
                rows.getString("user_name")),
        userId);
  }
}
