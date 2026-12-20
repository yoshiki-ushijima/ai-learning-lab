package jp.co.ai.learning.lab.backend.web.dto.auth;

/** CSRFトークンのレスポンスを表します。 */
public record CsrfResponse(
    String token,
    String headerName,
    String parameterName
) {
}
