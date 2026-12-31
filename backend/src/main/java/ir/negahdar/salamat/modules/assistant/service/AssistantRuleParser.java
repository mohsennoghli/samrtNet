package ir.negahdar.salamat.modules.assistant.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * مفسر قانون‌محور فارسی چت در جاوا؛ جایگزین ai-service پایتون وقتی
 * خاموش است و دقیقاً همان گرامر app/assistant/command_parser.py را دارد: فقط
 * intent و موجودیت‌ها، بدون اجرا و بدون دسترسی به دیتابیس. اجرا و
 * اعتبارسنجی با داده واقعی همیشه در جاوا انجام می‌شود.
 *
 * <p>گام ۱۸: ساخت دستگاه/کاربر، تخصیص، تبدیل/رد درخواست با شماره،
 * ویرایش رکورد، تأیید/لغو اقدام در انتظار و ارجاع «همون رو». رمز
 * عبور هرگز استخراج نمی‌شود.</p>
 */
@Component
public class AssistantRuleParser {

    private static final Pattern WO_PATTERN =
            Pattern.compile("(?i)\\bWO\\s*-?\\s*(\\d{1,6})\\b");
    private static final Pattern WO_NUMBER_PATTERN =
            Pattern.compile("(?:دستور کار|حکم کار)\\s*(?:شماره\\s*)?(\\d{1,6})");
    private static final Pattern REQ_PATTERN =
            Pattern.compile("(?i)\\bREQ\\s*-?\\s*(\\d{1,6})\\b");
    private static final Pattern REQ_NUMBER_PATTERN =
            Pattern.compile("درخواست\\s*(?:تعمیر\\s*)?(?:شماره\\s*)(\\d{1,6})");
    private static final Pattern REQ_BARE_PATTERN =
            Pattern.compile("درخواست\\s+(\\d{1,6})\\b");
    private static final Pattern EQUIPMENT_CODE_PATTERN =
            Pattern.compile("(?i)\\b(?!WO-|REQ-)([A-Z]{2,4}-\\d{3,6})\\b");
    private static final Pattern LABOR_HOURS_PATTERN =
            Pattern.compile("(\\d+(?:[./]\\d+)?)\\s*ساعت");
    private static final Pattern MOBILE_PATTERN =
            Pattern.compile("(?<!\\d)(09\\d{9})(?!\\d)");
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private static final String[] CREATE_VERBS = {
            "بزن", "بساز", "ثبت", "ایجاد", "صادر", "باز کن", "اضافه کن"};

    private static final String[][] STATUS_PHRASES = {
            {"WAITING_PART", "در انتظار قطعه", "انتظار قطعه"},
            {"WAITING_DECISION", "در انتظار تصمیم", "انتظار تصمیم"},
            {"IN_PROGRESS", "شروع کن", "شروعش کن", "آغاز کن", "در حال انجام"},
            {"DONE", "انجام شده", "انجام‌شده", "تکمیل کن", "تکمیلش کن", "تمامش کن"},
            {"CLOSED", "ببند", "بسته کن", "ببندش"}};
    private static final String[][] PRIORITY_PHRASES = {
            {"URGENT", "فوری", "بحرانی", "اضطراری"},
            {"HIGH", "بالا", "زیاد"},
            {"MEDIUM", "متوسط", "معمولی", "عادی"},
            {"LOW", "پایین", "کم"}};
    private static final String[][] SEVERITY_PHRASES = {
            {"FULL_STOP", "توقف کامل", "کاملا متوقف", "بحرانی", "از کار افتاده"},
            {"DEGRADED", "افت عملکرد", "کاهش عملکرد", "خرابی جزئی", "جزئی"},
            {"TOLERABLE", "قابل تحمل", "خفیف", "کم اهمیت"}};
    private static final String[][] EQ_STATUS_PHRASES = {
            {"MISSING", "پیدا نشد", "گم شده"},
            {"UNABLE_TO_LOCATE", "utl"},
            {"SCRAPPED", "اسقاط"},
            {"IN_REPAIR", "در حال تعمیر", "در تعمیر", "تعمیر"},
            {"STOPPED", "متوقف", "خارج از سرویس", "از سرویس خارج"},
            {"RESERVED", "رزرو شده", "رزرو"},
            {"ACTIVE", "فعال", "در سرویس"}};
    private static final String[] ROLE_PHRASES = {
            "مدیر بیمارستان", "سرپرست نت", "مدیر سیستم", "درخواست کننده",
            "تکنسین", "سرپرست", "پرستار"};

