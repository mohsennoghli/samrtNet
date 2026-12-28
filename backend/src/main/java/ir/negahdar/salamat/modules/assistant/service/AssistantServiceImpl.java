package ir.negahdar.salamat.modules.assistant.service;

import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * دستیار چتی نگهدار سلامت؛ رابط قبلی برنامه سر جایش است و این بخش فقط
 * یک راه متنی برای انجام همان کارهاست.
 *
 * <p>ترتیب تفسیر جمله فارسی:</p>
 * <ol>
 *   <li>ai-service پایتون (endpoint تفسیر فرمان) — فقط intent و موجودیت‌ها؛</li>
 *   <li>مفسر قانون‌محور داخلی جاوا — اگر پایتون خاموش بود یا جمله را نفهمید؛</li>
 *   <li>مدل زبانی OpenAI با ابزارها — اگر کلید تنظیم شده باشد و دو مفسر بالا نفهمند.</li>
 * </ol>
 * <p>اجرا همیشه در جاوا و با سرویس‌های موجود انجام می‌شود؛ موجودیت‌ها
 * (تجهیز، دستور کار) با داده واقعی اعتبارسنجی می‌شوند، در ابهام اجرا
 * نمی‌شود و حذف از چت انجام نمی‌شود.</p>
 */
@Service
public class AssistantServiceImpl implements AssistantService {

    private static final String SYSTEM_PROMPT = """
            تو دستیار هوشمند «نگهدار سلامت» هستی؛ سامانه نگهداشت تجهیزات بیمارستانی.
            به فارسی و کوتاه جواب بده.
            برای انجام کارها فقط از ابزارها استفاده کن؛ هرگز شماره دستور کار، نام تجهیز یا تاریخ را از خودت نساز.
            ابزارها:
            - searchEquipment: جستجوی تجهیز با نام یا کد
            - listEquipment: فهرست همه تجهیزات
            - getEquipmentInfo: اطلاعات کامل یک تجهیز با شناسه آن
            - createWorkOrderForEquipment: صدور دستور/حکم کار برای تجهیز با شناسه آن
            - createRepairRequestForEquipment: ثبت درخواست تعمیر بدون تبدیل خودکار
            - listRepairRequests: فهرست درخواست‌های تعمیر
            - listOpenWorkOrders: دستور کارهای باز
            - updateWorkOrderStatus: تغییر وضعیت دستور کار با شماره آن (شروع، انجام‌شده، بستن و…)
            - listOverduePm: سرویس‌های سررسیدگذشته
            - listUpcomingPm: سرویس‌های سررسید در ۳۰ روز آینده
            - getAccreditationSummary: خلاصه گزارش اعتباربخشی
            اگر کاربر دستگاهی را با نام گفت، اول با searchEquipment پیداش کن؛ اگر چند دستگاه شبیه بود، اجرا نکن و بپرس کدام‌یکی.
            حذف تجهیز یا هر کار مخرب را از چت انجام نده.
            اگر چیزی را نفهمیدی، بگو کدام کارها را بلدی.
            """;

    private static final Map<String, String> REQUEST_STATUS_FA = Map.of(
            "NEW", "جدید",
            "TRIAGE", "در حال بررسی",
            "CONVERTED", "تبدیل‌شده به دستور کار",
            "REJECTED", "ردشده");

    private static final Pattern WO_PATTERN =
            Pattern.compile("(?i)\\bWO\\s*-?\\s*(\\d{1,6})\\b");
    private static final Pattern WO_NUMBER_PATTERN =
            Pattern.compile("(?:دستور کار|حکم کار)\\s*(?:شماره\\s*)?(\\d{1,6})");
    private static final Pattern EQUIPMENT_CODE_PATTERN =
            Pattern.compile("(?i)\\b(?!WO-)([A-Z]{2,4}-\\d{3,6})\\b");
    private static final Pattern LABOR_HOURS_PATTERN =
            Pattern.compile("(\\d+(?:[./]\\d+)?)\\s*ساعت");

    private static final String[] CREATE_VERBS = {
            "بزن", "بساز", "ثبت", "ایجاد", "صادر", "باز کن"};

