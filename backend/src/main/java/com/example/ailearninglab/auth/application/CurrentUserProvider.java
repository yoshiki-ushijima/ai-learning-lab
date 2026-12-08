/** 概要: 認証済み要求のたびに最新の利用者情報を取得する。How: セッションのIDだけを手掛かりにDBを再検索し、不在は未認証として扱う。 */
package com.example.ailearninglab.auth.application;

import com.example.ailearninglab.auth.infrastructure.UserCredentialRepository;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserProvider {
  private final UserCredentialRepository repository;

  public CurrentUserProvider(UserCredentialRepository repository) {
    this.repository = repository;
  }

  /** 概要: 利用者IDに対応する最新情報を返す。How: DB障害はそのまま伝播し、利用者不在だけを未認証へ変換する。 */
  public CurrentUser currentUser(String userId) {
    return repository
        .findCurrentUser(userId)
        .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("USER_NOT_FOUND"));
  }
}
