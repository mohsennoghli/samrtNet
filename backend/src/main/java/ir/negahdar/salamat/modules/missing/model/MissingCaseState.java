package ir.negahdar.salamat.modules.missing.model;

/** وضعیت پرونده «دستگاه پیدا نشد» (گام ۱۲). */
public enum MissingCaseState {
    SEARCHING("در حال جستجو"),
    FOUND("پیدا شد"),
    UTL("UTL — پیدا نشد (Unable To Locate)"),
    SCRAPPED("اسقاط‌شده از دارایی");

    private final String label;

    MissingCaseState(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** پرونده باز یعنی دستگاه هنوز پیدا نشده است (جستجو یا UTL). */
    public boolean isOpen() {
        return this == SEARCHING || this == UTL;
    }
}