    private static final String[] QUERY_STOP_PHRASES = {
            "درخواست تعمیر", "دستور کار", "حکم کار", "اطلاعات", "پیدا کن",
            "جستجو کن", "جستجو", "نشان بده", "نشون بده", "نمایش بده",
            "ثبت کن", "ایجاد کن", "صادر کن", "باز کن", "بساز", "بزن",
            "بگو", "بده", "لطفاً", "لطفا", "برای", "واسه", "برا",
            "براش", "برایش", "واسش", "رو", "را", "یک", "یه"};

    private final AssistantTools tools;
    private final AssistantPythonClient pythonClient;
    private final String apiKey;
    private final String modelName;

    private volatile ChatClient llmClient;

    public AssistantServiceImpl(
            AssistantTools tools,
            AssistantPythonClient pythonClient,
            @Value("${assistant.llm.api-key:}") String apiKey,
            @Value("${assistant.llm.model:gpt-4o-mini}") String modelName) {
        this.tools = tools;
        this.pythonClient = pythonClient;
        this.apiKey = apiKey;
        this.modelName = modelName;
    }

    @Override
    public AssistantDtos.ChatResponse chat(Long userId, String message) {
        String raw = message == null ? "" : message.trim();
        if (raw.isEmpty()) {
            return reply("سلام! چه کاری برات انجام بدم؟ " + tools.helpText(), List.of());
        }
        // ۱) تفسیر فرمان در ai-service پایتون؛ اجرا در جاوا.
        ParsedCommand parsed = pythonClient.parse(raw);
        if (parsed != null && parsed.isKnown()) {
            return execute(userId, raw, parsed);
        }
        // ۲) مفسر قانون‌محور جاوا (fallback وقتی پایتون خاموش است).
        ParsedCommand local = parseRuleBased(raw);
        if (local.isKnown()) {
            return execute(userId, raw, local);
        }
        // ۳) مدل زبانی، اگر کلید تنظیم شده باشد.
        if (isLlmConfigured()) {
            try {
                return chatWithLlm(userId, raw);
            } catch (Exception e) {
                // خطای مدل (شبکه، کلید، سهمیه) نباید چت را از کار بیندازد.
            }
        }
        return reply("متوجه منظورت نشدم؛ فعلاً این کارها رو بلدم:\n" + tools.helpText(), List.of());
    }

    private boolean isLlmConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    private AssistantDtos.ChatResponse chatWithLlm(Long userId, String message) {
        ChatClient client = llmClient();
        tools.setCurrentUser(userId);
        tools.startRecording();
        try {
            String reply = client.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(message)
                    .tools(tools)
                    .call()
                    .content();
            String text = reply == null || reply.isBlank()
                    ? "پاسخی نگرفتم؛ دوباره تلاش کن." : reply.trim();
            return new AssistantDtos.ChatResponse(text, tools.takeActions());
        } finally {
            tools.clearRecording();
            tools.clearCurrentUser();
        }
    }

    /** کلاینت مدل فقط وقتی ساخته می‌شود که کلید تنظیم شده باشد. */
    private ChatClient llmClient() {
        ChatClient client = llmClient;
        if (client == null) {
            synchronized (this) {
                client = llmClient;
                if (client == null) {
                    OpenAiApi api = OpenAiApi.builder().apiKey(apiKey).build();
                    OpenAiChatModel model = OpenAiChatModel.builder()
                            .openAiApi(api)
                            .defaultOptions(OpenAiChatOptions.builder().model(modelName).build())
                            .build();
                    client = ChatClient.builder(model).build();
                    llmClient = client;
                }
            }
        }
        return client;
    }

    // ---------- اجرای فرمان تفسیرشده (همیشه در جاوا) ----------

