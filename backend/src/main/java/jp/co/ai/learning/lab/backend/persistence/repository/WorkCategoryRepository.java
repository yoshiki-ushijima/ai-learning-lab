package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.WorkCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** 作業分類の永続化操作を提供します。 */
public interface WorkCategoryRepository extends JpaRepository<WorkCategoryEntity, String> {
  /** 指定条件に一致するデータを取得します。 */
  List<WorkCategoryEntity> findByEnabledTrueOrderByDisplayOrderAscWorkCategoryIdAsc();
}
