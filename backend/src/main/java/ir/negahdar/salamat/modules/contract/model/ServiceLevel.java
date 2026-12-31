package ir.negahdar.salamat.modules.contract.model;

/** سطح خدمت قرارداد سرویس (گام ۱۰). */
public enum ServiceLevel {
    BASIC("پایه"),
    STANDARD("استاندارد"),
    PREMIUM("ویژه"),
    FULL("کامل");

    private final String label;

    ServiceLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
