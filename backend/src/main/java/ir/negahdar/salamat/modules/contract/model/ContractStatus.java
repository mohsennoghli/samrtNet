package ir.negahdar.salamat.modules.contract.model;

/**
 * وضعیت قرارداد سرویس (گام ۱۰): فعال (حتی اگر تاریخ پایانش گذشته باشد
 * تا تمدید یا فسخ شود، «معوق» حساب می‌شود)، فسخ‌شده و تمدیدشده
 * (قرارداد تازه‌ای جای آن را گرفته است).
 */
public enum ContractStatus {
    ACTIVE("فعال"),
    TERMINATED("فسخ‌شده"),
    RENEWED("تمدیدشده");

    private final String label;

    ContractStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