    private AssistantDtos.ChatResponse execute(Long userId, String raw, ParsedCommand cmd) {
        return switch (cmd.intent()) {
            case "HELP" -> reply(tools.helpText(), List.of());
            case "GREETING" -> reply("سلام! خوشحالم که اینجایی. " + tools.helpText(), List.of());
            case "UNSUPPORTED_DELETE" -> reply(
                    "حذف را از چت انجام نمی‌دهم تا چیزی اشتباهی پاک نشود؛ "
                            + "برای حذف، از صفحه همان رکورد در برنامه اقدام کن.", List.of());
            case "CREATE_WORK_ORDER" -> createWorkOrder(userId, raw, cmd);
            case "CREATE_REPAIR_REQUEST" -> createRepairRequest(userId, raw, cmd);
            case "LIST_REPAIR_REQUESTS" -> listRepairRequests();
            case "LIST_OPEN_WORK_ORDERS" -> listOpenWorkOrders();
            case "UPDATE_WORK_ORDER_STATUS" -> updateWorkOrderStatus(cmd);
            case "LIST_EQUIPMENT" -> listEquipment();
            case "EQUIPMENT_INFO" -> equipmentInfo(cmd.equipmentQuery());
            case "LIST_OVERDUE_PM" -> listPm(tools.listOverduePm(), true);
            case "LIST_UPCOMING_PM" -> listPm(tools.listUpcomingPm(), false);
            case "ACCREDITATION_REPORT" -> reply(tools.getAccreditationSummary(), List.of(
                    new AssistantDtos.ChatAction("report", "مشاهده گزارش کامل", null, null)));
            default -> reply("متوجه منظورت نشدم؛ فعلاً این کارها رو بلدم:\n"
                    + tools.helpText(), List.of());
        };
    }

    private AssistantDtos.ChatResponse createWorkOrder(Long userId, String raw, ParsedCommand cmd) {
        EquipmentResolution resolution = resolveEquipment(cmd.equipmentQuery(),
                "برای کدوم دستگاه حکم کار بزنم؟ اسم یا کد دستگاه رو بگو؛ مثلاً «برای ونتیلاتور ICU حکم کار بزن».");
        if (resolution.error() != null) {
            return resolution.error();
        }
        EquipmentDtos.Response eq = resolution.equipment();
        tools.setCurrentUser(userId);
        try {
            WorkOrderDtos.Response wo = tools.createWorkOrderForEquipment(
                    eq.id(), descriptionOf(raw, cmd));
            return reply("حکم کار " + wo.woNo() + " برای «" + eq.name() + "» صادر شد.",
                    List.of(new AssistantDtos.ChatAction(
                            "work-order", "مشاهده دستور کار", wo.id(), eq.id())));
        } finally {
            tools.clearCurrentUser();
        }
    }

    private AssistantDtos.ChatResponse createRepairRequest(Long userId, String raw, ParsedCommand cmd) {
        EquipmentResolution resolution = resolveEquipment(cmd.equipmentQuery(),
                "برای کدوم دستگاه درخواست تعمیر ثبت کنم؟ اسم یا کد دستگاه رو بگو؛ مثلاً «برای مانیتور درخواست تعمیر ثبت کن».");
        if (resolution.error() != null) {
            return resolution.error();
        }
        EquipmentDtos.Response eq = resolution.equipment();
        tools.setCurrentUser(userId);
        try {
            RepairRequestDtos.Response request = tools.createRepairRequestForEquipment(
                    eq.id(), descriptionOf(raw, cmd));
            return reply("درخواست تعمیر " + request.requestNo() + " برای «" + eq.name()
                            + "» ثبت شد؛ هنوز به دستور کار تبدیل نشده است.",
                    List.of(new AssistantDtos.ChatAction(
                            "repair-request", "مشاهده درخواست تعمیر", null, eq.id(), request.id())));
        } finally {
            tools.clearCurrentUser();
        }
    }

    private String descriptionOf(String raw, ParsedCommand cmd) {
        return cmd.description() != null && !cmd.description().isBlank()
                ? cmd.description()
                : "درخواست ثبت‌شده از طریق دستیار هوشمند: " + raw;
    }

    private AssistantDtos.ChatResponse listRepairRequests() {
        List<RepairRequestDtos.Response> requests = tools.listRepairRequests();
        if (requests.isEmpty()) {
            return reply("در حال حاضر هیچ درخواست تعمیری ثبت نشده است.", List.of());
        }
        String lines = requests.stream().limit(8)
                .map(r -> "• " + r.requestNo() + " — " + r.equipmentName()
                        + " (" + REQUEST_STATUS_FA.getOrDefault(r.status(), r.status()) + ")")
                .collect(Collectors.joining("\n"));
        String more = requests.size() > 8 ? "\nو " + (requests.size() - 8) + " مورد دیگر…" : "";
        return reply(requests.size() + " درخواست تعمیر داریم:\n" + lines + more, List.of(
                new AssistantDtos.ChatAction(
                        "repair-request", "مشاهده درخواست‌های تعمیر", null, null, null)));
    }

