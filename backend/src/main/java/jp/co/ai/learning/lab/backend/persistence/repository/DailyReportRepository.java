package jp.co.ai.learning.lab.backend.persistence.repository;

import java.time.LocalDate;
import java.util.Optional;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** 日報の永続化操作を提供します。 */
public interface DailyReportRepository extends JpaRepository<DailyReportEntity, String>, JpaSpecificationExecutor<DailyReportEntity> {
  /** 指定条件に一致するデータを取得します。 */
  Optional<DailyReportEntity> findByEmployeeUserIdAndReportDate(String employeeUserId, LocalDate reportDate);
  /** 指定条件に一致するデータが存在するか判定します。 */
  boolean existsByEmployeeUserIdAndReportDateAndReportIdNot(String employeeUserId, LocalDate reportDate, String reportId);
}
