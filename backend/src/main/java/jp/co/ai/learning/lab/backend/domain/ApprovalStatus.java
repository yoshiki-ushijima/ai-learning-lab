package jp.co.ai.learning.lab.backend.domain;

public enum ApprovalStatus {
  DRAFT,
  PENDING,
  REJECTED,
  APPROVED;

  public boolean editableByEmployee() {
    return this == DRAFT || this == REJECTED;
  }
}
