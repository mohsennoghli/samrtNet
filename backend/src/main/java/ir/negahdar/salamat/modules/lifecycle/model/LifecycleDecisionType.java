package ir.negahdar.salamat.modules.lifecycle.model;

/**
 * پیشنهاد خودکار و تصمیم مدیر در گام ۱۵ (تعمیر در برابر تعویض و
 * بازسازی): ادامه تعمیر، بازسازی/اورهال، تعویض با دستگاه تازه، یا
 * اسقاط/خروج از سرویس. پیشنهاد خودکار از روی سن و هزینه و خرابی
 * حساب می‌شود و تصمیم انسانی جدا ثبت می‌شود؛ پیشنهاد جای تصمیم را
 * نمی‌گیرد.
 */
public enum LifecycleDecisionType {
    CONTINUE_REPAIR("ادامه تعمیر"),
    OVERHAUL("بازسازی / اورهال"),
    REPLACE("تعویض"),
    SCRAP("اسقاط / خروج از سرویس");

    private final String labelFa;

    LifecycleDecisionType(String labelFa) {
        this.labelFa = labelFa;
    }

    public String labelFa() {
        return labelFa;
    }
}
