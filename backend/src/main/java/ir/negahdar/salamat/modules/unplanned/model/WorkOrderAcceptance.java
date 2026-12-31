package ir.negahdar.salamat.modules.unplanned.model;

import ir.negahdar.salamat.modules.identity.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * سابقه تأیید/رد تحویل دستور کار توسط بخش درخواست‌کننده (گام ۶).
 * هر تصمیم یک سطر جدا است تا اگر کار رد شد، اصلاح شد و دوباره برای
 * تأیید رفت، همه سابقه در پرونده دستگاه و دستور کار دیده شود.
 * تصویر امضای دستی (canvas) به‌صورت data URL از نوع PNG نگه داشته می‌شود.
 */
@Entity
@Table(name = "work_order_acceptances", indexes = {
        @Index(name = "idx_wo_acceptances_work_order", columnList = "work_order_id, decided_at")
})
public class WorkOrderAcceptance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_order_id", nullable = false)
    private WorkOrder workOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AcceptanceDecision decision;

    /** کاربر واردشده‌ای که تصمیم را ثبت کرده است (برای حسابرسی). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_id", nullable = false)
    private User decidedBy;

    /** نام تأییدکننده/امضاکننده همان‌طور که روی فرم نوشته شده است. */
    @Column(name = "signer_name", nullable = false, length = 200)
    private String signerName;

    /** دلیل رد (الزامی در رد) یا توضیح تأیید تحویل. */
    @Column(columnDefinition = "TEXT")
    private String reason;

    /** تصویر امضای دستی: data:image/png;base64,... (در تأیید الزامی، در رد اختیاری). */
    @Column(name = "signature_image", columnDefinition = "TEXT")
    private String signatureImage;

    @Column(name = "decided_at", nullable = false)
    private LocalDateTime decidedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public WorkOrder getWorkOrder() { return workOrder; }
    public void setWorkOrder(WorkOrder workOrder) { this.workOrder = workOrder; }
    public AcceptanceDecision getDecision() { return decision; }
    public void setDecision(AcceptanceDecision decision) { this.decision = decision; }
    public User getDecidedBy() { return decidedBy; }
    public void setDecidedBy(User decidedBy) { this.decidedBy = decidedBy; }
    public String getSignerName() { return signerName; }
    public void setSignerName(String signerName) { this.signerName = signerName; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getSignatureImage() { return signatureImage; }
    public void setSignatureImage(String signatureImage) { this.signatureImage = signatureImage; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
}
