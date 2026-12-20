package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.Optional;
import jp.co.ai.learning.lab.backend.persistence.entity.WorkTimeTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkTimeTypeRepository extends JpaRepository<WorkTimeTypeEntity, String> {
  Optional<WorkTimeTypeEntity> findByWorkTimeTypeIdAndEnabledTrue(String workTimeTypeId);
}
