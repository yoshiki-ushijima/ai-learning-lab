package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.Optional;
import jp.co.ai.learning.lab.backend.persistence.entity.WorkTimeTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** 勤務時間種別の永続化操作を提供します。 */
public interface WorkTimeTypeRepository extends JpaRepository<WorkTimeTypeEntity, String> {
  /** 指定条件に一致するデータを取得します。 */
  Optional<WorkTimeTypeEntity> findByWorkTimeTypeIdAndEnabledTrue(String workTimeTypeId);
}
