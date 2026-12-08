/**
 * 概要: 要求と応答のリストの不変性を確認する。
 * What: 入力リストの防御コピー・変更拒否・検証用nullの保持を検証する。
 */
package com.example.ailearninglab.shared.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
}
