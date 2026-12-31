package ir.negahdar.salamat.modules.inventory.model;

/** وضعیت سفارش خرید قطعه (گام ۱۴). */
public enum PartOrderStatus {
    /** ثبت‌شده در سامانه، هنوز به تأمین‌کننده سفارش داده نشده است. */
    REGISTERED("ثبت‌شده"),
    /** به تأمین‌کننده سفارش داده شده و منتظر تحویل است. */
    ORDERED("سفارش‌شده"),
    /** بخشی از سفارش تحویل گرفته شده است. */
    PARTIAL("تحویل جزئی"),
    /** همه سفارش تحویل گرفته شده است. */
    FULFILLED("تحویل کامل"),
    /** سفارش لغو شده است؛ تحویل‌های قبلی در موجودی می‌ماند. */
    CANCELLED("لغو شده");

    private final String label;

    PartOrderStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** سفارش باز است و تحویل یا لغو روی آن ممکن است. */
    public boolean isOpen() {
        return this == REGISTERED || this == ORDERED || this == PARTIAL;
    }
}
