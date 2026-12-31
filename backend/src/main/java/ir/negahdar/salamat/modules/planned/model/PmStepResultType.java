package ir.negahdar.salamat.modules.planned.model;

/** نوع نتیجه هر مرحله چک‌لیست PM تصویری (گام ۷). */
public enum PmStepResultType {
    /** انجام شد / نشد */
    PASS_FAIL,
    /** عدد اندازه‌گیری با واحد و محدوده مجاز */
    MEASUREMENT,
    /** متن آزاد (مشاهده تکنسین) */
    TEXT
}
