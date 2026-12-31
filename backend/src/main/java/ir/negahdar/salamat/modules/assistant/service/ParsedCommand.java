package ir.negahdar.salamat.modules.assistant.service;

/**
 * نتیجه تفسیر یک جمله فارسی چت: فقط intent و موجودیت‌ها.
 *
 * <p>این رکورد را یا ai-service پایتون برمی‌گرداند یا مفسر قانون‌محور
 * داخلی جاوا (وقتی پایتون خاموش است). اجرا همیشه در جاوا و با
 * سرویس‌های موجود انجام می‌شود تا موجودیت‌ها با داده واقعی اعتبارسنجی
 * شوند و هیچ داده‌ای جعل نشود. رمز عبور هرگز در این قرارداد نیست؛
 * اگر کاربر در چت رمز بفرستد، فرمان رد می‌شود.</p>
 *
 * <p>فیلدهای گام ۱۸: ساخت دستگاه (equipmentName/categoryQuery/
 * locationQuery/manufacturerQuery/model/serialNo)، ساخت کاربر
 * (fullName/username/roleQuery/department/mobile/email)، تخصیص و
 * ارجاع (personQuery)، اولویت/شدت (priority/severity)، ویرایش رکورد
 * (editField/editValue) و ارجاع «همون رو» (reference).</p>
 */
public record ParsedCommand(
        String intent,
        String equipmentQuery,
        String workOrderNo,
        String repairRequestNo,
        String targetStatus,
        String description,
        Double laborHours,
        String normalizedText,
        String equipmentName,
        String categoryQuery,
        String locationQuery,
        String manufacturerQuery,
        String model,
        String serialNo,
        String fullName,
        String username,
        String roleQuery,
        String department,
        String mobile,
        String email,
        String personQuery,
        String priority,
        String severity,
        String editField,
        String editValue,
        Boolean reference
) {
    public boolean isKnown() {
        return intent != null && !"UNKNOWN".equals(intent);
    }

    public boolean isReference() {
        return Boolean.TRUE.equals(reference);
    }

    public static ParsedCommand unknown(String normalizedText) {
        return builder("UNKNOWN", normalizedText).build();
    }

    public static Builder builder(String intent, String normalizedText) {
        return new Builder(intent, normalizedText);
    }

    /** سازنده خوانا برای مفسر قانون‌محور جاوا. */
    public static final class Builder {
        private final String intent;
        private final String normalizedText;
        private String equipmentQuery;
        private String workOrderNo;
        private String repairRequestNo;
        private String targetStatus;
        private String description;
        private Double laborHours;
        private String equipmentName;
        private String categoryQuery;
        private String locationQuery;
        private String manufacturerQuery;
        private String model;
        private String serialNo;
        private String fullName;
        private String username;
        private String roleQuery;
        private String department;
        private String mobile;
        private String email;
        private String personQuery;
        private String priority;
        private String severity;
        private String editField;
        private String editValue;
        private Boolean reference;

        private Builder(String intent, String normalizedText) {
            this.intent = intent;
            this.normalizedText = normalizedText;
        }

        public Builder equipmentQuery(String v) { this.equipmentQuery = v; return this; }
        public Builder workOrderNo(String v) { this.workOrderNo = v; return this; }
        public Builder repairRequestNo(String v) { this.repairRequestNo = v; return this; }
        public Builder targetStatus(String v) { this.targetStatus = v; return this; }
        public Builder description(String v) { this.description = v; return this; }
        public Builder laborHours(Double v) { this.laborHours = v; return this; }
        public Builder equipmentName(String v) { this.equipmentName = v; return this; }
        public Builder categoryQuery(String v) { this.categoryQuery = v; return this; }
        public Builder locationQuery(String v) { this.locationQuery = v; return this; }
        public Builder manufacturerQuery(String v) { this.manufacturerQuery = v; return this; }
        public Builder model(String v) { this.model = v; return this; }
        public Builder serialNo(String v) { this.serialNo = v; return this; }
        public Builder fullName(String v) { this.fullName = v; return this; }
        public Builder username(String v) { this.username = v; return this; }
        public Builder roleQuery(String v) { this.roleQuery = v; return this; }
        public Builder department(String v) { this.department = v; return this; }
        public Builder mobile(String v) { this.mobile = v; return this; }
        public Builder email(String v) { this.email = v; return this; }
        public Builder personQuery(String v) { this.personQuery = v; return this; }
        public Builder priority(String v) { this.priority = v; return this; }
        public Builder severity(String v) { this.severity = v; return this; }
        public Builder editField(String v) { this.editField = v; return this; }
        public Builder editValue(String v) { this.editValue = v; return this; }
        public Builder reference(Boolean v) { this.reference = v; return this; }

        public ParsedCommand build() {
            return new ParsedCommand(intent, equipmentQuery, workOrderNo,
                    repairRequestNo, targetStatus, description, laborHours,
                    normalizedText, equipmentName, categoryQuery, locationQuery,
                    manufacturerQuery, model, serialNo, fullName, username,
                    roleQuery, department, mobile, email, personQuery,
                    priority, severity, editField, editValue, reference);
        }
    }
}
