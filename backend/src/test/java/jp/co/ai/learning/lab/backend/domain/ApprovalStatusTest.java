package jp.co.ai.learning.lab.backend.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 承認状態ごとの編集可否を検証します。 */
class ApprovalStatusTest {

  /** 社員編集可否の状態判定を検証します。 */
  @Test
  void editableByEmployee_returnsExpectedStates() {
    assertTrue(ApprovalStatus.DRAFT.editableByEmployee());
    assertTrue(ApprovalStatus.REJECTED.editableByEmployee());
    assertFalse(ApprovalStatus.PENDING.editableByEmployee());
    assertFalse(ApprovalStatus.APPROVED.editableByEmployee());
  }
}
