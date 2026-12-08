/** 概要: 認証済み利用者の最新情報を表す。How: 応答に必要なID・ロール・氏名だけを保持する。 */
package com.example.ailearninglab.auth.application;

public record CurrentUser(String userId, String userRole, String userName) {}
