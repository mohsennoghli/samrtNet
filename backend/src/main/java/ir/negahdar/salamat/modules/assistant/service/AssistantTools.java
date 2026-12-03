package ir.negahdar.salamat.modules.assistant.service;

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
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * ابزارهای دستیار هوشمند؛ هر متد یک «ابزار» است که دستیار می‌تواند آن را فراخوانی کند.
 *
 * معماری آماده Spring AI است: وقتی مدل زبانی انتخاب شد، همین متدها با
 * {@code @Tool} به ChatClient وصل می‌شوند و مفسر قانون‌محور فعلی
 * (AssistantServiceImpl) با مدل جایگزین می‌شود؛ امضای ابزارها عوض نمی‌شود.
 */
@Service
public class AssistantTools {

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

    /** جستجوی تجهیز با نام/کد/سریال. */
    public List<EquipmentDtos.Response> searchEquipment(String query) {
        return equipmentService.search(query);
    }

    /**
     * صدور دستور کار برای یک تجهیز؛ از مسیر فاز ۱ می‌رود:
     * درخواست تعمیر ثبت و بلافاصله به دستور کار تبدیل می‌شود.
     */
    public WorkOrderDtos.Response createWorkOrderForEquipment(
            Long equipmentId, Long requesterId, String description) {
        // شدت فقط FULL_STOP/DEGRADED/TOLERABLE است؛ TOLERABLE در تبدیل
        // به دستور کار، اولویت MEDIUM می‌گیرد. ("MEDIUM" اینجا خطا می‌داد.)
        RepairRequestDtos.Response request = repairRequestService.create(
                new RepairRequestDtos.Create(
                        equipmentId, requesterId,
                        null, null, null, null,
                        "TOLERABLE", description));
        return repairRequestService.convertToWorkOrder(request.id());
    }

    /** خلاصه گزارش اعتباربخشی به‌صورت متن فارسی. */
    public String getAccreditationSummary() {
        ReportDtos.AccreditationPack pack = reportService.getAccreditationPack();
        long openWorkOrders = pack.openWorkOrdersByStatus().values().stream()
                .mapToLong(Long::longValue).sum();
        return "گزارش اعتباربخشی:\n"
                + "تجهیزات (کل): " + pack.equipmentTotal() + "\n"
                + "دستور کارهای باز: " + openWorkOrders + "\n"
                + "برنامه‌های PM فعال: " + pack.pmTotal() + "\n"
                + "سرویس‌های سررسید گذشته: " + pack.pmOverdue() + "\n"
                + "سرویس سررسید در ۳۰ روز آینده: " + pack.pmDueIn30Days() + "\n"
                + "فراخوان‌های باز: " + pack.openRecalls() + "\n"
                + "قراردادهای منقضی در ۹۰ روز آینده: " + pack.contractsExpiringIn90Days();
    }

    /** دستور کارهای باز (انجام‌شده و بسته‌شده کنار گذاشته می‌شوند). */
    public List<WorkOrderDtos.Response> listOpenWorkOrders() {
        return workOrderService.list(null, null).stream()
                .filter(w -> !WorkOrderStatus.DONE.name().equals(w.status())
                        && !WorkOrderStatus.CLOSED.name().equals(w.status()))
                .toList();
    }

    /** برنامه‌های سرویس دوره‌ای فعال که سررسیدشان گذشته است. */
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
