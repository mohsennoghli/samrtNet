package ir.negahdar.salamat.modules.unplanned.model;

/** تصمیم بخش درخواست‌کننده درباره تحویل کار انجام‌شده (گام ۶). */
public enum AcceptanceDecision {
    /** تأیید تحویل؛ دستور کار بسته می‌شود. */
    APPROVED,
    /** رد تحویل با دلیل؛ دستور کار برای اصلاح برمی‌گردد. */
    REJECTED
}
