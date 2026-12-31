package ir.negahdar.salamat.modules.missing.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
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
 * درخواست اسقاط و حذف دستگاه از دارایی با دلیل و تأیید (گام ۱۲):
 * درخواست را تکنسین یا سرپرست می‌دهد و سرپرست نت یا مدیر سیستم
 * تأیید یا رد می‌کند (تأییدکننده درخواست خودش نیست، مگر مدیر
 * سیستم). با تأیید، دستگاه «اسقاط‌شده» می‌شود ولی سابقه‌اش
 * (دستور کار، PM، پرونده پیدا نشد) پاک نمی‌شود.
 */
@Entity
@Table(name = "disposal_records")
public class DisposalRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    /** پرونده پیدا نشد مرتبط، وقتی اسقاط از مسیر UTL است. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "missing_case_id")
    private MissingCase missingCase;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DisposalState state = DisposalState.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DisposalReason reason;

    @Column(name = "reason_note", columnDefinition = "TEXT")
    private String reasonNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by")
    private User requestedBy;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "decision_note", columnDefinition = "TEXT")
    private String decisionNote;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public MissingCase getMissingCase() { return missingCase; }
    public void setMissingCase(MissingCase missingCase) {
        this.missingCase = missingCase;
    }
    public DisposalState getState() { return state; }
    public void setState(DisposalState state) { this.state = state; }
    public DisposalReason getReason() { return reason; }
    public void setReason(DisposalReason reason) { this.reason = reason; }
    public String getReasonNote() { return reasonNote; }
    public void setReasonNote(String reasonNote) {
        this.reasonNote = reasonNote;
    }
    public User getRequestedBy() { return requestedBy; }
    public void setRequestedBy(User requestedBy) {
        this.requestedBy = requestedBy;
    }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }
    public User getDecidedBy() { return decidedBy; }
    public void setDecidedBy(User decidedBy) { this.decidedBy = decidedBy; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) {
        this.decidedAt = decidedAt;
    }
    public String getDecisionNote() { return decisionNote; }
    public void setDecisionNote(String decisionNote) {
        this.decisionNote = decisionNote;
    }
}
