package ir.negahdar.salamat.modules.inventory.model;

/** نوع حرکت انبار (گام ۱۴). */
public enum InventoryTransactionType {
    /** ورود خرید (مستقیم یا تحویل سفارش خرید). */
    PURCHASE("ورود خرید"),
    /** خروج مصرف روی دستور کار. */
    CONSUME("مصرف روی دستور کار"),
    /** برگشت قطعه مصرف‌نشده از دستور کار به انبار. */
    RETURN("برگشت به انبار"),
    /** تعدیل موجودی انبارگردانی با دلیل الزامی. */
    ADJUST("تعدیل موجودی");

    private final String label;

    InventoryTransactionType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
