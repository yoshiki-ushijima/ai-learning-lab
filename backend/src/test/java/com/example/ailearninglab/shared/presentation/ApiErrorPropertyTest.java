/**
 * 概要: 共通APIエラーの未知コードに対する契約をプロパティベーステストで確認する。
 * What: 任意の整数から作った未知コードでも、コードを保持し安全な文言を返すことを検証する。
 */
package com.example.ailearninglab.shared.presentation;

import static org.quicktheories.QuickTheory.qt;
import static org.quicktheories.generators.SourceDSL.integers;

import org.junit.jupiter.api.Test;

class ApiErrorPropertyTest {

  /** 概要: 未知コードの保持と既定文言を確認する。What: 固定seedで生成した任意の整数をコードへ変換する。 */
  @Test
  void unknownCodeKeepsCodeAndReturnsSafeMessage() {
    qt().withFixedSeed(20261122L)
        .withExamples(200)
        .forAll(integers().all())
        .check(
            value -> {
              String code = "UNKNOWN_" + value;
              ApiError error = ApiError.of(code);
              return error.code().equals(code)
                  && error.message() != null
                  && !error.message().isBlank()
                  && error.details().isEmpty()
                  && error.field() == null;
            });
  }
}
