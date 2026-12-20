package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.Optional;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BreakTypeRepository extends JpaRepository<BreakTypeEntity, String> {
  Optional<BreakTypeEntity> findByBreakTypeIdAndEnabledTrue(String breakTypeId);
}
