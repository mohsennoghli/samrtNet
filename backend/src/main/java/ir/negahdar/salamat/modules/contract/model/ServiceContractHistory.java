package ir.negahdar.salamat.modules.contract.model;

import ir.negahdar.salamat.modules.identity.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * سابقه قرارداد سرویس (گام ۱۰): ثبت، ویرایش، تمدید (با قرارداد مرتبط)،
 * فسخ و فعال‌سازی دوباره با ثبت‌کننده و تاریخ.
 */
@Entity
@Table(name = "service_contract_history")
public class ServiceContractHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id", nullable = false)
    private ServiceContract contract;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ContractHistoryAction action;

    /** قرارداد مرتبط؛ مثلاً در تمدید، قرارداد تازه یا قبلی. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "related_contract_id")
    private ServiceContract relatedContract;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt = LocalDateTime.now();

    @Column(columnDefinition = "TEXT")
    private String note;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ServiceContract getContract() { return contract; }
    public void setContract(ServiceContract contract) { this.contract = contract; }
    public ContractHistoryAction getAction() { return action; }
    public void setAction(ContractHistoryAction action) { this.action = action; }
    public ServiceContract getRelatedContract() { return relatedContract; }
    public void setRelatedContract(ServiceContract relatedContract) { this.relatedContract = relatedContract; }
    public User getChangedBy() { return changedBy; }
    public void setChangedBy(User changedBy) { this.changedBy = changedBy; }
    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
