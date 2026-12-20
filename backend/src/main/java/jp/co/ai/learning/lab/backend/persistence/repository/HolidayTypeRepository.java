package jp.co.ai.learning.lab.backend.persistence.repository;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.HolidayTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HolidayTypeRepository extends JpaRepository<HolidayTypeEntity, String> {
  List<HolidayTypeEntity> findAllByOrderByDisplayOrderAscHolidayTypeAsc();
  List<HolidayTypeEntity> findByEnabledTrueOrderByDisplayOrderAscHolidayTypeAsc();
}
