package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.HolidayTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** 休日種別の永続化操作を提供します。 */
public interface HolidayTypeRepository extends JpaRepository<HolidayTypeEntity, String> {
  /** findAllByOrderByDisplayOrderAscHolidayTypeAsc処理を実行します。 */
  List<HolidayTypeEntity> findAllByOrderByDisplayOrderAscHolidayTypeAsc();
  /** 指定条件に一致するデータを取得します。 */
  List<HolidayTypeEntity> findByEnabledTrueOrderByDisplayOrderAscHolidayTypeAsc();
}
