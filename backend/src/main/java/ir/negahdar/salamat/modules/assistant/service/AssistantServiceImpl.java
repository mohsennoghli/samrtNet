package ir.negahdar.salamat.modules.assistant.service;

import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import java.util.List;
import java.util.Map;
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
 * نمی‌شود و حذف از چت انجام نمی‌شود. اقدام‌های مهم گام ۱۸ (ساخت
 * دستگاه/کاربر، تخصیص، تبدیل/رد درخواست، ویرایش رکورد) در
 * {@link AssistantImportantActions} با پیش‌نمایش و تأیید صریح کاربر
 * اجرا می‌شوند و مدل زبانی به آن‌ها ابزار مستقیم ندارد.</p>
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
            - listOverduePm: سرویس‌های سررسیدگذشته
            - listUpcomingPm: سرویس‌های سررسید در ۳۰ روز آینده
            - getAccreditationSummary: خلاصه گزارش اعتباربخشی
            - listFailureRisk: دستگاه‌های در خطر خرابی و پرخرابی
            اگر کاربر دستگاهی را با نام گفت، اول با searchEquipment پیداش کن؛ اگر چند دستگاه شبیه بود، اجرا نکن و بپرس کدام‌یکی.
            ساخت دستگاه/کاربر، تخصیص دستور کار، تبدیل/رد درخواست، ویرایش رکورد و تغییر وضعیت دستور کار ابزار مستقیم ندارند؛ برای آن‌ها فرمان دقیق فارسی را به کاربر پیشنهاد بده تا خودش بفرستد و پیش‌نمایش و تأیید بگیرد، مثلاً «دستور کار WO-0007 رو به محمد کریمی تخصیص بده». خودت ادعا نکن انجامشان داده‌ای.
            رمز عبور را هرگز نپرس و در چت نگیر.
            حذف تجهیز یا هر کار مخرب را از چت انجام نده.
            اگر چیزی را نفهمیدی، بگو کدام کارها را بلدی.
            """;

    private static final Map<String, String> REQUEST_STATUS_FA = Map.of(
            "NEW", "جدید",
            "TRIAGE", "در حال بررسی",
            "CONVERTED", "تبدیل‌شده به دستور کار",
            "REJECTED", "ردشده");

    private final AssistantTools tools;
    private final AssistantPythonClient pythonClient;
    private final AssistantRuleParser ruleParser;
    private final AssistantImportantActions importantActions;
    private final AssistantPendingService pendingService;
    private final String apiKey;
    private final String modelName;

    private volatile ChatClient llmClient;

    public AssistantServiceImpl(
            AssistantTools tools,
            AssistantPythonClient pythonClient,
            AssistantRuleParser ruleParser,
            AssistantImportantActions importantActions,
            AssistantPendingService pendingService,
            @Value("${assistant.llm.api-key:}") String apiKey,
            @Value("${assistant.llm.model:gpt-4o-mini}") String modelName) {
        this.tools = tools;
        this.pythonClient = pythonClient;
        this.ruleParser = ruleParser;
        this.importantActions = importantActions;
        this.pendingService = pendingService;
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
        if (parsed == null || !parsed.isKnown()) {
            // ۲) مفسر قانون‌محور جاوا (fallback وقتی پایتون خاموش است).
            ParsedCommand local = ruleParser.parse(raw);
            if (local.isKnown()) {
                parsed = local;
            }
        }
        if (parsed != null && parsed.isKnown()) {
            return execute(userId, raw, parsed);
        }
        // ادامه فرمان چندمرحله‌ای: پاسخ کوتاه یا فیلدهای تکمیلی.
        if (pendingService.current(userId) != null) {
            ParsedCommand local = ruleParser.parse(raw);
            return importantActions.continueDraft(userId, local, raw);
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

    @Override
    public java.util.List<AssistantDtos.HistoryItem> history(Long userId) {
        boolean all = false;
        try {
            var actor = userServiceForHistory(userId);
            all = actor;
        } catch (RuntimeException ignored) {
            // کاربر نامشخص فقط سابقه خودش را می‌بیند (خالی).
        }
        return pendingService.historyFor(userId, all).stream()
                .map(h -> new AssistantDtos.HistoryItem(
                        h.getId(), h.getEntityType(), h.getEntityId(),
                        h.getEntityLabel(), h.getFieldName(), h.getOldValue(),
                        h.getNewValue(), h.getSummary(),
                        actorName(h.getUserId()), h.getCreatedAt()))
                .toList();
    }

    private boolean userServiceForHistory(Long userId) {
        // مدیر سیستم و سرپرست نت سابقه همه را می‌بینند.
        return importantActions.canSeeAllHistory(userId);
    }

    private String actorName(Long userId) {
        return importantActions.userDisplayName(userId);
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
            case "UNSUPPORTED_PASSWORD" -> reply(
                    "رمز عبور را در چت نفرست و از چت هم عوض نمی‌شود؛ برای تغییر رمز "
                            + "از صفحه «تغییر رمز» برنامه استفاده کن. کاربر تازه با چت "
                            + "ساخته می‌شود ولی رمز اولیه‌اش در چت نشان داده نمی‌شود و "
                            + "مدیر از صفحه کاربران رمز موقت می‌گذارد.", List.of());
            case "CONFIRM_PENDING" -> importantActions.confirm(userId);
            case "CANCEL_PENDING" -> importantActions.cancel(userId);
            case "CREATE_EQUIPMENT", "CREATE_USER", "ASSIGN_WORK_ORDER",
                    "CONVERT_REPAIR_REQUEST", "REJECT_REPAIR_REQUEST",
                    "EDIT_EQUIPMENT", "EDIT_WORK_ORDER", "EDIT_REPAIR_REQUEST" ->
                    importantActions.start(userId, cmd);
            case "DRAFT_FIELDS" -> pendingService.current(userId) != null
                    ? importantActions.continueDraft(userId, cmd, raw)
                    : reply("این فیلدها برای کدام فرمان است؟ اول فرمان را کامل بگو؛ "
                            + "مثلاً «دستگاه جدید بساز» یا «کاربر جدید بساز».", List.of());
            case "CREATE_WORK_ORDER" -> createWorkOrder(userId, raw, cmd);
            case "CREATE_REPAIR_REQUEST" -> createRepairRequest(userId, raw, cmd);
            case "LIST_REPAIR_REQUESTS" -> listRepairRequests();
            case "LIST_OPEN_WORK_ORDERS" -> listOpenWorkOrders();
            case "UPDATE_WORK_ORDER_STATUS" -> importantActions.start(userId, cmd);
            case "LIST_EQUIPMENT" -> listEquipment();
            case "EQUIPMENT_INFO" -> equipmentInfo(userId, cmd);
            case "LIST_OVERDUE_PM" -> listPm(tools.listOverduePm(), true);
            case "LIST_UPCOMING_PM" -> listPm(tools.listUpcomingPm(), false);
            case "ACCREDITATION_REPORT" -> reply(tools.getAccreditationSummary(), List.of(
                    new AssistantDtos.ChatAction("report", "مشاهده گزارش کامل", null, null)));
            case "LIST_FAILURE_RISK" -> reply(tools.listFailureRisk(), List.of(
                    new AssistantDtos.ChatAction("prediction", "مشاهده پیش‌بینی خرابی", null, null)));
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
            pendingService.remember(userId, eq.id(), wo.id(), null);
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
            pendingService.remember(userId, eq.id(), null, request.id());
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

    private AssistantDtos.ChatResponse equipmentInfo(Long userId, ParsedCommand cmd) {
        String query = cmd.equipmentQuery();
        if ((query == null || query.isBlank()) && cmd.isReference()) {
            var context = pendingService.context(userId);
            if (context != null && context.getLastEquipmentId() != null) {
                EquipmentDtos.Response e = tools.equipmentById(context.getLastEquipmentId());
                if (e != null) {
                    return reply(tools.getEquipmentInfo(e.id()),
                            List.of(new AssistantDtos.ChatAction(
                                    "equipment", "مشاهده پرونده کامل تجهیز", null, e.id())));
                }
            }
            return reply("«همون» یعنی کدام دستگاه؟ اسم یا کدش را بگو.", List.of());
        }
        EquipmentResolution resolution = resolveEquipment(query,
                "اطلاعات کدوم دستگاه رو می‌خوای؟ اسم یا کدش رو بگو؛ مثلاً «اطلاعات مانیتور رو بگو».");
        if (resolution.error() != null) {
            return resolution.error();
        }
        EquipmentDtos.Response e = resolution.equipment();
        pendingService.remember(userId, e.id(), null, null);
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

    private AssistantDtos.ChatResponse reply(String text, List<AssistantDtos.ChatAction> actions) {
        return new AssistantDtos.ChatResponse(text, actions == null ? List.of() : actions);
    }
}
