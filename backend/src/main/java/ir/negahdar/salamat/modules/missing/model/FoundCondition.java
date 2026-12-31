package ir.negahdar.salamat.modules.missing.model;

/**
 * وضعیت سلامت دستگاه هنگام پیدا شدن (گام ۱۲): فقط دستگاه سالم به
 * سرویس برمی‌گردد؛ بقیه خارج از سرویس و در تعمیر می‌مانند تا
 * بررسی و تعمیرشان تمام شود.
 */
public enum FoundCondition {
    HEALTHY("سالم — برگشت به سرویس"),
    NEEDS_CHECK("نیاز به بررسی و تست قبل از سرویس"),
    DAMAGED("آسیب‌دیده"),
    FAULTY("خراب، نیاز به تعمیر"),
    MISSING_ACCESSORY("کسری متعلقات");

    private final String label;

    FoundCondition(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
