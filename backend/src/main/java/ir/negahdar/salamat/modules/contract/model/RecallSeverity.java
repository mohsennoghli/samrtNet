package ir.negahdar.salamat.modules.contract.model;

/** شدت خطر فراخوان (گام ۹)؛ رتبه برای مرتب‌سازی و هشدار کارت دستگاه است. */
public enum RecallSeverity {
    LOW("کم", 1),
    MEDIUM("متوسط", 2),
    HIGH("زیاد", 3),
    CRITICAL("بحرانی", 4);

    private final String label;
    private final int rank;

    RecallSeverity(String label, int rank) {
        this.label = label;
        this.rank = rank;
    }

    public String label() {
        return label;
    }

    public int rank() {
        return rank;
    }
}
