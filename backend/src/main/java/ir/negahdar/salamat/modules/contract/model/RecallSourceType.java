package ir.negahdar.salamat.modules.contract.model;

/** منبع اطلاعیه فراخوان (گام ۹): سازنده، وزارت بهداشت یا داخلی بیمارستان. */
public enum RecallSourceType {
    MANUFACTURER("سازنده"),
    MINISTRY("وزارت بهداشت"),
    INTERNAL("داخلی بیمارستان");

    private final String label;

    RecallSourceType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
