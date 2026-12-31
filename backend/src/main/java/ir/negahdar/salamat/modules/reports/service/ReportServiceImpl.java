package ir.negahdar.salamat.modules.reports.service;

import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.contract.model.ContractStatus;
import ir.negahdar.salamat.modules.contract.model.RecallStatus;
import ir.negahdar.salamat.modules.contract.repository.RecallRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractRepository;
import ir.negahdar.salamat.modules.planned.model.DeviceRiskClass;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.model.RiskAssessment;
import ir.negahdar.salamat.modules.planned.repository.CalibrationRepository;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.planned.repository.RiskAssessmentRepository;
import ir.negahdar.salamat.modules.reports.web.ReportDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {

    /** دستور کارهای باز: هنوز بسته نشده‌اند */
    private static final List<WorkOrderStatus> OPEN_STATUSES = List.of(
            WorkOrderStatus.NEW, WorkOrderStatus.ASSIGNED, WorkOrderStatus.IN_PROGRESS,
            WorkOrderStatus.WAITING_PART, WorkOrderStatus.WAITING_DECISION,
            WorkOrderStatus.RETURNED);

    private final EquipmentRepository equipmentRepository;
    private final PmPlanRepository pmPlanRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final CalibrationRepository calibrationRepository;
    private final RecallRepository recallRepository;
    private final ServiceContractRepository serviceContractRepository;
    private final WorkOrderRepository workOrderRepository;

    public ReportServiceImpl(EquipmentRepository equipmentRepository,
                             PmPlanRepository pmPlanRepository,
                             RiskAssessmentRepository riskAssessmentRepository,
                             CalibrationRepository calibrationRepository,
                             RecallRepository recallRepository,
                             ServiceContractRepository serviceContractRepository,
                             WorkOrderRepository workOrderRepository) {
        this.equipmentRepository = equipmentRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.calibrationRepository = calibrationRepository;
        this.recallRepository = recallRepository;
        this.serviceContractRepository = serviceContractRepository;
        this.workOrderRepository = workOrderRepository;
    }

    @Override
    public ReportDtos.AccreditationPack getAccreditationPack() {
        LocalDate today = LocalDate.now();
        LocalDate in30 = today.plusDays(30);
        LocalDate in90 = today.plusDays(90);

        List<PmPlan> activePlans = pmPlanRepository.findAll().stream()
                .filter(PmPlan::isActive)
                .toList();

        // کلاس خطر/AEM هر دستگاه فقط با ارزیابی جاری‌اش شمرده می‌شود، نه همه سابقه.
        List<RiskAssessment> latestAssessments = latestAssessments();
        Map<String, Long> deviceRiskClassCounts = new LinkedHashMap<>();
        for (DeviceRiskClass deviceClass : DeviceRiskClass.values()) {
            deviceRiskClassCounts.put(deviceClass.name(), latestAssessments.stream()
                    .filter(r -> r.getDeviceRiskClass() == deviceClass).count());
        }

        return new ReportDtos.AccreditationPack(
                equipmentRepository.count(),
                groupBy(equipmentRepository.findAll(), e -> e.getStatus().name()),
                groupBy(latestAssessments, r -> r.getRiskClass().name()),
                deviceRiskClassCounts,
                groupBy(latestAssessments, r -> r.getAemDecision().name()),
                groupBy(calibrationRepository.findAll(), c -> c.getResult().name()),
                activePlans.size(),
                activePlans.stream()
                        .filter(p -> p.getNextDueDate() != null && p.getNextDueDate().isBefore(today))
                        .count(),
                activePlans.stream()
                        .filter(p -> p.getNextDueDate() != null
                                && !p.getNextDueDate().isBefore(today)
                                && !p.getNextDueDate().isAfter(in30))
                        .count(),
                // فراخوان‌های باز (گام ۹؛ بسته‌شده‌ها شمرده نمی‌شوند)
                recallRepository.countByStatus(RecallStatus.OPEN),
                serviceContractRepository.findAll().stream()
                        .filter(c -> c.getStatus() == ContractStatus.ACTIVE
                                && c.getEndDate() != null
                                && !c.getEndDate().isBefore(today)
                                && !c.getEndDate().isAfter(in90))
                        .count(),
                groupBy(workOrderRepository.findAll().stream()
                                .filter(w -> OPEN_STATUSES.contains(w.getStatus()))
                                .toList(),
                        w -> w.getStatus().name())
        );
    }

    @Override
    public String getAccreditationCsv() {
        ReportDtos.AccreditationPack pack = getAccreditationPack();
        StringBuilder sb = new StringBuilder();
        // BOM برای UTF-8: بدون آن، اکسل ویندوز فایل را ANSI می‌خواند و فارسی «؟» می‌شود.
        sb.append('\uFEFF');
        sb.append("بخش,کلید,مقدار\n");
        row(sb, "کلی", "تجهیزات (کل)", pack.equipmentTotal());
        row(sb, "کلی", "برنامه‌های PM فعال", pack.pmTotal());
        row(sb, "کلی", "برنامه‌های PM سررسیدشده", pack.pmOverdue());
        row(sb, "کلی", "برنامه‌های PM سررسید در ۳۰ روز آینده", pack.pmDueIn30Days());
        row(sb, "کلی", "فراخوان‌های باز", pack.openRecalls());
        row(sb, "کلی", "قراردادهای منقضی در ۹۰ روز آینده", pack.contractsExpiringIn90Days());
        mapRows(sb, "وضعیت تجهیزات", pack.equipmentByStatus());
        mapRows(sb, "سطح خطر AEM", pack.riskClassCounts());
        pack.deviceRiskClassCounts().forEach((key, value) -> row(sb,
                "کلاس خطر دستگاه", DeviceRiskClass.valueOf(key).labelFa(), value));
        mapRows(sb, "تصمیم AEM", pack.aemDecisionCounts());
        mapRows(sb, "نتیجه کالیبراسیون", pack.calibrationResults());
        mapRows(sb, "دستور کار باز بر اساس وضعیت", pack.openWorkOrdersByStatus());
        return sb.toString();
    }

    /** ارزیابی جاری هر دستگاه: تازه‌ترین سطر آن. */
    private List<RiskAssessment> latestAssessments() {
        Map<Long, RiskAssessment> latest = new LinkedHashMap<>();
        for (RiskAssessment assessment : riskAssessmentRepository
                .findAllByOrderByAssessedAtDescIdDesc()) {
            latest.putIfAbsent(assessment.getEquipment().getId(), assessment);
        }
        return List.copyOf(latest.values());
    }

    private void mapRows(StringBuilder sb, String section, Map<String, Long> values) {
        values.forEach((key, value) -> row(sb, section, key, value));
    }

    private void row(StringBuilder sb, String section, String key, long value) {
        sb.append(escape(section)).append(',')
                .append(escape(key)).append(',')
                .append(value).append('\n');
    }

    /** در CSV اگر فیلدی ویرگول، نقل‌قول یا خط جدید دارد، داخل "..." می‌آید و " دو برابر می‌شود. */
    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static <T> Map<String, Long> groupBy(List<T> items, Function<T, String> keyFn) {
        return items.stream()
                .collect(Collectors.groupingBy(keyFn, TreeMap::new, Collectors.counting()));
    }
}
