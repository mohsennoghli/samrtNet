package ir.negahdar.salamat.modules.assistant.service;

/**
 * نتیجه تفسیر یک جمله فارسی چت: فقط intent و موجودیت‌ها.
 *
 * <p>این رکورد را یا ai-service پایتون برمی‌گرداند یا مفسر قانون‌محور
 * داخلی جاوا (وقتی پایتون خاموش است). اجرا همیشه در جاوا و با
 * سرویس‌های موجود انجام می‌شود تا موجودیت‌ها با داده واقعی اعتبارسنجی
 * شوند و هیچ داده‌ای جعل نشود.</p>
 */
public record ParsedCommand(
        String intent,
        String equipmentQuery,
        String workOrderNo,
        String targetStatus,
        String description,
        Double laborHours,
        String normalizedText
) {
    public boolean isKnown() {
        return intent != null && !"UNKNOWN".equals(intent);
    }

    public static ParsedCommand unknown(String normalizedText) {
        return new ParsedCommand("UNKNOWN", null, null, null, null, null, normalizedText);
    }
}
