package jp.co.ai.learning.lab.backend.persistence.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

/** 複合IDの同値性を検証します。 */
class BreakTypePeriodIdTest {

  /** 同じ内容のIDが同値になることを検証します。 */
  @Test
  void equalsAndHashCode_matchWhenFieldsAreSame() {
    BreakTypePeriodId left = new BreakTypePeriodId();
    left.setBreakTypeId("B1");
    left.setDisplayOrder(1);
    BreakTypePeriodId right = new BreakTypePeriodId();
    right.setBreakTypeId("B1");
    right.setDisplayOrder(1);

    assertEquals(left, right);
    assertEquals(left.hashCode(), right.hashCode());
  }

  /** 異なる内容のIDが非同値になることを検証します。 */
  @Test
  void equals_returnsFalseWhenFieldsDiffer() {
    BreakTypePeriodId left = new BreakTypePeriodId();
    left.setBreakTypeId("B1");
    left.setDisplayOrder(1);
    BreakTypePeriodId right = new BreakTypePeriodId();
    right.setBreakTypeId("B1");
    right.setDisplayOrder(2);

    assertNotEquals(left, right);
  }
}
