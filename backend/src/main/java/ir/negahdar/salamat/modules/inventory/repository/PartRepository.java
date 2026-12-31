package ir.negahdar.salamat.modules.inventory.repository;

import ir.negahdar.salamat.modules.inventory.model.Part;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PartRepository extends JpaRepository<Part, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    List<Part> findAllByOrderByCodeAsc();

    /** قطعات زیر حداقل موجودی (شامل تمام‌شده‌ها)؛ برای هشدار و گزارش. */
    @Query("SELECT p FROM Part p WHERE p.minStock > 0 "
            + "AND p.currentStock < p.minStock ORDER BY p.code ASC")
    List<Part> findLowStock();
}
