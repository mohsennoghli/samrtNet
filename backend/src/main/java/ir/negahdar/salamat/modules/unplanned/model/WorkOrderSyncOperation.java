package ir.negahdar.salamat.modules.unplanned.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * نتیجه یک عملیات همگام‌سازی آفلاین دستور کار (گام ۵).
 * clientOpId روی گوشی ساخته می‌شود و یکتاست؛ ارسال دوباره همان عملیات
 * نتیجه ذخیره‌شده را برمی‌گرداند و دوباره اعمال نمی‌شود.
 */
@Entity
@Table(name = "work_order_sync_operations")
public class WorkOrderSyncOperation {

    public static final String APPLIED = "APPLIED";
    public static final String CONFLICT = "CONFLICT";
    public static final String REJECTED = "REJECTED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_op_id", nullable = false, unique = true, length = 80)
    private String clientOpId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "work_order_id", nullable = false)
    private Long workOrderId;

    @Column(nullable = false, length = 20)
    private String action;

    @Column(nullable = false, length = 20)
    private String outcome;

    @Column(length = 1000)
    private String message;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getClientOpId() { return clientOpId; }
    public void setClientOpId(String clientOpId) { this.clientOpId = clientOpId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getWorkOrderId() { return workOrderId; }
    public void setWorkOrderId(Long workOrderId) { this.workOrderId = workOrderId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
