package ir.negahdar.salamat.modules.planned.model;

/** وضعیت اجرای یک چک‌لیست PM روی یک دستگاه. */
public enum PmChecklistExecutionStatus {
    IN_PROGRESS,
    COMPLETED,
    /** تمام شده ولی دست‌کم یک مرحله ناموفق یا خارج از محدوده دارد. */
    COMPLETED_WITH_ISSUES
}
