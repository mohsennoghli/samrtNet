package ir.negahdar.salamat.modules.contract.model;

/** وضعیت کلی فراخوان (گام ۹): تا وقتی باز است هشدار روی دستگاه‌های مشمول می‌ماند. */
public enum RecallStatus {
    OPEN("باز"),
    CLOSED("بسته‌شده");

    private final String label;

    RecallStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