    private AssistantDtos.ChatResponse listOpenWorkOrders() {
        List<WorkOrderDtos.Response> open = tools.listOpenWorkOrders();
        if (open.isEmpty()) {
            return reply("در حال حاضر هیچ دستور کار بازی نیست. همه‌چیز تحت کنترله.", List.of());
        }
        String lines = open.stream().limit(8)
                .map(w -> "• " + w.woNo() + " — " + w.equipmentName()
                        + " (" + tools.workOrderStatusFa(w.status()) + ")")
                .collect(Collectors.joining("\n"));
        String more = open.size() > 8 ? "\nو " + (open.size() - 8) + " مورد دیگر…" : "";
        return reply(open.size() + " دستور کار باز داریم:\n" + lines + more, List.of(
                new AssistantDtos.ChatAction("work-order", "مشاهده دستور کارها", null, null)));
    }

    private AssistantDtos.ChatResponse updateWorkOrderStatus(ParsedCommand cmd) {
        WorkOrderDtos.Response order = tools.findWorkOrderByNo(cmd.workOrderNo());
        if (order == null) {
            return reply("دستور کاری با شماره «" + cmd.workOrderNo()
                    + "» پیدا نکردم؛ شماره را چک کن یا بگو «دستور کارهای باز چیه؟».", List.of());
        }
        try {
            WorkOrderDtos.Response updated =
                    tools.changeWorkOrderStatus(order, cmd.targetStatus(), cmd.laborHours());
            String note = "DONE".equals(cmd.targetStatus()) && cmd.laborHours() == null
                    ? " ساعت کارکرد ثبت نشده؛ اگر خواستی با ساعت بگو، مثلاً «WO-0002 رو با ۲ ساعت انجام‌شده کن»."
                    : "";
            return reply("وضعیت دستور کار " + updated.woNo() + " به «"
                            + tools.workOrderStatusFa(updated.status()) + "» تغییر کرد." + note,
                    List.of(new AssistantDtos.ChatAction(
                            "work-order", "مشاهده دستور کار", updated.id(), updated.equipmentId())));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return reply(tools.invalidTransitionMessage(order, cmd.targetStatus()), List.of(
                    new AssistantDtos.ChatAction(
                            "work-order", "مشاهده دستور کار", order.id(), order.equipmentId())));
        }
    }

    private AssistantDtos.ChatResponse listEquipment() {
        List<EquipmentDtos.Response> equipment = tools.listEquipment();
        if (equipment.isEmpty()) {
            return reply("هنوز تجهیزی ثبت نشده است.", List.of());
        }
        String lines = equipment.stream().limit(10)
                .map(e -> "• " + e.name() + " (" + e.code() + ")"
                        + (e.locationName() != null ? " — " + e.locationName() : ""))
                .collect(Collectors.joining("\n"));
        String more = equipment.size() > 10
                ? "\nو " + (equipment.size() - 10) + " تجهیز دیگر…" : "";
        return reply(equipment.size() + " تجهیز داریم:\n" + lines + more, List.of(
                new AssistantDtos.ChatAction("equipment-list", "مشاهده فهرست تجهیزات", null, null)));
    }

    private AssistantDtos.ChatResponse listPm(List<PmPlanDtos.Response> plans, boolean overdue) {
        if (plans.isEmpty()) {
            return reply(overdue
                    ? "هیچ سرویس سررسیدگذشته‌ای نیست؛ برنامه‌های PM سر وقت هستن."
                    : "در ۳۰ روز آینده سرویس دوره‌ای سررسیدی نیست.", List.of());
        }
        String lines = plans.stream().limit(8)
                .map(p -> "• " + p.equipmentName() + " — سررسید " + p.nextDueDate())
                .collect(Collectors.joining("\n"));
        String more = plans.size() > 8 ? "\nو " + (plans.size() - 8) + " مورد دیگر…" : "";
        return reply(plans.size() + (overdue
                ? " سرویس سررسیدگذشته داریم:\n"
                : " سرویس در ۳۰ روز آینده سررسید می‌شود:\n") + lines + more, List.of());
    }

