package ir.negahdar.salamat.modules.inventory.repository;

import ir.negahdar.salamat.modules.inventory.model.PartOrderStatus;
import ir.negahdar.salamat.modules.inventory.model.PartPurchaseOrder;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartPurchaseOrderRepository
        extends JpaRepository<PartPurchaseOrder, Long> {

    List<PartPurchaseOrder> findAllByOrderByCreatedAtDescIdDesc();

    List<PartPurchaseOrder> findByPartIdOrderByCreatedAtDescIdDesc(Long partId);

    List<PartPurchaseOrder> findByStatusInOrderByExpectedDateAscIdAsc(
            Collection<PartOrderStatus> statuses);

    boolean existsByOrderNoIgnoreCase(String orderNo);
}
