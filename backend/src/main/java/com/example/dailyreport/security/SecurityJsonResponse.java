package com.example.dailyreport.security;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public final class SecurityJsonResponse {

    private SecurityJsonResponse() {
    }

    public static void unauthenticated(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                "{\"code\":\"UNAUTHENTICATED\","
                        + "\"message\":\"認証が必要です。\","
                        + "\"fieldErrors\":{}}"
        );
    }

    public static void forbidden(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                "{\"code\":\"FORBIDDEN\","
                        + "\"message\":\"この操作を行う権限がないか、CSRFトークンが不正です。\","
                        + "\"fieldErrors\":{}}"
        );
    }

    public static void sessionExpired(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                "{\"code\":\"SESSION_EXPIRED\","
                        + "\"message\":\"セッションの有効期限が切れました。再度ログインしてください。\","
                        + "\"fieldErrors\":{}}"
        );
    }
}
