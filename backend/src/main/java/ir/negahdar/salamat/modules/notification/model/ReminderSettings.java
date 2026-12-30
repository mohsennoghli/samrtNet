package ir.negahdar.salamat.modules.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

/**
 * تنظیمات یادآوری سررسید برنامه‌های نت برنامه‌ای — همیشه یک سطر (id=1).
 * قالب پیام می‌تواند این متغیرها را داشته باشد:
 * {equipment} نام تجهیز، {code} کد تجهیز، {location} بخش/مکان،
 * {dueDate} تاریخ سررسید شمسی، {daysLeft} روزهای مانده (منفی یعنی عقب‌افتاده)،
 * {responsible} نام مسئول تجهیز.
 */
@Entity
@Table(name = "reminder_settings")
public class ReminderSettings {

    public static final Long SINGLETON_ID = 1L;

    public static final String DEFAULT_TEMPLATE =
            "یادآوری نت: سرویس دوره‌ای «{equipment}» ({code}) در {location} "
                    + "در تاریخ {dueDate} سررسید می‌شود ({daysLeft} روز مانده). "
                    + "مسئول: {responsible}. سامانه نگهدار سلامت";

    @Id
    private Long id = SINGLETON_ID;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReminderChannel channel = ReminderChannel.BOTH;

    /** روزهای قبل از سررسید، جدا شده با کاما؛ مثل «30,7,1,0» (۰ یعنی روز سررسید). */
    @Column(name = "days_before", nullable = false, length = 200)
    private String daysBefore = "30,7,1,0";

    /** ساعت ارسال روزانه؛ زمان‌بند هر ساعت بررسی می‌کند و در این ساعت ارسال می‌کند. */
    @Column(name = "send_time", nullable = false)
    private LocalTime sendTime = LocalTime.of(8, 0);

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_mode", nullable = false, length = 20)
    private RecipientMode recipientMode = RecipientMode.BOTH;

    /**
     * تکرار یادآوری برنامه عقب‌افتاده: هر چند روز یک بار.
     * ۱ یعنی هر روز، ۰ یعنی یادآوری عقب‌افتاده خاموش است.
     */
    @Column(name = "overdue_repeat_days", nullable = false)
    private int overdueRepeatDays = 1;

    @Column(name = "message_template", nullable = false, columnDefinition = "TEXT")
    private String messageTemplate = DEFAULT_TEMPLATE;

    /**
     * حالت تست: پیام ساخته و در لاگ ثبت می‌شود ولی ارسال واقعی انجام نمی‌شود.
     * پیش‌فرض روشن است تا در دمو پیام واقعی نرود؛ مدیر بعد از تنظیم
     * SMTP/پنل پیامک آن را خاموش می‌کند.
     */
    @Column(name = "dry_run", nullable = false)
    private boolean dryRun = true;

    public List<Integer> daysBeforeList() {
        if (daysBefore == null || daysBefore.isBlank()) {
            return List.of();
        }
        return Arrays.stream(daysBefore.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::valueOf)
                .distinct()
                .sorted((a, b) -> Integer.compare(b, a))
                .toList();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public ReminderChannel getChannel() { return channel; }
    public void setChannel(ReminderChannel channel) { this.channel = channel; }
    public String getDaysBefore() { return daysBefore; }
    public void setDaysBefore(String daysBefore) { this.daysBefore = daysBefore; }
    public LocalTime getSendTime() { return sendTime; }
    public void setSendTime(LocalTime sendTime) { this.sendTime = sendTime; }
    public RecipientMode getRecipientMode() { return recipientMode; }
    public void setRecipientMode(RecipientMode recipientMode) { this.recipientMode = recipientMode; }
    public int getOverdueRepeatDays() { return overdueRepeatDays; }
    public void setOverdueRepeatDays(int overdueRepeatDays) { this.overdueRepeatDays = overdueRepeatDays; }
    public String getMessageTemplate() { return messageTemplate; }
    public void setMessageTemplate(String messageTemplate) { this.messageTemplate = messageTemplate; }
    public boolean isDryRun() { return dryRun; }
    public void setDryRun(boolean dryRun) { this.dryRun = dryRun; }
}
