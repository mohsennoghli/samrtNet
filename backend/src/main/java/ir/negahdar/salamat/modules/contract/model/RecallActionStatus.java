package ir.negahdar.salamat.modules.contract.model;

/**
 * وضعیت اقدام روی هر دستگاه مشمول فراخوان (گام ۹):
 * شناسایی‌شده ← خارج از سرویس ← اصلاح‌شده ← برگشت به سرویس.
 * اصلاح بدون خروج از سرویس (مثلاً به‌روزرسانی نرم‌افزار) هم ممکن است.
 * مقادیر قدیمی PENDING/REVIEWED/FIXED/RETIRED در مایگریشن گام ۹ به
 * همین چهار وضعیت نگاشت شده‌اند.
 */
public enum RecallActionStatus {
    IDENTIFIED("شناسایی‌شده"),
    OUT_OF_SERVICE("خارج از سرویس"),
    CORRECTED("اصلاح‌شده"),
    RETURNED_TO_SERVICE("برگشت به سرویس");

    private final String label;

    RecallActionStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** اقدام تمام شده است (اصلاح شده یا به سرویس برگشته)؛ برای بستن فراخوان. */
    public boolean isDone() {
        return this == CORRECTED || this == RETURNED_TO_SERVICE;
    }
}
