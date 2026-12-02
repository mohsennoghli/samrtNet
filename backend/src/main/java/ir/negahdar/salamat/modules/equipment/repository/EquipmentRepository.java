package ir.negahdar.salamat.modules.equipment.repository;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {
    Optional<Equipment> findByCode(String code);
    Optional<Equipment> findBySerialNo(String serialNo);
    boolean existsBySerialNo(String serialNo);

    /** جستجو در کد، نام، سریال و مدل (LIKE، بدون حساسیت به بزرگی/کوچکی حروف) */
    @Query("SELECT e FROM Equipment e WHERE " +
            "LOWER(e.code) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
            "LOWER(e.name) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
            "LOWER(e.serialNo) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
            "LOWER(e.model) LIKE LOWER(CONCAT('%', :q, '%'))")
    List<Equipment> search(@Param("q") String q);
}
