package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrderAcceptance;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderAcceptanceRepository extends JpaRepository<WorkOrderAcceptance, Long> {
    /** سابقه تأیید/رد یک دستور کار، از قدیمی به جدید. */
    List<WorkOrderAcceptance> findByWorkOrderIdOrderByDecidedAtAscIdAsc(Long workOrderId);

    /** سابقه چند دستور کار با یک پرس‌وجو (برای فهرست و پرونده دستگاه). */
    List<WorkOrderAcceptance> findByWorkOrderIdInOrderByDecidedAtAscIdAsc(Collection<Long> workOrderIds);
}