    /** برچسب فیلدها؛ ترتیب از بلند به کوتاه (نام کاربری قبل از نام). */
    private static final String[][] FIELD_LABELS = {
            {"username", "نام کاربری"},
            {"fullName", "نام و نام خانوادگی", "نام کامل"},
            {"serialNo", "شماره سریال", "سریالش", "سریال"},
            {"categoryQuery", "دسته بندی", "دسته اش", "دسته"},
            {"manufacturerQuery", "سازنده اش", "سازنده", "برند"},
            {"locationQuery", "محل استقرار", "محلش", "محل", "مکانش", "مکان"},
            {"department", "بخشش", "دپارتمان"},
            {"mobile", "شماره موبایل", "شماره تماس", "موبایلش", "موبایل", "تلفنش", "تلفن"},
            {"email", "ایمیلش", "ایمیل", "پست الکترونیک"},
            {"roleQuery", "نقشش", "نقش"},
            {"model", "مدلش", "مدل"},
            {"equipmentName", "نام دستگاه", "اسم دستگاه", "نامش", "اسمش"},
            {"personQuery", "مسئولش", "مسئول"},
            {"description", "دلیل رد", "دلیلش", "دلیل", "شرحش", "شرح"}};

    private static final String[] QUERY_STOP_PHRASES = {
            "درخواست تعمیر", "دستور کار", "حکم کار", "اطلاعات", "پیدا کن",
            "جستجو کن", "جستجو", "نشان بده", "نشون بده", "نمایش بده",
            "ثبت کن", "ایجاد کن", "صادر کن", "باز کن", "بساز", "بزن",
            "بگو", "بده", "لطفاً", "لطفا", "برای", "واسه", "برا",
            "براش", "برایش", "واسش", "رو", "را", "یک", "یه"};

    /** نگهدارنده موقت فیلدهای استخراج‌شده هنگام تفسیر یک پیام. */
    private static final class Fields {
        String equipmentQuery;
        String workOrderNo;
        String repairRequestNo;
        String targetStatus;
        String description;
        Double laborHours;
        String equipmentName;
        String categoryQuery;
        String locationQuery;
        String manufacturerQuery;
        String model;
        String serialNo;
        String fullName;
        String username;
        String roleQuery;
        String department;
        String mobile;
        String email;
        String personQuery;
        String priority;
        String severity;
        String editField;
        String editValue;
        boolean reference;

        ParsedCommand build(String intent, String text) {
            return ParsedCommand.builder(intent, text)
                    .equipmentQuery(equipmentQuery)
                    .workOrderNo(workOrderNo)
                    .repairRequestNo(repairRequestNo)
                    .targetStatus(targetStatus)
                    .description(description)
                    .laborHours(laborHours)
                    .equipmentName(equipmentName)
                    .categoryQuery(categoryQuery)
                    .locationQuery(locationQuery)
                    .manufacturerQuery(manufacturerQuery)
                    .model(model)
                    .serialNo(serialNo)
                    .fullName(fullName)
                    .username(username)
                    .roleQuery(roleQuery)
                    .department(department)
                    .mobile(mobile)
                    .email(email)
                    .personQuery(personQuery)
                    .priority(priority)
                    .severity(severity)
                    .editField(editField)
                    .editValue(editValue)
                    .reference(reference)
                    .build();
        }
    }

