package jp.co.ai.learning.lab.backend.domain;

/** 日報の承認状態を表します。 */
public enum ApprovalStatus {
  DRAFT,
  PENDING,
  REJECTED,
  APPROVED;

  /** 社員が編集可能な承認状態か判定します。 */
  public boolean editableByEmployee() {
    return this == DRAFT || this == REJECTED;
  }
}
