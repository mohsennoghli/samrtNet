package ir.negahdar.salamat.modules.assistant.service;

import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.equipment.service.EquipmentService;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.planned.service.PmPlanService;
import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import ir.negahdar.salamat.modules.reports.service.ReportService;
import ir.negahdar.salamat.modules.reports.web.ReportDtos;
import ir.negahdar.salamat.modules.unplanned.service.RepairRequestService;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import java.time.LocalDate;
import java.util.ArrayList;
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
            "SCRAPPED", "اسقاط‌شده");

    private static final ThreadLocal<Long> CURRENT_USER = new ThreadLocal<>();
    private static final ThreadLocal<List<AssistantDtos.ChatAction>> RECORDED = new ThreadLocal<>();

    private final EquipmentService equipmentService;
    private final RepairRequestService repairRequestService;
    private final WorkOrderService workOrderService;
    private final ReportService reportService;
    private final PmPlanService pmPlanService;

    public AssistantTools(EquipmentService equipmentService,
                          RepairRequestService repairRequestService,
                          WorkOrderService workOrderService,
                          ReportService reportService,
                          PmPlanService pmPlanService) {
        this.equipmentService = equipmentService;
        this.repairRequestService = repairRequestService;
        this.workOrderService = workOrderService;
        this.reportService = reportService;
        this.pmPlanService = pmPlanService;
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
                .toList();
    }

    /** راهنمای کارهایی که دستیار می‌تواند انجام دهد. */
    public String helpText() {
        return "کارهایی که می‌توانم انجام دهم:\n"
                + "• صدور دستور کار: «برای ونتیلاتور ICU دستور کار بزن»\n"
                + "• گزارش اعتباربخشی: «گزارش اعتباربخشی رو نشون بده»\n"
                + "• دستور کارهای باز: «دستور کارهای باز چیه؟»\n"
                + "• سرویس‌های عقب‌افتاده: «کدوم سرویس‌ها سررسیدشون گذشته؟»\n"
                + "• اطلاعات تجهیز: «اطلاعات مانیتور بیمار رو بگو»";
    }
}