    public ParsedCommand parse(String rawMessage) {
        String raw = rawMessage == null ? "" : rawMessage.trim();
        String text = normalize(raw);
        Fields f = new Fields();
        if (text.isEmpty()) {
            return f.build("GREETING", text);
        }
        if (containsPassword(text)) {
            return ParsedCommand.builder("UNSUPPORTED_PASSWORD",
                    "فرمان دارای رمز (حذف شد)").build();
        }
        f.workOrderNo = extractWorkOrderNo(text);
        f.repairRequestNo = extractRequestNo(text);
        f.laborHours = extractLaborHours(text);
        f.reference = isReference(text);
        extractFields(text, f);
        f.priority = extractPriority(text);
        f.severity = extractSeverity(text);

        if (containsAny(text, "حذف کن", "پاک کن", "حذفش کن", "پاکش کن")) {
            return f.build("UNSUPPORTED_DELETE", text);
        }
        if (isConfirm(text)) {
            return f.build("CONFIRM_PENDING", text);
        }
        if (isCancel(text)) {
            return f.build("CANCEL_PENDING", text);
        }
        if (containsAny(text, "راهنما", "کمک", "چه کار", "چیکار", "چی کار", "چه کاری")) {
            return f.build("HELP", text);
        }
        if ((text.contains("سلام") || text.contains("درود")) && text.length() < 12) {
            return f.build("GREETING", text);
        }

        if (containsAny(text, "دستگاه", "تجهیز")
                && containsAny(text, "جدید", "بساز", "ثبت کن", "ایجاد کن", "اضافه کن")
                && !text.contains("دستور کار") && !text.contains("درخواست")) {
            if (f.equipmentName == null) {
                f.equipmentName = labeledValue(text, "نام");
                if (f.equipmentName == null) {
                    f.equipmentName = nameAfterNewEquipment(text);
                }
            }
            if (f.locationQuery == null) {
                f.locationQuery = labeledValue(text, "بخش");
            }
            return f.build("CREATE_EQUIPMENT", text);
        }

        if (text.contains("کاربر")
                && containsAny(text, "جدید", "بساز", "ثبت کن", "ایجاد کن", "اضافه کن")) {
            if (f.fullName == null) {
                f.fullName = labeledValue(text, "نامش", "نام");
            }
            if (f.department == null) {
                f.department = labeledValue(text, "بخش");
            }
            if (f.roleQuery == null) {
                f.roleQuery = extractRole(text);
            }
            return f.build("CREATE_USER", text);
        }

        if (text.contains("تبدیل")
                && (f.repairRequestNo != null || text.contains("درخواست") || f.reference)) {
            String person = extractPerson(text);
            if (person != null) {
                f.personQuery = person;
            }
            return f.build("CONVERT_REPAIR_REQUEST", text);
        }

        if (containsAny(text, "رد کن", "ردش کن", "رد کنید")
                && (f.repairRequestNo != null || text.contains("درخواست"))
                && f.workOrderNo == null) {
            if (f.description == null) {
                f.description = reasonAfterComma(raw);
            }
            return f.build("REJECT_REPAIR_REQUEST", text);
        }

        if (text.contains("در حال بررسی")
                && (f.repairRequestNo != null || text.contains("درخواست"))) {
            f.editField = "STATUS";
            f.editValue = "TRIAGE";
            return f.build("EDIT_REPAIR_REQUEST", text);
        }

        String person = extractPerson(text);
        if (containsAny(text, "تخصیص", "ارجاع")
                && (f.workOrderNo != null || text.contains("دستور کار")
                        || text.contains("حکم کار") || f.reference)) {
            if (person != null) {
                f.personQuery = person;
            }
            return f.build("ASSIGN_WORK_ORDER", text);
        }
        if (person != null && containsAny(text, "مسئول", "تکنسین")
                && (f.workOrderNo != null || text.contains("دستور کار"))
                && containsAny(text, "کن", "بشه", "شود")) {
            f.personQuery = person;
            return f.build("ASSIGN_WORK_ORDER", text);
        }

        String editIntent = extractEdit(text, f);
        if (editIntent != null) {
            return f.build(editIntent, text);
        }

        String targetStatus = extractTargetStatus(text);
        if ((f.workOrderNo != null || f.reference) && targetStatus != null) {
            f.targetStatus = targetStatus;
            return f.build("UPDATE_WORK_ORDER_STATUS", text);
        }

        if (text.contains("درخواست") && text.contains("تعمیر")) {
            if (containsAny(text, CREATE_VERBS)) {
                f.equipmentQuery = extractEquipmentQuery(text);
                if (f.description == null) {
                    f.description = extractDescription(raw, text);
                }
                return f.build("CREATE_REPAIR_REQUEST", text);
            }
            return f.build("LIST_REPAIR_REQUESTS", text);
        }

        if (text.contains("دستور کار") || text.contains("حکم کار")) {
            if (containsAny(text, CREATE_VERBS)) {
                f.equipmentQuery = extractEquipmentQuery(text);
                if (f.description == null) {
                    f.description = extractDescription(raw, text);
                }
                return f.build("CREATE_WORK_ORDER", text);
            }
            return f.build("LIST_OPEN_WORK_ORDERS", text);
        }

        if (containsAny(text, "خطر خرابی", "در خطر", "پرخطر",
                "پرخرابی", "پیش بینی خرابی", "پیش‌بینی خرابی")) {
            return f.build("LIST_FAILURE_RISK", text);
        }

        if (containsAny(text, "گزارش", "اعتباربخشی")) {
            return f.build("ACCREDITATION_REPORT", text);
        }

        if (text.contains("سرویس") || text.contains("سررسید")
                || text.toLowerCase().contains("pm")) {
            boolean upcoming = containsAny(text, "نزدیک", "آینده", "هفته آینده",
                    "۳۰ روز", "30 روز", "پیش رو")
                    && !containsAny(text, "گذشته", "عقب افتاده");
            return f.build(upcoming ? "LIST_UPCOMING_PM" : "LIST_OVERDUE_PM", text);
        }

        if (text.contains("تجهیز")
                && containsAny(text, "لیست", "فهرست", "همه", "چند", "چیه", "چی هست")) {
            return f.build("LIST_EQUIPMENT", text);
        }

        if (containsAny(text, "اطلاعات", "پیدا کن", "جستجو", "کجاست", "وضعیت")) {
            f.equipmentQuery = f.reference ? null : extractEquipmentQuery(text);
            return f.build("EQUIPMENT_INFO", text);
        }

        if (f.equipmentName != null || f.categoryQuery != null || f.locationQuery != null
                || f.fullName != null || f.username != null || f.roleQuery != null
                || f.department != null || f.mobile != null || f.email != null
                || f.manufacturerQuery != null || f.model != null || f.serialNo != null
                || f.personQuery != null) {
            if (f.equipmentName == null) {
                f.equipmentName = labeledValue(text, "نام");
            }
            if (f.fullName == null) {
                f.fullName = labeledValue(text, "نامش", "نام");
            }
            if (f.department == null) {
                f.department = labeledValue(text, "بخش");
            }
            return f.build("DRAFT_FIELDS", text);
        }

        return f.build("UNKNOWN", text);
    }

