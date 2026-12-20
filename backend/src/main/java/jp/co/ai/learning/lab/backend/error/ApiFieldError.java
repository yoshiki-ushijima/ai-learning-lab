package jp.co.ai.learning.lab.backend.error;

/** 入力項目の検証エラーを表します。 */
public record ApiFieldError(String field, String message) {
}
