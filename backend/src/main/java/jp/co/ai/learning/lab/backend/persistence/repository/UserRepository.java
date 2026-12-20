package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import java.util.Optional;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** 利用者の永続化操作を提供します。 */
public interface UserRepository extends JpaRepository<UserEntity, String> {
  /** 指定条件に一致するデータを取得します。 */
  Optional<UserEntity> findByLoginId(String loginId);
  /** 指定条件に一致するデータを取得します。 */
  Optional<UserEntity> findByEmployeeId(String employeeId);
  /** 指定条件に一致するデータを取得します。 */
  List<UserEntity> findByUserRole(UserRole userRole);
  /** 指定条件に一致するデータを取得します。 */
  List<UserEntity> findByGroupIdIn(List<String> groupIds);
}
