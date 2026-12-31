package ir.negahdar.salamat.modules.unplanned.model;

public enum WorkOrderStatus {
    NEW, ASSIGNED, IN_PROGRESS, WAITING_PART, WAITING_DECISION,
    /** انجام‌شده، در انتظار تأیید تحویل بخش درخواست‌کننده (گام ۶) */
    DONE,
    /** بخش تحویل را رد کرده و کار برای اصلاح برگشته است (گام ۶) */
    RETURNED,
    /** بسته‌شده؛ اگر از مسیر تأیید بخش آمده باشد «بسته‌شده با تأیید» است */
    CLOSED
}