    // ---------- ویرایش رکورد ----------

    private String extractEdit(String text, Fields f) {
        boolean change = containsAny(text, "تغییر بده", "عوض کن", "منتقل کن",
                "ببر", "بشه", "شود")
                || Pattern.compile("(?:رو|را)\\s+.+\\s+کن(?=$|\\s|[.؟?])").matcher(text).find();
        if (!change) {
            return null;
        }
        String value = valueAfterRo(text);

        if (f.workOrderNo != null || text.contains("دستور کار")
                || text.contains("حکم کار")) {
            if (text.contains("اولویت")) {
                String priority = f.priority != null ? f.priority : priorityOf(value);
                if (priority != null) {
                    f.priority = priority;
                    f.editField = "PRIORITY";
                    f.editValue = priority;
                    return "EDIT_WORK_ORDER";
                }
            }
            if (text.contains("سرپرست")) {
                String person = extractPerson(text);
                f.personQuery = person != null ? person : value;
                f.editField = "SUPERVISOR";
                f.editValue = f.personQuery;
                return "EDIT_WORK_ORDER";
            }
            if (text.contains("علت تاخیر") || text.contains("علت تأخیر")) {
                f.editField = "DELAY_REASON";
                f.editValue = value != null ? value : f.description;
                return "EDIT_WORK_ORDER";
            }
            if (text.contains("شرح نتیجه")) {
                f.editField = "COMPLETION_NOTES";
                f.editValue = value != null ? value : f.description;
                return "EDIT_WORK_ORDER";
            }
            if (text.contains("وضعیت")) {
                String status = woStatusOf(value);
                if (status == null) {
                    status = extractTargetStatus(text);
                }
                if (status != null) {
                    f.targetStatus = status;
                    f.editField = "STATUS";
                    f.editValue = status;
                    return "EDIT_WORK_ORDER";
                }
            }
            return null;
        }

        if (f.repairRequestNo != null || text.contains("درخواست")) {
            if (text.contains("شدت")) {
                String severity = f.severity != null ? f.severity : severityOf(value);
                if (severity != null) {
                    f.severity = severity;
                    f.editField = "SEVERITY";
                    f.editValue = severity;
                    return "EDIT_REPAIR_REQUEST";
                }
            }
            if (text.contains("سرپرست") || text.contains("ارجاع")) {
                String person = extractPerson(text);
                f.personQuery = person != null ? person : value;
                f.editField = "SUPERVISOR";
                f.editValue = f.personQuery;
                return "EDIT_REPAIR_REQUEST";
            }
            if (text.contains("شرح")) {
                f.editField = "DESCRIPTION";
                f.editValue = value != null ? value : f.description;
                return "EDIT_REPAIR_REQUEST";
            }
            return null;
        }

        if (text.contains("محل") || text.contains("مکان") || text.contains("منتقل کن")) {
            String location = value != null ? value : f.locationQuery;
            if (location != null
                    && containsAny(text, "محل", "مکان", "منتقل", "ببر")) {
                f.locationQuery = location;
                f.equipmentQuery = f.reference ? null
                        : equipmentQueryForEdit(text, "محل", "مکان");
                f.editField = "LOCATION";
                f.editValue = location;
                return "EDIT_EQUIPMENT";
            }
        }
        if (text.contains("وضعیت")) {
            String status = eqStatusOf(value);
            if (status == null) {
                status = eqStatusOf(text);
            }
            if (status != null) {
                f.equipmentQuery = f.reference ? null
                        : equipmentQueryForEdit(text, "وضعیت");
                f.editField = "STATUS";
                f.editValue = status;
                return "EDIT_EQUIPMENT";
            }
        }
        if (text.contains("مسئول")) {
            f.personQuery = value != null ? value : f.personQuery;
            f.equipmentQuery = f.reference ? null
                    : equipmentQueryForEdit(text, "مسئول");
            f.editField = "RESPONSIBLE";
            f.editValue = f.personQuery;
            return "EDIT_EQUIPMENT";
        }
        String[][] labelFields = {
                {"نام دستگاه", "NAME"}, {"مدل", "MODEL"}, {"سریال", "SERIAL"},
                {"سازنده", "MANUFACTURER"}, {"دسته", "CATEGORY"}};
        for (String[] pair : labelFields) {
            if (text.contains(pair[0])) {
                String labeled = switch (pair[1]) {
                    case "NAME" -> f.equipmentName;
                    case "MODEL" -> f.model;
                    case "SERIAL" -> f.serialNo;
                    case "MANUFACTURER" -> f.manufacturerQuery;
                    default -> f.categoryQuery;
                };
                f.equipmentQuery = f.reference ? null
                        : equipmentQueryForEdit(text, pair[0]);
                f.editField = pair[1];
                f.editValue = value != null ? value : labeled;
                return "EDIT_EQUIPMENT";
            }
        }
        return null;
    }

