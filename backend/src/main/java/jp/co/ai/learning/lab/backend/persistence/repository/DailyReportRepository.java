package jp.co.ai.learning.lab.backend.persistence.repository;

import java.time.LocalDate;
import java.util.Optional;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DailyReportRepository extends JpaRepository<DailyReportEntity, String>, JpaSpecificationExecutor<DailyReportEntity> {
  Optional<DailyReportEntity> findByEmployeeUserIdAndReportDate(String employeeUserId, LocalDate reportDate);
  boolean existsByEmployeeUserIdAndReportDateAndReportIdNot(String employeeUserId, LocalDate reportDate, String reportId);
}
