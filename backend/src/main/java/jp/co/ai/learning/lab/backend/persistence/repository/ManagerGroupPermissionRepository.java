package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.ManagerGroupPermissionEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.ManagerGroupPermissionId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ManagerGroupPermissionRepository extends JpaRepository<ManagerGroupPermissionEntity, ManagerGroupPermissionId> {
  List<ManagerGroupPermissionEntity> findByIdManagerUserId(String managerUserId);
}
