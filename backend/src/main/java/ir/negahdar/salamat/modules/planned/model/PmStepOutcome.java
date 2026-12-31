package ir.negahdar.salamat.modules.planned.model;

/** نتیجه ثبت‌شده یک مرحله چک‌لیست PM؛ FAILED و OUT_OF_RANGE هشدار می‌دهند. */
public enum PmStepOutcome {
    PENDING,
    PASSED,
    FAILED,
    IN_RANGE,
    OUT_OF_RANGE,
    RECORDED
}
