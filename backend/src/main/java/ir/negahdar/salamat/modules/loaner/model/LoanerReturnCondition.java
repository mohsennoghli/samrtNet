package ir.negahdar.salamat.modules.loaner.model;

/** وضعیت سلامت دستگاه جایگزین هنگام برگشت به استخر (گام ۱۱). */
public enum LoanerReturnCondition {
    HEALTHY("سالم"),
    NEEDS_CLEANING("نیاز به نظافت و ضدعفونی"),
    DAMAGED("آسیب‌دیده"),
    FAULTY("خراب، نیاز به تعمیر"),
    MISSING_ACCESSORY("کسری متعلقات");

    private final String label;

    LoanerReturnCondition(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