    private AssistantDtos.ChatResponse equipmentInfo(String query) {
        EquipmentResolution resolution = resolveEquipment(query,
                "اطلاعات کدوم دستگاه رو می‌خوای؟ اسم یا کدش رو بگو؛ مثلاً «اطلاعات مانیتور رو بگو».");
        if (resolution.error() != null) {
            return resolution.error();
        }
        EquipmentDtos.Response e = resolution.equipment();
        return reply(tools.getEquipmentInfo(e.id()), List.of(new AssistantDtos.ChatAction(
                "equipment", "مشاهده پرونده کامل تجهیز", null, e.id())));
    }

    private record EquipmentResolution(
            EquipmentDtos.Response equipment, AssistantDtos.ChatResponse error) {
    }

    /**
     * پیدا کردن تجهیز با نام/کد؛ تطابق دقیق کد یا نام بر جستجوی بخشی
     * مقدم است و در ابهام، بدون اجرا گزینه‌ها پرسیده می‌شود.
     */
    private EquipmentResolution resolveEquipment(String query, String askMessage) {
        if (query == null || query.isBlank()) {
            return new EquipmentResolution(null, reply(askMessage, List.of()));
        }
        List<EquipmentDtos.Response> found = tools.searchEquipment(query.trim());
        if (found.isEmpty()) {
            return new EquipmentResolution(null, reply(
                    "دستگاهی به اسم یا کد «" + query.trim()
                            + "» پیدا نکردم؛ اسمش رو چک کن یا بگو «لیست تجهیزات رو بگو».",
                    List.of()));
        }
        List<EquipmentDtos.Response> exact = found.stream()
                .filter(e -> query.trim().equalsIgnoreCase(e.code())
                        || query.trim().equals(e.name()))
                .toList();
        if (exact.size() == 1) {
            return new EquipmentResolution(exact.get(0), null);
        }
        if (found.size() > 1) {
            String names = found.stream().limit(5)
                    .map(e -> "• " + e.name() + " (" + e.code() + ")")
                    .collect(Collectors.joining("\n"));
            return new EquipmentResolution(null, reply(
                    "چند دستگاه شبیه «" + query.trim()
                            + "» پیدا شد؛ اجرا نکردم. کدوم‌یکی؟ اسم کامل یا کدش رو بگو:\n" + names,
                    List.of()));
        }
        return new EquipmentResolution(found.get(0), null);
    }

    // ---------- مفسر قانون‌محور جاوا (fallback پایتون) ----------

    /** همان قرارداد مفسر پایتون؛ وقتی ai-service خاموش است استفاده می‌شود. */
    private ParsedCommand parseRuleBased(String raw) {
        String text = normalize(raw);
        String workOrderNo = extractWorkOrderNo(text);
        Double laborHours = extractLaborHours(text);
        String description = extractDescription(raw, text);

        if (containsAny(text, "حذف کن", "پاک کن", "حذفش کن", "پاکش کن")) {
            return command("UNSUPPORTED_DELETE", null, workOrderNo, null, description, laborHours, text);
        }
        if (containsAny(text, "راهنما", "کمک", "چه کار", "چیکار", "چی کار", "چه کاری")) {
            return command("HELP", null, workOrderNo, null, description, laborHours, text);
        }
        if ((text.contains("سلام") || text.contains("درود")) && text.length() < 12) {
            return command("GREETING", null, workOrderNo, null, description, laborHours, text);
        }
        String targetStatus = extractTargetStatus(text);
        if (workOrderNo != null && targetStatus != null) {
            return command("UPDATE_WORK_ORDER_STATUS", null, workOrderNo, targetStatus,
                    description, laborHours, text);
        }
        if (text.contains("درخواست") && text.contains("تعمیر")) {
            if (containsAny(text, CREATE_VERBS)) {
                return command("CREATE_REPAIR_REQUEST", extractEquipmentQuery(text),
                        workOrderNo, null, description, laborHours, text);
            }
            return command("LIST_REPAIR_REQUESTS", null, workOrderNo, null,
                    description, laborHours, text);
        }
        if (text.contains("دستور کار") || text.contains("حکم کار")) {
            if (containsAny(text, CREATE_VERBS)) {
                return command("CREATE_WORK_ORDER", extractEquipmentQuery(text),
                        workOrderNo, null, description, laborHours, text);
            }
            return command("LIST_OPEN_WORK_ORDERS", null, workOrderNo, null,
                    description, laborHours, text);
        }
        if (text.contains("گزارش") || text.contains("اعتباربخشی")) {
            return command("ACCREDITATION_REPORT", null, workOrderNo, null,
                    description, laborHours, text);
        }
        if (text.contains("سرویس") || text.contains("سررسید")) {
            boolean upcoming = containsAny(text, "نزدیک", "آینده", "۳۰ روز", "30 روز", "پیش رو")
                    && !containsAny(text, "گذشته", "عقب افتاده");
            return command(upcoming ? "LIST_UPCOMING_PM" : "LIST_OVERDUE_PM",
                    null, workOrderNo, null, description, laborHours, text);
        }
        if (text.contains("تجهیز")
                && containsAny(text, "لیست", "فهرست", "همه", "چند", "چیه", "چی هست")) {
            return command("LIST_EQUIPMENT", null, workOrderNo, null,
                    description, laborHours, text);
        }
        if (containsAny(text, "اطلاعات", "پیدا کن", "جستجو", "کجاست", "وضعیت")) {
            return command("EQUIPMENT_INFO", extractEquipmentQuery(text),
                    workOrderNo, null, description, laborHours, text);
        }
        return ParsedCommand.unknown(text);
    }