    // ---------- استخراج موجودیت‌ها ----------

    private void extractFields(String text, Fields f) {
        for (String[] row : FIELD_LABELS) {
            String[] labels = java.util.Arrays.copyOfRange(row, 1, row.length);
            String value = labeledValue(text, labels);
            if (value == null) {
                continue;
            }
            switch (row[0]) {
                case "username" -> f.username = value;
                case "fullName" -> f.fullName = value;
                case "serialNo" -> f.serialNo = value;
                case "categoryQuery" -> f.categoryQuery = value;
                case "manufacturerQuery" -> f.manufacturerQuery = value;
                case "locationQuery" -> f.locationQuery = value;
                case "department" -> f.department = value;
                case "mobile" -> f.mobile = value;
                case "email" -> f.email = value;
                case "roleQuery" -> f.roleQuery = value;
                case "model" -> f.model = value;
                case "equipmentName" -> f.equipmentName = value;
                case "personQuery" -> f.personQuery = value;
                case "description" -> f.description = value;
                default -> { }
            }
        }
        Matcher mobile = MOBILE_PATTERN.matcher(text.replace(" ", "").replace("-", ""));
        if (mobile.find()) {
            f.mobile = mobile.group(1);
        }
        Matcher email = EMAIL_PATTERN.matcher(text);
        if (email.find()) {
            f.email = email.group();
        }
        if (f.username != null) {
            Matcher token = Pattern.compile("[A-Za-z0-9._-]{3,64}").matcher(f.username);
            if (token.find()) {
                f.username = token.group();
            }
        }
        if (f.roleQuery != null) {
            String role = extractRole(f.roleQuery);
            if (role != null) {
                f.roleQuery = role;
            }
        }
    }

