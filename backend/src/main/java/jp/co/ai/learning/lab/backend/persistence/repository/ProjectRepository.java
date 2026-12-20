package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.ProjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** プロジェクトの永続化操作を提供します。 */
public interface ProjectRepository extends JpaRepository<ProjectEntity, String> {
  /** 指定条件に一致するデータを取得します。 */
  List<ProjectEntity> findByEnabledTrueOrderByDisplayOrderAscProjectIdAsc();
}
