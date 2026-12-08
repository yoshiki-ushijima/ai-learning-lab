/** 概要: ログイン照合に必要な利用者情報を保持する。How: 入力値・セッションを混ぜず、DB行の値だけを記録する。 */
package com.example.ailearninglab.auth.domain;

public record UserCredential(
    String userId, String loginId, String passwordHash, UserRole userRole, String userName) {}
