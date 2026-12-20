package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypePeriodEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypePeriodId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BreakTypePeriodRepository extends JpaRepository<BreakTypePeriodEntity, BreakTypePeriodId> {
  List<BreakTypePeriodEntity> findByIdBreakTypeIdOrderByIdDisplayOrderAsc(String breakTypeId);
}
