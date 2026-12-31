package ir.negahdar.salamat.modules.missing.model;

/** روش هر تلاش جستجوی دستگاه پیدا‌نشده (گام ۱۲). */
public enum SearchMethod {
    WARD_CHECK("بازدید حضوری بخش‌ها"),
    STAFF_ASK("پرس‌وجو از کارکنان بخش"),
    PHONE_CALL("تماس تلفنی با بخش‌ها"),
    INVENTORY_CHECK("بررسی انبار و استخر جایگزین"),
    SYSTEM_CHECK("بررسی سوابق جابه‌جایی و دستور کار"),
    CCTV_CHECK("بررسی دوربین‌های مداربسته"),
    OTHER("سایر");

    private final String label;

    SearchMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
