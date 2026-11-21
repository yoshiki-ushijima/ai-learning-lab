package com.example.dailyreport.service;

import com.example.dailyreport.exception.ApiException;
import com.example.dailyreport.exception.ApiExceptions;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PasswordPolicy {

    public void validateForLogin(String password) {
        Map<String, String> errors = basicErrors(password);
        if (!errors.isEmpty()) {
            throw ApiExceptions.badRequest("入力内容が不正です。", errors);
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "AUTHENTICATION_FAILED",
                    "ログインIDまたはパスワードが正しくありません。"
            );
        }
    }

    public Map<String, String> creationErrors(String password) {
        Map<String, String> errors = basicErrors(password);
        if (password != null && !password.isEmpty()) {
            if (password.codePointCount(0, password.length()) < 12) {
                errors.put("password", "初期パスワードは12文字以上で入力してください。");
            }
            if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
                errors.put("password", "初期パスワードはUTF-8で72バイト以内にしてください。");
            }
        }
        return errors;
    }

    private Map<String, String> basicErrors(String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (password == null || password.isEmpty()) {
            errors.put("password", "パスワードを入力してください。");
            return errors;
        }
        if (password.codePointCount(0, password.length()) > 72) {
            errors.put("password", "パスワードは72文字以内で入力してください。");
        }
        if (password.codePoints().anyMatch(PasswordPolicy::isForbiddenControl)) {
            errors.put(
                    "password",
                    "パスワードに改行、タブなどの制御文字は使用できません。"
            );
        }
        return errors;
    }

    private static boolean isForbiddenControl(int codePoint) {
        return codePoint <= 0x1f
                || codePoint >= 0x7f && codePoint <= 0x9f
                || codePoint == 0x2028
                || codePoint == 0x2029;
    }
}
