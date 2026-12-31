package ir.negahdar.salamat.modules.equipment.model;

/**
 * وضعیت دستگاه. «پیدا نشد» (MISSING) و UTL یعنی Unable To Locate
 * (UNABLE_TO_LOCATE) فقط از گردش کار پیدا نشد/UTL گام ۱۲ می‌آیند و
 * «اسقاط‌شده» فقط با تأیید درخواست اسقاط؛ از فرم ویرایش دستی
 * گذاشته نمی‌شوند تا سابقه گردش کارشان گم نشود.
 */
public enum EquipmentStatus {
    ACTIVE("فعال"),
    IN_REPAIR("در حال تعمیر"),
    STOPPED("متوقف"),
    RESERVED("رزرو شده"),
    MISSING("پیدا نشد"),
    UNABLE_TO_LOCATE("UTL — پیدا نشد (Unable To Locate)"),
    SCRAPPED("اسقاط شده");

    private final String label;

    EquipmentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
