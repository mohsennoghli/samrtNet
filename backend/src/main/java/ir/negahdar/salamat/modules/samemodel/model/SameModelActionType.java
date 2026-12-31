package ir.negahdar.salamat.modules.samemodel.model;

/** نوع اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳). */
public enum SameModelActionType {
    PM_PLAN("برنامه PM گروهی"),
    PM_WORK_ORDERS("دستور کار PM گروهی"),
    ALERT("هشدار گروهی");

    private final String label;

    SameModelActionType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
