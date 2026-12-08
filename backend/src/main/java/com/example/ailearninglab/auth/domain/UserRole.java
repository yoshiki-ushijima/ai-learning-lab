/** 概要: users.user_role の定義済みロールを表す。How: DB値を列挙へ完全一致で変換し、未知値は既定値にせず拒否する。 */
package com.example.ailearninglab.auth.domain;

public enum UserRole {
  EMPLOYEE,
  MANAGER,
  ADMIN;

  /** 概要: DBのロール文字列を列挙へ変換する。How: 完全一致だけを受理し、未知値はデータ不整合として例外にする。 */
  public static UserRole fromDb(String value) {
    for (UserRole role : values()) {
      if (role.name().equals(value)) return role;
    }
    throw new IllegalStateException("UNKNOWN_USER_ROLE");
  }
}
