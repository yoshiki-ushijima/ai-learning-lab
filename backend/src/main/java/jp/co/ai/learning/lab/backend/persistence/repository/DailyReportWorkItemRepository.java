package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportWorkItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** 日報作業項目の永続化操作を提供します。 */
public interface DailyReportWorkItemRepository extends JpaRepository<DailyReportWorkItemEntity, String> {
  /** 指定条件に一致するデータを取得します。 */
  List<DailyReportWorkItemEntity> findByReportIdOrderByDisplayOrderAsc(String reportId);
  /** 指定条件に一致するデータを削除します。 */
  void deleteByReportId(String reportId);
}
