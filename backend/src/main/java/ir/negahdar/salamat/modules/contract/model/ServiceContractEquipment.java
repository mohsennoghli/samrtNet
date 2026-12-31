package ir.negahdar.salamat.modules.contract.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "service_contract_equipment")
public class ServiceContractEquipment {
    @EmbeddedId
    private ServiceContractEquipmentId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("contractId")
    @JoinColumn(name = "contract_id", nullable = false)
    private ServiceContract contract;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("equipmentId")
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(name = "cover_from")
    private LocalDate coverFrom;

    @Column(name = "cover_to")
    private LocalDate coverTo;

    /**
     * سهم هزینه این دستگاه از مبلغ کل قرارداد (گام ۱۰)؛ اگر خالی باشد
     * باقی‌مانده مبلغ بین دستگاه‌های بدون سهم، مساوی تقسیم می‌شود.
     */
    @Column(name = "allocated_amount", precision = 18, scale = 2)
    private BigDecimal allocatedAmount;

    public ServiceContractEquipmentId getId() { return id; }
    public void setId(ServiceContractEquipmentId id) { this.id = id; }
    public ServiceContract getContract() { return contract; }
    public void setContract(ServiceContract contract) { this.contract = contract; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public LocalDate getCoverFrom() { return coverFrom; }
    public void setCoverFrom(LocalDate coverFrom) { this.coverFrom = coverFrom; }
    public LocalDate getCoverTo() { return coverTo; }
    public void setCoverTo(LocalDate coverTo) { this.coverTo = coverTo; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
}
