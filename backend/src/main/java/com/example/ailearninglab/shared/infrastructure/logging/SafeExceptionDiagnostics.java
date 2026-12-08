/**
 * 概要: 機密情報を含めない例外診断を作成する。
 * How: 例外本文を読まず、型と発生位置を有限長で取得する。
 */
package com.example.ailearninglab.shared.infrastructure.logging;

import java.util.ArrayList;
import java.util.List;

/** 例外本文を読まずに、例外型と呼び出し位置を有限長で記録する。 */
public final class SafeExceptionDiagnostics {
  /**
   * 概要: 静的な共通処理のインスタンス化を制限する。
   * How: privateコンストラクターで外部からの生成を防ぐ。
   */
  private SafeExceptionDiagnostics() {}

  /**
   * 概要: 例外の型と発生位置を安全に取得する。
   * How: 原因は最大5段、各スタックは最大20位置として診断の長さを制限する。
   */
  public static List<String> describe(Throwable error) {
    // Why not: Throwableの本文やtoStringは入力値を含み得るため、ログ診断には型と位置だけを有限長で採る。
    List<String> result = new ArrayList<>();
    Throwable current = error;
    for (int cause = 0; current != null && cause < 5; cause++) {
      result.add(current.getClass().getName());
      StackTraceElement[] frames = current.getStackTrace();
      for (int frame = 0; frame < Math.min(frames.length, 20); frame++) {
        StackTraceElement position = frames[frame];
        result.add(
            position.getClassName()
                + "."
                + position.getMethodName()
                + ":"
                + position.getLineNumber());
      }
      current = current.getCause();
    }
    return List.copyOf(result);
  }
}
