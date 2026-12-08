/** 概要: 資格情報不一致を表す固定例外。How: 利用者の存在・入力値・ハッシュを保持せず、401の共通文言へ変換させる。 */
package com.example.ailearninglab.auth.application;

public class InvalidCredentialsException extends RuntimeException {
  public InvalidCredentialsException() {
    super("INVALID_CREDENTIALS");
  }
}
