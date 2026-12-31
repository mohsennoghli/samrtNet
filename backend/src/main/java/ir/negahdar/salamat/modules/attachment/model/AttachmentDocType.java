package ir.negahdar.salamat.modules.attachment.model;

/** نوع سند/عکس پیوست؛ برچسب فارسی در فرانت‌اند نمایش داده می‌شود. */
public enum AttachmentDocType {
    EQUIPMENT_PHOTO,
    WORK_PHOTO,
    BEFORE_PHOTO,
    AFTER_PHOTO,
    MANUAL,
    WARRANTY,
    INVOICE,
    MINUTES,
    CERTIFICATE,
    SERVICE_REPORT,
    CONTRACT,
    /** عکس راهنمای مرحله چک‌لیست PM (گام ۷) */
    PM_GUIDE_PHOTO,
    /** عکس نتیجه مرحله چک‌لیست PM که تکنسین هنگام اجرا می‌گیرد (گام ۷) */
    PM_RESULT_PHOTO,
    OTHER
}
