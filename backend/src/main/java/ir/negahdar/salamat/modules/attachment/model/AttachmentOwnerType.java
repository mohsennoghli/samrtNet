package ir.negahdar.salamat.modules.attachment.model;

/**
 * مالک پیوست: دستگاه، دستور کار، مرحله قالب چک‌لیست PM (عکس راهنما) یا
 * نتیجه مرحله در اجرای چک‌لیست PM (عکس نتیجه تکنسین) — گام ۷.
 */
public enum AttachmentOwnerType {
    EQUIPMENT,
    WORK_ORDER,
    PM_TEMPLATE_STEP,
    PM_EXECUTION_STEP
}