    /** مقدار بعد از برچسب تا ویرگول یا برچسب شناخته‌شده بعدی. */
    private String labeledValue(String text, String... labels) {
        int bestStart = -1;
        int bestEnd = -1;
        for (String label : labels) {
            Matcher matcher = Pattern.compile(
                    "(?:^|[\\s،,:؛])" + Pattern.quote(label) + "\\s*[:：]?\\s+")
                    .matcher(text);
            if (matcher.find() && (bestStart < 0 || matcher.start() < bestStart)) {
                bestStart = matcher.start();
                bestEnd = matcher.end();
            }
        }
        if (bestEnd < 0) {
            return null;
        }
        String rest = text.substring(bestEnd);
        int cut = rest.length();
        for (String[] row : FIELD_LABELS) {
            for (int i = 1; i < row.length; i++) {
                int idx = rest.indexOf(" " + row[i] + " ");
                if (idx >= 0 && idx < cut) {
                    cut = idx;
                }
            }
        }
        return cleanValue(rest.substring(0, cut));
    }

    private String cleanValue(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.split("[،,؛;]", 2)[0];
        cleaned = cleaned.replaceAll("^\\s*[:：=]\\s*", "");
        cleaned = cleaned.trim().replaceAll("^(است|باشد|رو|را|به|برای)\\s+", "");
        cleaned = cleaned.replaceAll(
                "\\s+(است|باشد|بشه|شود|کن|بکن|تغییر بده|عوض کن|ثبت کن|بساز|ایجاد کن|اضافه کن)\\s*$",
                "").trim();
        cleaned = cleaned.replaceAll("^[ .؟?]+|[ .؟?]+$", "").trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private String extractPerson(String text) {
        String[] patterns = {
                "(?:تخصیص|ارجاع)\\s*(?:بده|کن|بدید|کنید)?\\s*به\\s+(.+)$",
                "به\\s+(.+?)\\s+(?:تخصیص|ارجاع)\\s*(?:بده|کن|بدید|کنید)?(?=$|\\s|[.؟?])",
                "(?:مسئول|تکنسین|سرپرست)(?:\\s+دستور کار|\\s+حکم کار|\\s+درخواست)?"
                        + "(?:\\s+WO-\\d+|\\s+REQ-\\d+)?\\s*(?:رو|را)\\s+(.+?)\\s+(?:کن|بشه|شود)(?=$|\\s|[.؟?])"};
        for (String pattern : patterns) {
            Matcher matcher = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE)
                    .matcher(text);
            List<String> candidates = new ArrayList<>();
            while (matcher.find()) {
                candidates.add(matcher.group(1));
            }
            if (!candidates.isEmpty()) {
                String rawPerson = candidates.stream()
                        .min(Comparator.comparingInt(String::length)).orElseThrow();
                String person = cleanValue(rawPerson);
                if (person != null) {
                    person = person.replaceAll("(?i)\\b(WO|REQ)-\\d+\\b", "").trim();
                    person = person.replaceAll(
                            "^(دستور کار|حکم کار|درخواست تعمیر|درخواست)\\s+", "");
                    int lastBe = person.lastIndexOf(" به ");
                    if (lastBe >= 0) {
                        person = person.substring(lastBe + 4);
                    }
                    person = person.replaceAll("^[ .؟?]+|[ .؟?]+$", "").trim();
                    return person.isEmpty() ? null : person;
                }
            }
        }
        return null;
    }

