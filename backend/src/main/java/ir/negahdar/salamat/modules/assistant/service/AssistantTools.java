package ir.negahdar.salamat.modules.assistant.service;

import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.equipment.service.EquipmentService;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.planned.service.PmPlanService;
import ir.negahdar.salamat.modules.prediction.service.PredictionService;
import ir.negahdar.salamat.modules.prediction.web.PredictionDtos;
import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import ir.negahdar.salamat.modules.reports.service.ReportService;
import ir.negahdar.salamat.modules.reports.web.ReportDtos;
import ir.negahdar.salamat.modules.unplanned.service.RepairRequestService;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

/**
 * ابزارهای دستیار هوشمند؛ هر متد یک ابزار Spring AI ({@code @Tool}) است که
 * مدل زبانی (OpenAI) می‌تواند آن را فراخوانی کند.
 *
 * دو چیز از ThreadLocal خوانده می‌شود تا مدل نتواند آن‌ها را از خودش بسازد:
 * کاربر جاری (شناسه واقعی از توکن JWT می‌آید) و فهرست اقدام‌های انجام‌شده
 * (دکمه‌های «مشاهده» در چت فرانت‌اند).
 */
@Service
public class AssistantTools {

    private static final Map<String, String> EQ_STATUS_FA = Map.of(
            "ACTIVE", "فعال",
            "IN_USE", "در حال استفاده",
            "UNDER_MAINTENANCE", "در حال تعمیر",
            "OUT_OF_SERVICE", "خارج از سرویس",
            "MISSING", "پیدا نشد",
            "UNABLE_TO_LOCATE", "UTL — پیدا نشد",
            "SCRAPPED", "اسقاط‌شده");

    private static final ThreadLocal<Long> CURRENT_USER = new ThreadLocal<>();
    private static final ThreadLocal<List<AssistantDtos.ChatAction>> RECORDED = new ThreadLocal<>();

    private final EquipmentService equipmentService;
    private final RepairRequestService repairRequestService;
    private final WorkOrderService workOrderService;
    private final ReportService reportService;
    private final PmPlanService pmPlanService;
    private final PredictionService predictionService;

    public AssistantTools(EquipmentService equipmentService,
                          RepairRequestService repairRequestService,
                          WorkOrderService workOrderService,
                          ReportService reportService,
                          PmPlanService pmPlanService,
                          PredictionService predictionService) {
        this.equipmentService = equipmentService;
        this.repairRequestService = repairRequestService;
        this.workOrderService = workOrderService;
        this.reportService = reportService;
        this.pmPlanService = pmPlanService;
        this.predictionService = predictionService;
    }

    /** کاربر جاری برای این فراخوانی (از JWT)؛ مدل هرگز آن را نمی‌فرستد. */
    public void setCurrentUser(Long userId) {
        CURRENT_USER.set(userId);
    }

    public void clearCurrentUser() {
        CURRENT_USER.remove();
    }

    /** شروع ثبت اقدام‌ها برای یک پیام چت. */
    public void startRecording() {
        RECORDED.set(new ArrayList<>());
    }

    /** اقدام‌های ثبت‌شده را برمی‌گرداند (کپی). */
    public List<AssistantDtos.ChatAction> takeActions() {
        List<AssistantDtos.ChatAction> actions = RECORDED.get();
        return actions == null ? List.of() : List.copyOf(actions);
    }

    public void clearRecording() {
        RECORDED.remove();
    }

    private void record(AssistantDtos.ChatAction action) {
        List<AssistantDtos.ChatAction> actions = RECORDED.get();
        if (actions != null) {
            actions.add(action);
        }
    }

    @Tool(description = "جستجوی تجهیز با نام، کد یا شماره سریال؛ فهرست تجهیزات پیدا شده را برمی‌گرداند")
    public List<EquipmentDtos.Response> searchEquipment(
            @ToolParam(description = "نام یا کد یا شماره سریال تجهیز") String query) {
        return equipmentService.search(query);
    }