    private ParsedCommand command(String intent, String equipmentQuery, String workOrderNo,
                                  String targetStatus, String description, Double laborHours,
                                  String text) {
        return new ParsedCommand(intent, equipmentQuery, workOrderNo, targetStatus,
                description, laborHours, text);
    }

    private String extractWorkOrderNo(String text) {
        Matcher matcher = WO_PATTERN.matcher(text);
        if (matcher.find()) {
            return String.format("WO-%04d", Integer.parseInt(matcher.group(1)));
        }
        matcher = WO_NUMBER_PATTERN.matcher(text);
        if (matcher.find()) {
            return String.format("WO-%04d", Integer.parseInt(matcher.group(1)));
        }
        return null;
    }

    private Double extractLaborHours(String text) {
        Matcher matcher = LABOR_HOURS_PATTERN.matcher(text);
        return matcher.find()
                ? Double.parseDouble(matcher.group(1).replace("/", "."))
                : null;
    }

    private String extractTargetStatus(String text) {
        if (containsAny(text, "در انتظار قطعه", "انتظار قطعه")) {
            return "WAITING_PART";
        }
        if (containsAny(text, "در انتظار تصمیم", "انتظار تصمیم")) {
            return "WAITING_DECISION";
        }
        if (containsAny(text, "شروع کن", "شروعش کن", "آغاز کن", "در حال انجام")) {
            return "IN_PROGRESS";
        }
        if (containsAny(text, "انجام شده", "انجام‌شده", "تکمیل کن", "تکمیلش کن",
                "تمامش کن", "انجامش بده")) {
            return "DONE";
        }
        if (containsAny(text, "ببند", "بسته کن", "ببندش")) {
            return "CLOSED";
        }
        if (containsAny(text, "ارجاع بده", "ارجاع کن", "تخصیص بده", "تخصیص کن")) {
            return "ASSIGNED";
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
        // مستقل از ترتیب کلمات: کلمات دستوری هر جای جمله حذف می‌شوند و
        // باقی‌مانده نام تجهیز است؛ جابه‌جایی کلمات فرمان را خراب نمی‌کند.
        String query = " " + part + " ";
        for (String phrase : QUERY_STOP_PHRASES) {
            query = query.replace(" " + phrase + " ", " ");
        }
        query = query.trim().replaceAll("\\s+", " ").replaceAll("[.؟?]+$", "").trim();
        return query.isBlank() ? null : query;
    }

    private boolean containsAny(String text, String... words) {
        for (String w : words) {
            if (text.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** یکسان‌سازی ی/ک عربی و فارسی، ارقام فارسی و نیم‌فاصله. */
    private String normalize(String text) {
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
                .replaceAll("\\s+", " ").trim();
    }

    private AssistantDtos.ChatResponse reply(String text, List<AssistantDtos.ChatAction> actions) {
        return new AssistantDtos.ChatResponse(text, actions == null ? List.of() : actions);
    }
}
