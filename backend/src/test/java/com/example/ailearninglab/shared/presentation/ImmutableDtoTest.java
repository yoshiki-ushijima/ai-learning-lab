/**
 * 概要: 要求と応答のリストの不変性を確認する。
 * What: 入力リストの防御コピー・変更拒否・検証用nullの保持を検証する。
 */
package com.example.ailearninglab.shared.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ailearninglab.shared.application.exception.InputValidationException.Code;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ImmutableDtoTest {
  /**
   * 概要: エラーDTOの不変性を確認する。
   * What: 入力の詳細リストをコピーし、外部から変更できない。
   */
  @Test
  void apiErrorCopiesDetailsAndRejectsExternalMutation() {
    List<Object> source = new ArrayList<>(List.of("detail"));
    ApiError error = new ApiError("VALIDATION_ERROR", "message", source, null);
    source.clear();
    assertThat(error.details()).containsExactly("detail");
    assertThatThrownBy(() -> error.details().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  /**
   * 概要: 空の詳細とnull詳細の扱いを確認する。
   * What: 共有の空リストは許し、詳細省略のnullは長さ取得時点で拒否する。
   */
  @Test
  void apiErrorAcceptsEmptyDetailsAndRejectsNullDetails() {
    ApiError error = new ApiError("VALIDATION_ERROR", "message", List.of(), null);
    assertThat(error.details()).isEmpty();
    assertThatThrownBy(() -> new ApiError("VALIDATION_ERROR", "message", null, null))
        .isInstanceOf(NullPointerException.class);
  }

  /**
   * 概要: 生成結果の等価契約を確認する。
   * What: 同じ固定文言から作った応答は同じ値として比較できる。
   */
  @Test
  void fixedErrorsCompareByValue() {
    assertThat(ApiError.of("FORBIDDEN")).isEqualTo(ApiError.of("FORBIDDEN"));
    assertThat(ApiError.input(Code.REQUIRED, "example"))
        .isNotEqualTo(ApiError.input(Code.TOO_LONG, "example"));
  }
}
