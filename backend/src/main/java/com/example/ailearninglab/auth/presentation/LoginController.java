/** 概要: ログインAPIのHTTP入出力を定義する。How: 要求・応答レコードをController内に閉じ、認証処理はサービスへ委譲する。 */
package com.example.ailearninglab.auth.presentation;

import com.example.ailearninglab.auth.application.CurrentUser;
import com.example.ailearninglab.auth.application.LoginService;
import com.fasterxml.jackson.annotation.JsonCreator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/auth")
public class LoginController {
  private final LoginService loginService;

  public LoginController(LoginService loginService) {
    this.loginService = loginService;
  }

  /** 概要: 資格情報を検証し、成功時だけ利用者情報と新しいセッションを返す。How: 入力の検査・照合・セッション確立はサービスに委譲する。 */
  @PostMapping("/login")
  public ResponseEntity<LoginSuccess> login(
      @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
    CurrentUser user = loginService.login(body.loginId(), body.password(), request, response);
    return ResponseEntity.ok(new LoginSuccess(user.userId(), user.userRole(), user.userName()));
  }

  /** ログイン要求。JSONの項目名と文字列型だけを契約にし、未知項目・型変換を拒否する。 */
  record LoginRequest(String loginId, String password) {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    static LoginRequest fromJson(JsonNode body) {
      if (body == null || !body.isObject()) throw new IllegalArgumentException("LOGIN_BODY");
      for (String name : body.propertyNames()) {
        if (!"loginId".equals(name) && !"password".equals(name)) {
          throw new IllegalArgumentException("UNKNOWN_LOGIN_FIELD");
        }
      }
      return new LoginRequest(textOrNull(body, "loginId"), textOrNull(body, "password"));
    }

    private static String textOrNull(JsonNode body, String name) {
      JsonNode value = body.get(name);
      if (value == null || value.isNull()) return null;
      if (!value.isString()) throw new IllegalArgumentException("LOGIN_FIELD_TYPE");
      return value.asString();
    }
  }

  /** ログイン成功応答。セッションID・CSRF・パスワードは返さない。 */
  record LoginSuccess(String userId, String userRole, String userName) {}
}
