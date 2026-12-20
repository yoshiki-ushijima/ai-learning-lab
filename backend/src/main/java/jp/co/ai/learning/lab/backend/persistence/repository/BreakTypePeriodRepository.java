package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypePeriodEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypePeriodId;
import org.springframework.data.jpa.repository.JpaRepository;

/** 休憩時間帯の永続化操作を提供します。 */
public interface BreakTypePeriodRepository extends JpaRepository<BreakTypePeriodEntity, BreakTypePeriodId> {
  /** 指定条件に一致するデータを取得します。 */
  List<BreakTypePeriodEntity> findByIdBreakTypeIdOrderByIdDisplayOrderAsc(String breakTypeId);
}
