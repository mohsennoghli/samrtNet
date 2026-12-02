package ir.negahdar.salamat.modules.contract.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ServiceContractEquipmentId implements Serializable {
    @Column(name = "contract_id")
    private Long contractId;

    @Column(name = "equipment_id")
    private Long equipmentId;

    public ServiceContractEquipmentId() {
    }

    public ServiceContractEquipmentId(Long contractId, Long equipmentId) {
        this.contractId = contractId;
        this.equipmentId = equipmentId;
    }

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ServiceContractEquipmentId that)) return false;
        return Objects.equals(contractId, that.contractId)
                && Objects.equals(equipmentId, that.equipmentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(contractId, equipmentId);
    }
}
