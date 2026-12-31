package ir.negahdar.salamat.modules.assistant.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * زمینه گفتگوی هر کاربر برای ارجاع «همون رو» (گام ۱۸): آخرین دستگاه،
 * دستور کار و درخواست تعمیری که در چت درباره‌شان حرف زده شده است.
 */
@Entity
@Table(name = "assistant_conversation_context")
public class AssistantConversationContext {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "last_equipment_id")
    private Long lastEquipmentId;

    @Column(name = "last_work_order_id")
    private Long lastWorkOrderId;

    @Column(name = "last_repair_request_id")
    private Long lastRepairRequestId;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getLastEquipmentId() { return lastEquipmentId; }
    public void setLastEquipmentId(Long lastEquipmentId) { this.lastEquipmentId = lastEquipmentId; }
    public Long getLastWorkOrderId() { return lastWorkOrderId; }
    public void setLastWorkOrderId(Long lastWorkOrderId) { this.lastWorkOrderId = lastWorkOrderId; }
    public Long getLastRepairRequestId() { return lastRepairRequestId; }
    public void setLastRepairRequestId(Long lastRepairRequestId) { this.lastRepairRequestId = lastRepairRequestId; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
