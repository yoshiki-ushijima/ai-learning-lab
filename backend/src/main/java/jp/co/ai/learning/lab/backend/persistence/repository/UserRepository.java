package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import java.util.Optional;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, String> {
  Optional<UserEntity> findByLoginId(String loginId);
  Optional<UserEntity> findByEmployeeId(String employeeId);
  List<UserEntity> findByUserRole(UserRole userRole);
  List<UserEntity> findByGroupIdIn(List<String> groupIds);
}
