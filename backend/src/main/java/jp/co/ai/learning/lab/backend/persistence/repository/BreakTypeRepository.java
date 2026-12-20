package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.Optional;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** 休憩種別の永続化操作を提供します。 */
public interface BreakTypeRepository extends JpaRepository<BreakTypeEntity, String> {
  /** 指定条件に一致するデータを取得します。 */
  Optional<BreakTypeEntity> findByBreakTypeIdAndEnabledTrue(String breakTypeId);
}
