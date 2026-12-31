package ir.negahdar.salamat.modules.equipment.repository;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {
    Optional<Equipment> findByCode(String code);
    // برای اسکن QR/بارکد و ورود دستی کد: بزرگی/کوچکی حروف لاتین مهم نیست.
    Optional<Equipment> findByCodeIgnoreCase(String code);
    Optional<Equipment> findBySerialNo(String serialNo);
    boolean existsBySerialNo(String serialNo);

    // یکتا بودن کد و سریال بدون حساسیت به بزرگی/کوچکی حروف لاتین بررسی می‌شود
    // تا مثلاً med-0001 و MED-0001 دو دستگاه جدا نشوند.
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
    boolean existsBySerialNoIgnoreCase(String serialNo);
    boolean existsBySerialNoIgnoreCaseAndIdNot(String serialNo, Long id);

    /** دستگاه‌های با گارانتی تا تاریخ داده‌شده؛ برای هشدار انقضای گارانتی (گام ۱۰). */
    List<Equipment> findByWarrantyEndIsNotNullAndWarrantyEndLessThanEqualOrderByWarrantyEndAsc(
            LocalDate warrantyEnd);

    /** جستجو در کد، نام، سریال و مدل (LIKE، بدون حساسیت به بزرگی/کوچکی حروف) */
    @Query("SELECT e FROM Equipment e WHERE " +
            "LOWER(e.code) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
            "LOWER(e.name) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
            "LOWER(e.serialNo) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
            "LOWER(e.model) LIKE LOWER(CONCAT('%', :q, '%'))")
    List<Equipment> search(@Param("q") String q);

    /** همه دستگاه‌ها با بخش/دسته/سازنده برای جست‌وجوی سراسری (بدون N+1). */
    @Query("SELECT e FROM Equipment e "
            + "LEFT JOIN FETCH e.location "
            + "LEFT JOIN FETCH e.category "
            + "LEFT JOIN FETCH e.manufacturer")
    List<Equipment> findAllForSearch();
}
