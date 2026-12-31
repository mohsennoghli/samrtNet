package ir.negahdar.salamat.modules.contract.model;

/** نوع رویداد سابقه قرارداد سرویس (گام ۱۰). */
public enum ContractHistoryAction {
    CREATED("ثبت قرارداد"),
    UPDATED("ویرایش قرارداد"),
    RENEWED("تمدید شد"),
    RENEWED_FROM("تمدید قرارداد قبلی"),
    TERMINATED("فسخ قرارداد"),
    REACTIVATED("فعال‌سازی دوباره");

    private final String label;

    ContractHistoryAction(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
