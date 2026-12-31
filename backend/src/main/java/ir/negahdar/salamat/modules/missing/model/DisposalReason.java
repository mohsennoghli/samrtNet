package ir.negahdar.salamat.modules.missing.model;

/** دلیل اسقاط و حذف دستگاه از دارایی (گام ۱۲). */
public enum DisposalReason {
    END_OF_LIFE("پایان عمر مفید"),
    BEYOND_REPAIR("تعمیرناپذیر / هزینه تعمیر بیش از ارزش دستگاه"),
    LOST_UTL("پیدا نشد — UTL پس از جستجوی کامل"),
    OBSOLETE("منسوخ و جایگزین‌شده با دستگاه تازه"),
    UNSAFE("ناایمن برای بیمار و کاربر"),
    OTHER("سایر");

    private final String label;

    DisposalReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
