package ir.negahdar.salamat.modules.missing.model;

/** وضعیت درخواست اسقاط دستگاه (گام ۱۲): درخواست، تأیید یا رد. */
public enum DisposalState {
    PENDING("در انتظار تأیید اسقاط"),
    APPROVED("اسقاط تأیید و از دارایی حذف شد"),
    REJECTED("درخواست اسقاط رد شد");

    private final String label;

    DisposalState(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
