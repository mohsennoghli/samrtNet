package ir.negahdar.salamat.modules.loaner.model;

/** دلیل جابه‌جایی دستگاه بین بخش‌ها (گام ۱۱). */
public enum TransferReason {
    NEED_IN_WARD("نیاز بخش"),
    REPAIR("تعمیر"),
    PM("سرویس دوره‌ای (PM)"),
    LOANER_DELIVERY("تحویل دستگاه جایگزین"),
    LOANER_RETURN("برگشت دستگاه جایگزین"),
    RELOCATION("تغییر استقرار دائمی"),
    OTHER("سایر");

    private final String label;

    TransferReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