    private String valueAfterRo(String text) {
        Matcher matcher = Pattern.compile(
                "(?:رو|را)\\s+(?:به\\s+)?(.+?)\\s+"
                        + "(?:تغییر بده|عوض کن|کن|بکن|بشه|شود|منتقل کن|ببر)(?=$|\\s|[.؟?])")
                .matcher(text);
        return matcher.find() ? cleanValue(matcher.group(1)) : null;
    }

    private String equipmentQueryForEdit(String text, String... fieldLabels) {
        Matcher code = EQUIPMENT_CODE_PATTERN.matcher(text);
        if (code.find()) {
            return code.group(1).toUpperCase();
        }
        String part = text.split("(?:رو|را)\\s+", 2)[0];
        for (String label : fieldLabels) {
            part = part.replace(label, " ");
        }
        part = part.replaceAll("(?<!\\p{L})(دستگاه|تجهیز|ویرایش|همون|همان|این)(?!\\p{L})", " ");
        part = part.replaceAll("\\s+", " ").trim()
                .replaceAll("^[:،,]+|[:،,]+$", "").trim();
        return part.isEmpty() ? null : part;
    }

    private String nameAfterNewEquipment(String text) {
        Matcher matcher = Pattern.compile(
                "(?:دستگاه|تجهیز)\\s+(?:جدید\\s+)?(.+?)\\s+"
                        + "(?:ثبت کن|بساز|ایجاد کن|اضافه کن)(?=$|\\s|[.؟?])").matcher(text);
        if (!matcher.find()) {
            return null;
        }
        String name = cleanValue(matcher.group(1));
        return name != null && !"جدید".equals(name) && !name.contains("دستور")
                ? name : null;
    }

    private String extractWorkOrderNo(String text) {
        Matcher matcher = WO_PATTERN.matcher(text);
        if (matcher.find()) {
            return String.format("WO-%04d", Integer.parseInt(matcher.group(1)));
        }
        matcher = WO_NUMBER_PATTERN.matcher(text);
        return matcher.find()
                ? String.format("WO-%04d", Integer.parseInt(matcher.group(1))) : null;
    }

    private String extractRequestNo(String text) {
        Matcher matcher = REQ_PATTERN.matcher(text);
        if (matcher.find()) {
            return String.format("REQ-%04d", Integer.parseInt(matcher.group(1)));
        }
        matcher = REQ_NUMBER_PATTERN.matcher(text);
        if (matcher.find()) {
            return String.format("REQ-%04d", Integer.parseInt(matcher.group(1)));
        }
        matcher = REQ_BARE_PATTERN.matcher(text);
        return matcher.find()
                ? String.format("REQ-%04d", Integer.parseInt(matcher.group(1))) : null;
    }

    private Double extractLaborHours(String text) {
        Matcher matcher = LABOR_HOURS_PATTERN.matcher(text);
        return matcher.find()
                ? Double.parseDouble(matcher.group(1).replace("/", ".")) : null;
    }

    private String extractTargetStatus(String text) {
        return phraseValue(text, STATUS_PHRASES);
    }

    private String extractPriority(String text) {
        return text.contains("اولویت") ? phraseValue(text, PRIORITY_PHRASES) : null;
    }

    private String extractSeverity(String text) {
        return text.contains("شدت") ? phraseValue(text, SEVERITY_PHRASES) : null;
    }

    private String priorityOf(String value) {
        return value == null ? null : phraseValue(value, PRIORITY_PHRASES);
    }

    private String severityOf(String value) {
        return value == null ? null : phraseValue(value, SEVERITY_PHRASES);
    }

    private String eqStatusOf(String value) {
        return value == null ? null
                : phraseValue(value.toLowerCase(), EQ_STATUS_PHRASES);
    }

    private String woStatusOf(String value) {
        if (value == null) {
            return null;
        }
        String[][] mapping = {
                {"WAITING_PART", "در انتظار قطعه"},
                {"WAITING_DECISION", "در انتظار تصمیم"},
                {"IN_PROGRESS", "در حال انجام"},
                {"DONE", "انجام شده", "انجام‌شده"},
                {"ASSIGNED", "ارجاع شده", "ارجاع‌شده", "تخصیص یافته"},
                {"NEW", "جدید"},
                {"CLOSED", "بسته شده", "بسته‌شده", "بسته"}};
        return phraseValue(value, mapping);
    }