    @Tool(description = "اطلاعات کامل یک تجهیز با شناسه آن؛ نام، کد، وضعیت، دسته، مدل و مکان را برمی‌گرداند")
    public String getEquipmentInfo(
            @ToolParam(description = "شناسه عددی تجهیز") Long equipmentId) {
        EquipmentDtos.Response e = equipmentService.getById(equipmentId);
        String status = e.status() == null ? "نامشخص"
                : EQ_STATUS_FA.getOrDefault(e.status().name(), e.status().name());
        String text = "«" + e.name() + "»\n"
                + "کد: " + e.code() + "\n"
                + "وضعیت: " + status + "\n"
                + (e.categoryName() != null ? "دسته: " + e.categoryName() + "\n" : "")
                + (e.model() != null ? "مدل: " + e.model() + "\n" : "")
                + (e.locationName() != null ? "مکان: " + e.locationName() : "");
        record(new AssistantDtos.ChatAction(
                "equipment", "مشاهده پرونده کامل تجهیز", null, e.id()));
        return text.strip();
    }

    @Tool(description = "صدور دستور کار برای یک تجهیز؛ درخواست تعمیر ثبت و بلافاصله به دستور کار تبدیل می‌شود")
    public WorkOrderDtos.Response createWorkOrderForEquipment(
            @ToolParam(description = "شناسه عددی تجهیز") Long equipmentId,
            @ToolParam(description = "شرح خرابی یا خواسته کاربر", required = false) String description) {
        Long requesterId = CURRENT_USER.get();
        if (requesterId == null) {
            throw new IllegalStateException("کاربر جاری مشخص نیست");
        }
        // شدت فقط FULL_STOP/DEGRADED/TOLERABLE است؛ TOLERABLE در تبدیل
        // به دستور کار، اولویت MEDIUM می‌گیرد. ("MEDIUM" اینجا خطا می‌داد.)
        RepairRequestDtos.Response request = repairRequestService.create(
                new RepairRequestDtos.Create(
                        equipmentId, requesterId,
                        null, null, null, null,
                        "TOLERABLE",
                        description == null || description.isBlank()
                                ? "درخواست ثبت‌شده از طریق دستیار هوشمند"
                                : description));
        WorkOrderDtos.Response wo = repairRequestService.convertToWorkOrder(request.id());
        record(new AssistantDtos.ChatAction(
                "work-order", "مشاهده دستور کار", wo.id(), equipmentId));
        return wo;
    }

    @Tool(description = "خلاصه گزارش اعتباربخشی بیمارستان؛ تعداد تجهیزات، دستور کارهای باز، سرویس‌های سررسیدگذشته و موارد دیگر")
    public String getAccreditationSummary() {
        ReportDtos.AccreditationPack pack = reportService.getAccreditationPack();
        long openWorkOrders = pack.openWorkOrdersByStatus().values().stream()
                .mapToLong(Long::longValue).sum();
        record(new AssistantDtos.ChatAction(
                "report", "مشاهده گزارش کامل", null, null));
        return "گزارش اعتباربخشی:\n"
                + "تجهیزات (کل): " + pack.equipmentTotal() + "\n"
                + "دستور کارهای باز: " + openWorkOrders + "\n"
                + "برنامه‌های PM فعال: " + pack.pmTotal() + "\n"
                + "سرویس‌های سررسید گذشته: " + pack.pmOverdue() + "\n"
                + "سرویس سررسید در ۳۰ روز آینده: " + pack.pmDueIn30Days() + "\n"
                + "فراخوان‌های باز: " + pack.openRecalls() + "\n"
                + "قراردادهای منقضی در ۹۰ روز آینده: " + pack.contractsExpiringIn90Days();
    }

