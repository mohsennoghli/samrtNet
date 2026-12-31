package ir.negahdar.salamat.modules.planned.model;

/**
 * کلاس خطر خود دستگاه پزشکی (رده‌بندی مقرراتی I / IIa / IIb / III):
 * کلاس I کم‌خطرترین و کلاس III پرخطرترین (حیاتی/کاشتنی) است.
 * سقف فاصله PM هر کلاس یعنی فاصله سرویس دوره‌ای، هر قدر هم امتیاز AEM
 * پایین باشد، از این سقف بیشتر پیشنهاد نمی‌شود.
 */
public enum DeviceRiskClass {
    CLASS_I("کلاس I", 365),
    CLASS_IIA("کلاس IIa", 365),
    CLASS_IIB("کلاس IIb", 180),
    CLASS_III("کلاس III", 90);

    private final String labelFa;
    private final int maxPmIntervalDays;

    DeviceRiskClass(String labelFa, int maxPmIntervalDays) {
        this.labelFa = labelFa;
        this.maxPmIntervalDays = maxPmIntervalDays;
    }

    public String labelFa() {
        return labelFa;
    }

    /** سقف فاصله PM بر حسب روز برای این کلاس خطر */
    public int maxPmIntervalDays() {
        return maxPmIntervalDays;
    }

    /** دستگاه پرخطر از نظر کلاس: IIb و III */
    public boolean isHighClass() {
        return this == CLASS_IIB || this == CLASS_III;
    }
}
