package jp.co.ai.learning.lab.backend.web.dto.auth;

public record CsrfResponse(
    String token,
    String headerName,
    String parameterName
) {
}
