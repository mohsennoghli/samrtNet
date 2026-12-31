package ir.negahdar.salamat.modules.prediction.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * تنظیمات پیش‌بینی خرابی (گام ۱۹): آستانه سطح‌های خطر و هشدار
 * هم‌مدل‌ها. تک‌سطری است و فقط سرپرست نت/مدیر ویرایشش می‌کنند.
 */
@Entity
@Table(name = "prediction_settings")
public class PredictionSettings {

    public static final Long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    /** امتیاز از این به بالا «بحرانی» است. */
    @Column(name = "critical_threshold", nullable = false)
    private int criticalThreshold = 75;

    /** امتیاز از این به بالا «بالا» است. */
    @Column(name = "high_threshold", nullable = false)
    private int highThreshold = 55;

    /** امتیاز از این به بالا «متوسط» است؛ پایین‌تر «کم». */
    @Column(name = "medium_threshold", nullable = false)
    private int mediumThreshold = 35;

    /** هشدار هم‌مدل‌ها فعال است یا نه. */
    @Column(name = "alerts_enabled", nullable = false)
    private boolean alertsEnabled = true;

    /** چند خرابی گروه هم‌مدل در بازه، الگوی خرابی حساب می‌شود. */
    @Column(name = "same_model_failure_threshold", nullable = false)
    private int sameModelFailureThreshold = 3;

    /** بازه بررسی الگوی خرابی هم‌مدل‌ها به روز. */
    @Column(name = "same_model_window_days", nullable = false)
    private int sameModelWindowDays = 90;

    /** فاصله دو هشدار هم‌نوع برای یک گروه/دستگاه به روز (ضدتکرار). */
    @Column(name = "alert_cooldown_days", nullable = false)
    private int alertCooldownDays = 14;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public int getCriticalThreshold() { return criticalThreshold; }
    public void setCriticalThreshold(int v) { this.criticalThreshold = v; }
    public int getHighThreshold() { return highThreshold; }
    public void setHighThreshold(int v) { this.highThreshold = v; }
    public int getMediumThreshold() { return mediumThreshold; }
    public void setMediumThreshold(int v) { this.mediumThreshold = v; }
    public boolean isAlertsEnabled() { return alertsEnabled; }
    public void setAlertsEnabled(boolean v) { this.alertsEnabled = v; }
    public int getSameModelFailureThreshold() {
        return sameModelFailureThreshold;
    }
    public void setSameModelFailureThreshold(int v) {
        this.sameModelFailureThreshold = v;
    }
    public int getSameModelWindowDays() { return sameModelWindowDays; }
    public void setSameModelWindowDays(int v) {
        this.sameModelWindowDays = v;
    }
    public int getAlertCooldownDays() { return alertCooldownDays; }
    public void setAlertCooldownDays(int v) { this.alertCooldownDays = v; }
}
