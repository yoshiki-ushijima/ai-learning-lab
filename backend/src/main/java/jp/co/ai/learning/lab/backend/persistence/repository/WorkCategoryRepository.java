package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.WorkCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkCategoryRepository extends JpaRepository<WorkCategoryEntity, String> {
  List<WorkCategoryEntity> findByEnabledTrueOrderByDisplayOrderAscWorkCategoryIdAsc();
}
