package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.ManagerGroupPermissionEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.ManagerGroupPermissionId;
import org.springframework.data.jpa.repository.JpaRepository;

/** 管理者のグループ権限の永続化操作を提供します。 */
public interface ManagerGroupPermissionRepository extends JpaRepository<ManagerGroupPermissionEntity, ManagerGroupPermissionId> {
  /** 指定条件に一致するデータを取得します。 */
  List<ManagerGroupPermissionEntity> findByIdManagerUserId(String managerUserId);
}
