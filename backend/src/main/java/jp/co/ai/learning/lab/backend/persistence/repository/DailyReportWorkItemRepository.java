package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportWorkItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyReportWorkItemRepository extends JpaRepository<DailyReportWorkItemEntity, String> {
  List<DailyReportWorkItemEntity> findByReportIdOrderByDisplayOrderAsc(String reportId);
  void deleteByReportId(String reportId);
}
