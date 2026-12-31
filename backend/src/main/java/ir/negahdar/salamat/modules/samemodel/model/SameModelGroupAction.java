package ir.negahdar.salamat.modules.samemodel.model;

import ir.negahdar.salamat.modules.equipment.model.EquipmentCategory;
import ir.negahdar.salamat.modules.equipment.model.Manufacturer;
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
 * سابقه هر اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳): برنامه PM
 * گروهی، دستور کار PM گروهی یا هشدار گروهی. خود گروه از روی سازنده
 * و مدل و دسته دستگاه‌ها ساخته می‌شود و جدول جدا ندارد؛ نام سازنده و
 * دسته و کد دستگاه‌های درگیر اینجا کپی می‌شود تا سابقه حتی بعد از
 * تغییر نام‌ها خوانا بماند. اعلان داخل برنامه و لاگ ایمیل/پیامک
 * هشدار گروهی به همین سطر وصل‌اند.
 */
@Entity
@Table(name = "same_model_group_actions", indexes = {
        @Index(name = "idx_same_model_actions_group",
                columnList = "model, created_at"),
        @Index(name = "idx_same_model_actions_created",
                columnList = "created_at")
})
public class SameModelGroupAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 20)
    private SameModelActionType actionType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manufacturer_id")
    private Manufacturer manufacturer;

    @Column(name = "manufacturer_name", length = 300)
    private String manufacturerName;

    @Column(nullable = false, length = 200)
    private String model;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private EquipmentCategory category;

    @Column(name = "category_name", length = 300)
    private String categoryName;

    /** عنوان هشدار گروهی؛ برای اقدام PM خالی است. */
    @Column(length = 300)
    private String title;

    /** متن هشدار گروهی همان‌طور که فرستاده شد. */
    @Column(columnDefinition = "TEXT")
    private String message;

    /** خلاصه فارسی نتیجه اقدام، مثل «برای ۲ دستگاه ساخته شد، ۱ رد شد». */
    @Column(columnDefinition = "TEXT")
    private String summary;

    /** کد دستگاه‌های درگیر اقدام، جدا شده با «، ». */
    @Column(name = "equipment_codes", columnDefinition = "TEXT")
    private String equipmentCodes;

    @Column(name = "in_app_count", nullable = false)
    private int inAppCount;

    @Column(name = "notice_count", nullable = false)
    private int noticeCount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SameModelActionType getActionType() { return actionType; }
    public void setActionType(SameModelActionType actionType) { this.actionType = actionType; }
    public Manufacturer getManufacturer() { return manufacturer; }
    public void setManufacturer(Manufacturer manufacturer) { this.manufacturer = manufacturer; }
    public String getManufacturerName() { return manufacturerName; }
    public void setManufacturerName(String manufacturerName) { this.manufacturerName = manufacturerName; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public EquipmentCategory getCategory() { return category; }
    public void setCategory(EquipmentCategory category) { this.category = category; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getEquipmentCodes() { return equipmentCodes; }
    public void setEquipmentCodes(String equipmentCodes) { this.equipmentCodes = equipmentCodes; }
    public int getInAppCount() { return inAppCount; }
    public void setInAppCount(int inAppCount) { this.inAppCount = inAppCount; }
    public int getNoticeCount() { return noticeCount; }
    public void setNoticeCount(int noticeCount) { this.noticeCount = noticeCount; }
    public User getActor() { return actor; }
    public void setActor(User actor) { this.actor = actor; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