    @Tool(description = "فهرست دستور کارهای باز؛ انجام‌شده و بسته‌شده در آن نیست")
    public List<WorkOrderDtos.Response> listOpenWorkOrders() {
        List<WorkOrderDtos.Response> open = workOrderService.list(null, null).stream()
                .filter(w -> !WorkOrderStatus.DONE.name().equals(w.status())
                        && !WorkOrderStatus.CLOSED.name().equals(w.status()))
                .toList();
        record(new AssistantDtos.ChatAction(
                "work-order", "مشاهده دستور کارها", null, null));
        return open;
    }

    @Tool(description = "برنامه‌های سرویس دوره‌ای فعال که سررسیدشان گذشته است")
    public List<PmPlanDtos.Response> listOverduePm() {
        LocalDate today = LocalDate.now();
        return pmPlanService.listAll().stream()
                .filter(p -> p.active()
                        && p.nextDueDate() != null
                        && p.nextDueDate().isBefore(today))
                .sorted(Comparator.comparing(PmPlanDtos.Response::nextDueDate))
                .toList();
    }

    @Tool(description = "ثبت درخواست تعمیر برای یک تجهیز، بدون تبدیل خودکار به دستور کار")
    public RepairRequestDtos.Response createRepairRequestForEquipment(
            @ToolParam(description = "شناسه عددی تجهیز") Long equipmentId,
            @ToolParam(description = "شرح خرابی یا خواسته کاربر", required = false) String description) {
        Long requesterId = CURRENT_USER.get();
        if (requesterId == null) {
            throw new IllegalStateException("کاربر جاری مشخص نیست");
        }
        RepairRequestDtos.Response request = repairRequestService.create(
                new RepairRequestDtos.Create(
                        equipmentId, requesterId,
                        null, null, null, null,
                        "TOLERABLE",
                        description == null || description.isBlank()
                                ? "درخواست ثبت‌شده از طریق دستیار هوشمند"
                                : description));
        record(new AssistantDtos.ChatAction(
                "repair-request", "مشاهده درخواست تعمیر", null, equipmentId, request.id()));
        return request;
    }

    @Tool(description = "فهرست همه درخواست‌های تعمیر ثبت‌شده")
    public List<RepairRequestDtos.Response> listRepairRequests() {
        List<RepairRequestDtos.Response> requests = repairRequestService.listAll();
        record(new AssistantDtos.ChatAction(
                "repair-request", "مشاهده درخواست‌های تعمیر", null, null, null));
        return requests;
    }

    @Tool(description = "فهرست همه تجهیزات بیمارستان")
    public List<EquipmentDtos.Response> listEquipment() {
        List<EquipmentDtos.Response> equipment = equipmentService.listAll();
        record(new AssistantDtos.ChatAction(
                "equipment-list", "مشاهده فهرست تجهیزات", null, null));
        return equipment;
    }

    /**
     * تغییر وضعیت دستور کار عمداً ابزار مدل زبانی نیست (گام ۱۸): وضعیت
     * از مسیر فرمان فارسی با پیش‌نمایش و تأیید کاربر عوض می‌شود تا مدل
     * نتواند بدون تأیید رکورد را تغییر دهد. این متد فقط برای اجرای
     * داخلی جاوا نگه داشته شده است.
     */
    public String updateWorkOrderStatus(
            @ToolParam(description = "شماره دستور کار، مثل WO-0006") String workOrderNo,
            @ToolParam(description = "وضعیت مقصد به انگلیسی، مثل IN_PROGRESS") String targetStatus,
            @ToolParam(description = "ساعت کارکرد هنگام انجام‌شده، اگر کاربر گفته باشد",
                    required = false) Double laborHours) {
        WorkOrderDtos.Response order = findWorkOrderByNo(workOrderNo);
        if (order == null) {
            return "دستور کاری با شماره «" + workOrderNo + "» پیدا نکردم.";
        }
        try {
            WorkOrderDtos.Response updated = changeWorkOrderStatus(order, targetStatus, laborHours);
            record(new AssistantDtos.ChatAction(
                    "work-order", "مشاهده دستور کار", updated.id(), updated.equipmentId()));
            return "وضعیت دستور کار " + updated.woNo() + " به «"
                    + workOrderStatusFa(updated.status()) + "» تغییر کرد.";
        } catch (IllegalStateException | IllegalArgumentException e) {
            return invalidTransitionMessage(order, targetStatus);
        }
    }