    private String phraseValue(String text, String[][] phrases) {
        for (String[] row : phrases) {
            for (int i = 1; i < row.length; i++) {
                if (text.contains(row[i])) {
                    return row[0];
                }
            }
        }
        return null;
    }

    private String extractRole(String text) {
        for (String role : ROLE_PHRASES) {
            if (text.contains(role)) {
                return role;
            }
        }
        return null;
    }

    private String extractDescription(String raw, String text) {
        for (String marker : new String[]{"شرح:", "شرح ", "خرابی:", "به دلیل", "چون"}) {
            int idx = text.indexOf(marker);
            if (idx >= 0) {
                String description = text.substring(idx + marker.length())
                        .replaceAll("^[\\s:،,]+", "").trim();
                if (!description.isBlank()) {
                    return description;
                }
            }
        }
        int comma = raw.indexOf('،');
        if (comma >= 0) {
            String tail = normalize(raw.substring(comma + 1));
            if (!tail.isBlank()) {
                return tail;
            }
        }
        return null;
    }

    private String reasonAfterComma(String raw) {
        int comma = raw.indexOf('،');
        if (comma < 0) {
            return null;
        }
        String tail = normalize(raw.substring(comma + 1))
                .replaceAll("^دلیل\\s*[:：]?\\s*", "").trim();
        return tail.isEmpty() ? null : tail;
    }

    private String extractEquipmentQuery(String text) {
        Matcher code = EQUIPMENT_CODE_PATTERN.matcher(text);
        if (code.find()) {
            return code.group(1).toUpperCase();
        }
        String part = text.split("[،,:؛]", 2)[0];
        for (String marker : new String[]{"شرح", "خرابی", "به دلیل", "چون"}) {
            int idx = part.indexOf(marker);
            if (idx > 0) {
                part = part.substring(0, idx);
            }
        }
        String query = " " + part + " ";
        for (String phrase : QUERY_STOP_PHRASES) {
            query = query.replace(" " + phrase + " ", " ");
        }
        query = query.trim().replaceAll("\\s+", " ")
                .replaceAll("[.؟?]+$", "").trim();
        return query.isBlank() ? null : query;
    }

    private boolean containsPassword(String text) {
        return Pattern.compile("رمز\\s*(عبور)?\\s*[:=]").matcher(text).find()
                || containsAny(text, "رمز عبور", "رمزش", "رمز موقت", "تغییر رمز",
                        "رمز رو", "رمز را", "با رمز", "پسورد", "password");
    }

    private boolean isConfirm(String text) {
        if (text.contains("تایید") && text.length() < 40) {
            return true;
        }
        String stripped = text.replaceAll("[ .!]+$", "").trim();
        return List.of("بله", "اره", "آره", "انجامش بده", "ثبتش کن",
                "بله انجام بده", "اره انجام بده", "آره انجام بده",
                "درسته انجام بده").contains(stripped);
    }

    private boolean isCancel(String text) {
        return text.length() < 40 && containsAny(text, "لغو کن", "لغوش کن",
                "انصراف", "ولش کن", "نه نمی خوام", "نه نمیخوام",
                "بی خیال", "بیخیال");
    }

    private boolean isReference(String text) {
        return containsAny(text, "همون", "همان", "این دستگاه", "این تجهیز",
                "این دستور کار", "این حکم کار", "این درخواست");
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /** یکسان‌سازی ی/ک عربی و فارسی، ارقام فارسی و نیم‌فاصله. */
    public String normalize(String text) {
        StringBuilder digits = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c >= '۰' && c <= '۹') {
                digits.append((char) ('0' + c - '۰'));
            } else if (c >= '٠' && c <= '٩') {
                digits.append((char) ('0' + c - '٠'));
            } else {
                digits.append(c);
            }
        }
        return digits.toString()
                .replace('ي', 'ی').replace('ك', 'ک').replace('‌', ' ')
                .replace("تأیید", "تایید")
                .replaceAll("\\s+", " ").trim();
    }
}
