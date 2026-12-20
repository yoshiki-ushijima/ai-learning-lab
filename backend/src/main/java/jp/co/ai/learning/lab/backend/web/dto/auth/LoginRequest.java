package jp.co.ai.learning.lab.backend.web.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank(message = "loginId is required")
    @Size(max = 80, message = "loginId must be 80 characters or less")
    String loginId,

    @NotBlank(message = "password is required")
    @Size(max = 72, message = "password must be 72 characters or less")
    String password
) {
}