    /** دستگاه با شناسه؛ برای ارجاع «همون رو» در گفتگو. */
    public EquipmentDtos.Response equipmentById(Long equipmentId) {
        try {
            return equipmentService.getById(equipmentId);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** پیدا کردن دستور کار با شماره (WO-0006) یا شماره خالی (6). */
    public WorkOrderDtos.Response findWorkOrderByNo(String workOrderNo) {
        if (workOrderNo == null || workOrderNo.isBlank()) {
            return null;
        }
        String wanted = workOrderNo.trim().toUpperCase();
        return workOrderService.list(null, null).stream()
                .filter(w -> wanted.equalsIgnoreCase(w.woNo())
                        || wanted.equals(String.valueOf(w.id())))
                .findFirst()
                .orElse(null);
    }

    /**
     * تغییر وضعیت با سرویس موجود؛ برای DONE اگر ساعت کارکرد گفته شده باشد
     * نتیجه کار هم ثبت می‌شود، وگرنه فقط وضعیت عوض می‌شود.
     */
    public WorkOrderDtos.Response changeWorkOrderStatus(
            WorkOrderDtos.Response order, String targetStatus, Double laborHours) {
        if (WorkOrderStatus.DONE.name().equals(targetStatus) && laborHours != null) {
            return workOrderService.complete(order.id(), new WorkOrderDtos.Complete(
                    BigDecimal.valueOf(laborHours), LocalDateTime.now(), null,
                    "ثبت‌شده از طریق دستیار هوشمند"));
        }
        return workOrderService.updateStatus(order.id(), targetStatus);
    }

    /** پیام فارسی روشن برای گذر وضعیت نامعتبر. */
    public String invalidTransitionMessage(WorkOrderDtos.Response order, String targetStatus) {
        return "نمی‌شود دستور کار " + order.woNo() + " را از وضعیت «"
                + workOrderStatusFa(order.status()) + "» مستقیم به «"
                + workOrderStatusFa(targetStatus) + "» برد؛ "
                + "ترتیب وضعیت‌ها باید رعایت شود (جدید ← ارجاع‌شده ← در حال انجام ← انجام‌شده، "
                + "در انتظار تأیید بخش ← بسته‌شده با تأیید بخش)؛ بستن کار انجام‌شده فقط با "
                + "تأیید تحویل و امضای بخش درخواست‌کننده در صفحه دستور کار ممکن است.";
    }

    public String workOrderStatusFa(String status) {
        return Map.of(
                "NEW", "جدید",
                "ASSIGNED", "ارجاع‌شده",
                "IN_PROGRESS", "در حال انجام",
                "WAITING_PART", "در انتظار قطعه",
                "WAITING_DECISION", "در انتظار تصمیم",
                "DONE", "انجام‌شده، در انتظار تأیید بخش",
                "RETURNED", "برگشت برای اصلاح",
                "CLOSED", "بسته‌شده").getOrDefault(status, status);
    }

    @Tool(description = "برنامه‌های سرویس دوره‌ای فعال که در ۳۰ روز آینده سررسید می‌شوند")
    public List<PmPlanDtos.Response> listUpcomingPm() {
        LocalDate today = LocalDate.now();
        return pmPlanService.listAll().stream()
                .filter(p -> p.active()
                        && p.nextDueDate() != null
                        && !p.nextDueDate().isBefore(today)
                        && !p.nextDueDate().isAfter(today.plusDays(30)))
                .sorted(Comparator.comparing(PmPlanDtos.Response::nextDueDate))
                .toList();
    }

    /** راهنمای کارهایی که دستیار می‌تواند انجام دهد. */
    @Tool(description = "دستگاه‌های در خطر خرابی و پرخرابی با امتیاز و سطح خطر و دلیل، از پیش‌بینی خرابی روی داده واقعی")
    public String listFailureRisk() {
        List<PredictionDtos.Row> rows = predictionService.topRisk(8);
        if (rows.isEmpty()) {
            return "دستگاهی برای پیش‌بینی خرابی ثبت نشده است.";
        }
        StringBuilder text = new StringBuilder(
                "دستگاه‌های در خطر خرابی (امتیاز از ۱۰۰):\n");
        for (PredictionDtos.Row row : rows) {
            text.append("• ").append(row.name()).append(" (")
                    .append(row.code()).append(") — امتیاز ")
                    .append(row.score()).append("، سطح ")
                    .append(row.levelLabel())
                    .append("، خرابی ۱۲ ماه اخیر ")
                    .append(row.failures12());
            if (!row.reasons().isEmpty()) {
                text.append("؛ ").append(row.reasons().get(0));
            }
            text.append("\n");
        }
        text.append("امتیاز قاعده‌محور روی داده واقعی برنامه است و "
                + "جزئیات و پیشنهاد اقدام در صفحه «پیش‌بینی خرابی» "
                + "دیده می‌شود.");
        return text.toString();
    }

    public String helpText() {
        return "کارهایی که می‌توانم انجام دهم:\n"
                + "• صدور دستور/حکم کار: «برای ونتیلاتور ICU حکم کار بزن»\n"
                + "• ثبت درخواست تعمیر: «برای مانیتور درخواست تعمیر ثبت کن»\n"
                + "• ساخت دستگاه (با پیش‌نمایش و تایید): «دستگاه جدید بساز: نام مانیتور تست، دسته مانیتورینگ، محل ICU، سازنده Philips، مدل MX500، سریال SN-123»\n"
                + "• ساخت کاربر (فقط مدیر سیستم، رمز در چت نشان داده نمی‌شود): «کاربر جدید بساز: نام رضا احمدی، نام کاربری reza.ahmadi، نقش تکنسین، بخش ICU، تلفن 09123456789»\n"
                + "• تخصیص دستور کار: «دستور کار WO-0007 رو به محمد کریمی تخصیص بده»\n"
                + "• تبدیل درخواست: «درخواست REQ-0001 رو با اولویت بالا به دستور کار تبدیل کن و به محمد کریمی ارجاع بده»\n"
                + "• رد درخواست: «درخواست REQ-0005 رو رد کن، دلیل: تکراری است»\n"
                + "• ویرایش رکورد (با پیش‌نمایش و تایید): «محل مانیتور علائم حیاتی رو به CCU تغییر بده» / «اولویت دستور کار WO-0007 رو بالا کن» / «شدت درخواست REQ-0001 رو بحرانی کن»\n"
                + "• تغییر وضعیت دستور کار: «دستور کار WO-0006 رو شروع کن» (اول پیش‌نمایش، بعد «تایید کن»)\n"
                + "• ارجاع به همان رکورد قبلی: «همون رو شروع کن» / «محل همون رو CCU کن»\n"
                + "• فهرست درخواست‌های تعمیر: «درخواست‌های تعمیر رو نشون بده»\n"
                + "• دستور کارهای باز: «دستور کارهای باز چیه؟»\n"
                + "• اطلاعات و فهرست تجهیزات: «اطلاعات مانیتور رو بگو» / «لیست تجهیزات رو بگو»\n"
                + "• سرویس‌های عقب‌افتاده و نزدیک: «کدوم سرویس‌ها سررسیدشون گذشته؟» / «سرویس‌های نزدیک رو نشون بده»\n"
                + "• گزارش اعتباربخشی: «گزارش اعتباربخشی رو نشون بده»\n"
                + "• دستگاه‌های در خطر خرابی: «کدام دستگاه‌ها در خطر خرابی‌اند؟»\n"
                + "اقدام مهم اول پیش‌نمایش می‌شود و تا «تایید کن» نگویی اجرا نمی‌شود؛ حذف و رمز عبور از چت انجام نمی‌شود.";
    }
}
