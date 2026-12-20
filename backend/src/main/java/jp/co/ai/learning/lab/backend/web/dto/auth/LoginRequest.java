package jp.co.ai.learning.lab.backend.web.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** ログイン要求を表します。 */
public record LoginRequest(
    @NotBlank(message = "ログインIDは必須です")
    @Size(max = 80, message = "ログインIDは80文字以内にしてください")
    String loginId,

    @NotBlank(message = "パスワードは必須です")
    @Size(max = 72, message = "パスワードは72文字以内にしてください")
    String password
) {
}
