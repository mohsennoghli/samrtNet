package ir.negahdar.salamat.modules.lifecycle.service;

import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipment;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractEquipmentRepository;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.inventory.model.PartEquipment;
import ir.negahdar.salamat.modules.inventory.repository.PartEquipmentRepository;
import ir.negahdar.salamat.modules.lifecycle.model.LifecycleDecision;
import ir.negahdar.salamat.modules.lifecycle.model.LifecycleDecisionType;
import ir.negahdar.salamat.modules.lifecycle.repository.LifecycleDecisionRepository;
import ir.negahdar.salamat.modules.lifecycle.web.LifecycleDtos;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.planned.model.RiskAssessment;
import ir.negahdar.salamat.modules.planned.repository.RiskAssessmentRepository;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPart;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderPartRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * پیاده‌سازی گام ۱۵. هزینه انباشته هر دستگاه از سه بخش ساخته می‌شود:
 * قطعات مصرفی روی دستور کارها خالص از برگشت (گام ۱۴)، اجرت ثبت‌شده
 * روی دستور کارها و سهم قرارداد سرویس (گام ۱۰؛ سهم دستی یا تقسیم
 * مساوی، قرارداد فسخ‌شده به نسبت مدت اجراشده). هزینه ۱۲ ماه اخیر
 * قطعه و اجرت از تاریخ دستور کار و سهم قرارداد به نسبت روزهای
 * هم‌پوشانی قرارداد با ۱۲ ماه اخیر حساب می‌شود. خرابی یعنی دستور
 * کار تعمیری و زمان خواب از downtime ثبت‌شده همان دستور کارهاست.
 * قطعه کمیاب از قطعات مرتبط زیر حداقل انبار (گام ۱۴) و هم‌مدل‌ها از
 * سازنده+مدل+دسته (گام ۱۳) می‌آیند و اسقاط/UTL با گام ۱۲ هماهنگ
 * است. پیشنهاد در LifecycleScoring شفاف حساب می‌شود و تصمیم مدیر
 * جدا ثبت می‌شود.
 */
@Service
@Transactional
public class LifecycleServiceImpl implements LifecycleService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "lifecycle:manage",
            "work_order:manage");
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final ServiceContractEquipmentRepository contractEquipmentRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final PartEquipmentRepository partEquipmentRepository;
    private final LifecycleDecisionRepository decisionRepository;
    private final UserRepository userRepository;

    public LifecycleServiceImpl(
            EquipmentRepository equipmentRepository,
            WorkOrderRepository workOrderRepository,
            WorkOrderPartRepository workOrderPartRepository,
            ServiceContractEquipmentRepository contractEquipmentRepository,
            RiskAssessmentRepository riskAssessmentRepository,
            PartEquipmentRepository partEquipmentRepository,
            LifecycleDecisionRepository decisionRepository,
            UserRepository userRepository) {
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.contractEquipmentRepository = contractEquipmentRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.partEquipmentRepository = partEquipmentRepository;
        this.decisionRepository = decisionRepository;
        this.userRepository = userRepository;
    }

    // ---------- گزینه‌ها و گزارش ----------

    @Override
    @Transactional(readOnly = true)
    public LifecycleDtos.Options options() {
        Map<Long, String> locations = new LinkedHashMap<>();
        for (Equipment equipment : equipmentRepository.findAll()) {
            if (equipment.getLocation() != null) {
                locations.put(equipment.getLocation().getId(),
                        equipment.getLocation().getName());
            }
        }
        List<LifecycleDtos.LocationOption> locationOptions = locations
                .entrySet().stream()
                .map(e -> new LifecycleDtos.LocationOption(e.getKey(),
                        e.getValue()))
                .sorted(Comparator.comparing(
                        LifecycleDtos.LocationOption::name))
                .toList();
        List<LifecycleDtos.RecommendationOption> recommendations =
                List.of(LifecycleDecisionType.values()).stream()
                        .map(t -> new LifecycleDtos.RecommendationOption(
                                t.name(), t.labelFa()))
                        .toList();
        return new LifecycleDtos.Options(locationOptions, recommendations,
                List.of("CLASS_I", "CLASS_IIA", "CLASS_IIB", "CLASS_III"));
    }

    @Override
    @Transactional(readOnly = true)
    public LifecycleDtos.Report report(String recommendation,
                                       Long locationId, String riskClass,
                                       String q) {
        List<LifecycleDtos.Row> all = allRows();
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<LifecycleDtos.Row> rows = all.stream()
                .filter(r -> recommendation == null
                        || recommendation.isBlank()
                        || recommendation.trim().equalsIgnoreCase(
                                r.recommendation()))
                .filter(r -> locationId == null
                        || locationId.equals(r.locationId()))
                .filter(r -> riskClass == null || riskClass.isBlank()
                        || riskClass.trim().equalsIgnoreCase(
                                r.riskClass() == null ? "" : r.riskClass()))
                .filter(r -> needle.isEmpty()
                        || contains(r.code(), needle)
                        || contains(r.name(), needle)
                        || contains(r.model(), needle)
                        || contains(r.manufacturerName(), needle)
                        || contains(r.locationName(), needle))
                .toList();
        return new LifecycleDtos.Report(stats(all), rows);
    }

    @Override
    @Transactional(readOnly = true)
    public LifecycleDtos.Detail detail(Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه پیدا نشد."));
        return detailOf(equipment, buildContext());
    }

    @Override
    public LifecycleDtos.Detail updateSettings(
            Long equipmentId, LifecycleDtos.SettingsRequest dto) {
        requireManage();
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه پیدا نشد."));
        equipment.setPurchasePrice(moneyOrNull(dto.purchasePrice()));
        equipment.setExpectedLifeYears(dto.expectedLifeYears());
        equipment.setReplacementCostEstimate(
                moneyOrNull(dto.replacementCost()));
        equipmentRepository.save(equipment);
        return detailOf(equipment, buildContext());
    }

    @Override
    public LifecycleDtos.Detail addDecision(
            Long equipmentId, LifecycleDtos.DecisionRequest dto) {
        requireManage();
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه پیدا نشد."));
        LifecycleDecisionType decision;
        try {
            decision = LifecycleDecisionType.valueOf(
                    dto.decision().trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "تصمیم نامعتبر است: " + dto.decision());
        }
        Context context = buildContext();
        LifecycleDtos.Row row = toRow(equipment, context);
        LifecycleDecision record = new LifecycleDecision();
        record.setEquipment(equipment);
        record.setDecision(decision);
        record.setSuggestedDecision(
                LifecycleDecisionType.valueOf(row.recommendation()));
        record.setReason(dto.reason().trim());
        record.setDecidedBy(currentUser());
        record.setDecidedAt(LocalDateTime.now());
        decisionRepository.save(record);
        return detailOf(equipment, buildContext());
    }

    // ---------- ساخت ردیف‌ها ----------

    /** داده‌های تجمیعی همه دستگاه‌ها برای یک بار محاسبه. */
    private record Context(
            LocalDate today,
            Map<Long, List<WorkOrder>> workOrdersByEquipment,
            Map<Long, BigDecimal> partsCostByWorkOrder,
            Map<Long, List<LifecycleDtos.ContractShare>> contractShares,
            Map<Long, Boolean> activeContract,
            Map<Long, RiskAssessment> riskByEquipment,
            Map<Long, List<String>> lowStockByEquipment,
            Map<Long, Integer> sameModelCount,
            Map<Long, List<LifecycleDecision>> decisionsByEquipment) {
    }

    private Context buildContext() {
        LocalDate today = LocalDate.now();
        Map<Long, List<WorkOrder>> workOrders = new HashMap<>();
        for (WorkOrder wo : workOrderRepository.findAll()) {
            workOrders.computeIfAbsent(wo.getEquipment().getId(),
                    k -> new ArrayList<>()).add(wo);
        }
        Map<Long, BigDecimal> partsByWo = new HashMap<>();
        for (WorkOrderPart part : workOrderPartRepository.findAll()) {
            partsByWo.merge(part.getWorkOrder().getId(), part.netCost(),
                    BigDecimal::add);
        }
        Map<Long, List<LifecycleDtos.ContractShare>> shares = new HashMap<>();
        Map<Long, Boolean> activeContract = new HashMap<>();
        Map<Long, List<ServiceContractEquipment>> byContract =
                new HashMap<>();
        for (ServiceContractEquipment item
                : contractEquipmentRepository.findAll()) {
            byContract.computeIfAbsent(item.getContract().getId(),
                    k -> new ArrayList<>()).add(item);
        }
        for (List<ServiceContractEquipment> items : byContract.values()) {
            ServiceContract contract = items.get(0).getContract();
            Map<Long, BigDecimal> shareAmounts = shareAmounts(contract,
                    items);
            for (ServiceContractEquipment item : items) {
                Long equipmentId = item.getEquipment().getId();
                BigDecimal share = shareAmounts.getOrDefault(equipmentId,
                        ZERO);
                BigDecimal effectiveShare = effectiveShare(contract, share,
                        today);
                shares.computeIfAbsent(equipmentId, k -> new ArrayList<>())
                        .add(new LifecycleDtos.ContractShare(
                                contract.getContractNo(),
                                contract.getTitle(),
                                contract.getVendorName(),
                                contract.getStatus().name(),
                                contract.getStatus().label(),
                                contract.getStartDate(),
                                contract.getEndDate(), money(effectiveShare),
                                money(last12Share(contract, share, today))));
                if (isActiveContract(contract, today)) {
                    activeContract.put(equipmentId, Boolean.TRUE);
                }
            }
        }
        Map<Long, RiskAssessment> risk = new HashMap<>();
        for (RiskAssessment assessment
                : riskAssessmentRepository
                        .findAllByOrderByAssessedAtDescIdDesc()) {
            risk.putIfAbsent(assessment.getEquipment().getId(), assessment);
        }
        Map<Long, List<String>> lowStock = new HashMap<>();
        for (PartEquipment link : partEquipmentRepository.findAll()) {
            if (link.getPart().isLowStock()) {
                lowStock.computeIfAbsent(link.getEquipment().getId(),
                        k -> new ArrayList<>())
                        .add(link.getPart().getName() + " ("
                                + link.getPart().getCode() + "، موجودی "
                                + link.getPart().getCurrentStock()
                                + " از حداقل "
                                + link.getPart().getMinStock() + ")");
            }
        }
        Map<String, Integer> groupSizes = new HashMap<>();
        List<Equipment> allEquipment = equipmentRepository.findAll();
        for (Equipment equipment : allEquipment) {
            groupSizes.merge(groupKey(equipment), 1, Integer::sum);
        }
        Map<Long, Integer> sameModel = new HashMap<>();
        for (Equipment equipment : allEquipment) {
            sameModel.put(equipment.getId(),
                    groupSizes.getOrDefault(groupKey(equipment), 1));
        }
        Map<Long, List<LifecycleDecision>> decisions = new HashMap<>();
        for (LifecycleDecision decision
                : decisionRepository.findAllByOrderByDecidedAtDescIdDesc()) {
            decisions.computeIfAbsent(decision.getEquipment().getId(),
                    k -> new ArrayList<>()).add(decision);
        }
        return new Context(today, workOrders, partsByWo, shares,
                activeContract, risk, lowStock, sameModel, decisions);
    }

    private List<LifecycleDtos.Row> allRows() {
        Context context = buildContext();
        return equipmentRepository.findAll().stream()
                .map(e -> toRow(e, context))
                .sorted(Comparator
                        .comparingInt(LifecycleDtos.Row::priorityScore)
                        .reversed()
                        .thenComparing(LifecycleDtos.Row::code))
                .toList();
    }

    private LifecycleDtos.Detail detailOf(Equipment equipment,
                                          Context context) {
        LifecycleDtos.Row row = toRow(equipment, context);
        List<LifecycleDtos.RepairCost> repairCosts = context
                .workOrdersByEquipment()
                .getOrDefault(equipment.getId(), List.of()).stream()
                .filter(wo -> wo.getType() == WorkOrderType.REPAIR)
                .sorted(Comparator.comparing(WorkOrder::getOpenedAt)
                        .reversed())
                .map(wo -> new LifecycleDtos.RepairCost(wo.getWoNo(),
                        wo.getStatus() == null ? null
                                : wo.getStatus().name(),
                        wo.getOpenedAt(), money(wo.getLaborCost()),
                        money(context.partsCostByWorkOrder()
                                .getOrDefault(wo.getId(), ZERO)),
                        wo.getDowntimeHours()))
                .toList();
        List<LifecycleDtos.DecisionItem> decisions = context
                .decisionsByEquipment()
                .getOrDefault(equipment.getId(), List.of()).stream()
                .map(this::toDecisionItem)
                .toList();
        return new LifecycleDtos.Detail(row,
                context.contractShares().getOrDefault(equipment.getId(),
                        List.of()),
                repairCosts, decisions);
    }

    private LifecycleDtos.Row toRow(Equipment equipment, Context context) {
        LocalDate today = context.today();
        LocalDateTime last12From = today.minusDays(365).atStartOfDay();
        LocalDateTime prev12From = today.minusDays(730).atStartOfDay();
        List<WorkOrder> workOrders = context.workOrdersByEquipment()
                .getOrDefault(equipment.getId(), List.of());
        BigDecimal partsCost = ZERO;
        BigDecimal laborCost = ZERO;
        BigDecimal last12Parts = ZERO;
        BigDecimal last12Labor = ZERO;
        BigDecimal downtime = ZERO;
        BigDecimal downtime12 = ZERO;
        int failuresTotal = 0;
        int failures12 = 0;
        int failuresPrev12 = 0;
        for (WorkOrder wo : workOrders) {
            BigDecimal woParts = context.partsCostByWorkOrder()
                    .getOrDefault(wo.getId(), ZERO);
            BigDecimal woLabor = wo.getLaborCost() == null ? ZERO
                    : wo.getLaborCost();
            partsCost = partsCost.add(woParts);
            laborCost = laborCost.add(woLabor);
            boolean inLast12 = wo.getOpenedAt() != null
                    && !wo.getOpenedAt().isBefore(last12From);
            if (inLast12) {
                last12Parts = last12Parts.add(woParts);
                last12Labor = last12Labor.add(woLabor);
            }
            if (wo.getType() == WorkOrderType.REPAIR) {
                failuresTotal++;
                if (inLast12) {
                    failures12++;
                } else if (wo.getOpenedAt() != null
                        && !wo.getOpenedAt().isBefore(prev12From)) {
                    failuresPrev12++;
                }
                if (wo.getDowntimeHours() != null) {
                    downtime = downtime.add(wo.getDowntimeHours());
                    if (inLast12) {
                        downtime12 = downtime12.add(wo.getDowntimeHours());
                    }
                }
            }
        }
        List<LifecycleDtos.ContractShare> shares = context.contractShares()
                .getOrDefault(equipment.getId(), List.of());
        BigDecimal contractCost = shares.stream()
                .map(LifecycleDtos.ContractShare::shareAmount)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal last12Contract = shares.stream()
                .map(LifecycleDtos.ContractShare::last12ShareAmount)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal accumulated = partsCost.add(laborCost).add(contractCost);
        BigDecimal last12 = last12Parts.add(last12Labor).add(last12Contract);
        Double ageYears = equipment.getPurchaseDate() == null ? null
                : Math.round(ChronoUnit.DAYS.between(
                        equipment.getPurchaseDate(), today) / 365.25 * 10.0)
                        / 10.0;
        RiskAssessment risk = context.riskByEquipment()
                .get(equipment.getId());
        String riskClass = risk == null
                || risk.getDeviceRiskClass() == null ? null
                : risk.getDeviceRiskClass().name();
        boolean warrantyActive = equipment.getWarrantyEnd() != null
                && !equipment.getWarrantyEnd().isBefore(today);
        boolean activeContract = context.activeContract()
                .getOrDefault(equipment.getId(), Boolean.FALSE);
        List<String> lowStockParts = context.lowStockByEquipment()
                .getOrDefault(equipment.getId(), List.of());
        int sameModelCount = context.sameModelCount()
                .getOrDefault(equipment.getId(), 1);
        LifecycleScoring.Result result = LifecycleScoring.evaluate(
                new LifecycleScoring.Input(
                        equipment.getStatus().name(), ageYears,
                        equipment.getExpectedLifeYears(),
                        equipment.getPurchasePrice(),
                        equipment.getReplacementCostEstimate(), accumulated,
                        last12, failuresTotal, failures12, failuresPrev12,
                        downtime12, riskClass,
                        risk == null ? null : risk.getRiskScore(),
                        warrantyActive, activeContract, lowStockParts,
                        sameModelCount));
        List<LifecycleDecision> decisions = context.decisionsByEquipment()
                .getOrDefault(equipment.getId(), List.of());
        return new LifecycleDtos.Row(equipment.getId(), equipment.getCode(),
                equipment.getName(),
                equipment.getManufacturer() == null ? null
                        : equipment.getManufacturer().getName(),
                equipment.getModel(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getId(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getName(),
                equipment.getStatus().name(),
                equipment.getStatus().label(), equipment.getPurchaseDate(),
                money(equipment.getPurchasePrice()),
                equipment.getExpectedLifeYears(),
                money(equipment.getReplacementCostEstimate()), ageYears,
                result.remainingLifeYears(), money(partsCost),
                money(laborCost), money(contractCost), money(accumulated),
                money(last12), money(last12Parts), money(last12Labor),
                money(last12Contract), result.ratioPurchasePct(),
                result.ratioReplacementPct(), result.last12RatioPct(),
                failuresTotal, failures12, failuresPrev12,
                result.trendLabel(), downtime, downtime12, riskClass,
                risk == null || risk.getDeviceRiskClass() == null ? null
                        : risk.getDeviceRiskClass().labelFa(),
                risk == null ? null : risk.getRiskScore(), warrantyActive,
                equipment.getWarrantyEnd(), activeContract, lowStockParts,
                sameModelCount, result.recommendation().name(),
                result.recommendation().labelFa(), result.priorityScore(),
                result.reasons(), result.explanation(),
                decisions.isEmpty() ? null
                        : toDecisionItem(decisions.get(0)));
    }

    private LifecycleDtos.Stats stats(List<LifecycleDtos.Row> rows) {
        int continueRepair = 0;
        int overhaul = 0;
        int replace = 0;
        int scrap = 0;
        int candidates = 0;
        BigDecimal accumulated = ZERO;
        BigDecimal last12 = ZERO;
        BigDecimal replacementBudget = ZERO;
        int withoutPurchasePrice = 0;
        int withoutReplacement = 0;
        int withoutLife = 0;
        for (LifecycleDtos.Row row : rows) {
            switch (row.recommendation()) {
                case "CONTINUE_REPAIR" -> continueRepair++;
                case "OVERHAUL" -> overhaul++;
                case "REPLACE" -> replace++;
                case "SCRAP" -> scrap++;
                default -> {
                }
            }
            if (!"CONTINUE_REPAIR".equals(row.recommendation())
                    && !"SCRAPPED".equals(row.status())) {
                candidates++;
            }
            accumulated = accumulated.add(row.accumulatedCost());
            last12 = last12.add(row.last12Cost());
            if ("REPLACE".equals(row.recommendation())
                    && row.replacementCost() != null) {
                replacementBudget = replacementBudget
                        .add(row.replacementCost());
            }
            if (row.purchasePrice() == null) {
                withoutPurchasePrice++;
            }
            if (row.replacementCost() == null) {
                withoutReplacement++;
            }
            if (row.expectedLifeYears() == null) {
                withoutLife++;
            }
        }
        return new LifecycleDtos.Stats(rows.size(), continueRepair, overhaul,
                replace, scrap, candidates, money(accumulated),
                money(last12), money(replacementBudget),
                (int) decisionRepository.count(), withoutPurchasePrice,
                withoutReplacement, withoutLife);
    }

    private LifecycleDtos.DecisionItem toDecisionItem(
            LifecycleDecision decision) {
        return new LifecycleDtos.DecisionItem(decision.getId(),
                decision.getDecision().name(),
                decision.getDecision().labelFa(),
                decision.getSuggestedDecision() == null ? null
                        : decision.getSuggestedDecision().name(),
                decision.getSuggestedDecision() == null ? null
                        : decision.getSuggestedDecision().labelFa(),
                decision.getReason(),
                decision.getDecidedBy() == null ? null
                        : decision.getDecidedBy().getFullName(),
                decision.getDecidedAt());
    }

    // ---------- سهم قرارداد ----------

    /**
     * سهم هر دستگاه از مبلغ قرارداد: سهم دستی همان است و باقی‌مانده
     * بین دستگاه‌های بدون سهم مساوی تقسیم می‌شود (همان قاعده گام ۱۰).
     */
    private static Map<Long, BigDecimal> shareAmounts(
            ServiceContract contract,
            List<ServiceContractEquipment> items) {
        Map<Long, BigDecimal> shares = new LinkedHashMap<>();
        BigDecimal allocatedSum = ZERO;
        List<ServiceContractEquipment> unallocated = new ArrayList<>();
        for (ServiceContractEquipment item : items) {
            if (item.getAllocatedAmount() != null) {
                shares.put(item.getEquipment().getId(),
                        item.getAllocatedAmount());
                allocatedSum = allocatedSum.add(item.getAllocatedAmount());
            } else {
                unallocated.add(item);
            }
        }
        if (!unallocated.isEmpty()) {
            BigDecimal amount = contract.getAmount() == null ? ZERO
                    : contract.getAmount();
            BigDecimal remainder = amount.subtract(allocatedSum);
            if (remainder.signum() < 0) {
                remainder = ZERO;
            }
            BigDecimal each = remainder.divide(
                    BigDecimal.valueOf(unallocated.size()), 2,
                    RoundingMode.HALF_UP);
            BigDecimal assigned = ZERO;
            for (int i = 0; i < unallocated.size(); i++) {
                BigDecimal share = i == unallocated.size() - 1
                        ? remainder.subtract(assigned) : each;
                assigned = assigned.add(share);
                shares.put(unallocated.get(i).getEquipment().getId(),
                        share);
            }
        }
        return shares;
    }

    /**
     * سهم مؤثر در هزینه انباشته: قرارداد فسخ‌شده فقط به نسبت مدت
     * اجراشده تا تاریخ فسخ حساب می‌شود؛ بقیه کل سهم.
     */
    private static BigDecimal effectiveShare(ServiceContract contract,
                                             BigDecimal share,
                                             LocalDate today) {
        if (contract.getStatus() != null
                && "TERMINATED".equals(contract.getStatus().name())
                && contract.getStartDate() != null
                && contract.getEndDate() != null
                && contract.getTerminatedAt() != null) {
            long totalDays = Math.max(1, ChronoUnit.DAYS.between(
                    contract.getStartDate(), contract.getEndDate()));
            long elapsed = Math.max(0, Math.min(totalDays,
                    ChronoUnit.DAYS.between(contract.getStartDate(),
                            contract.getTerminatedAt().toLocalDate())));
            return share.multiply(BigDecimal.valueOf(elapsed))
                    .divide(BigDecimal.valueOf(totalDays), 2,
                            RoundingMode.HALF_UP);
        }
        return share;
    }

    /** سهم قرارداد در ۱۲ ماه اخیر، به نسبت روزهای هم‌پوشانی. */
    private static BigDecimal last12Share(ServiceContract contract,
                                          BigDecimal share,
                                          LocalDate today) {
        if (contract.getStartDate() == null
                || contract.getEndDate() == null) {
            return ZERO;
        }
        LocalDate end = contract.getEndDate();
        if (contract.getStatus() != null
                && "TERMINATED".equals(contract.getStatus().name())
                && contract.getTerminatedAt() != null
                && contract.getTerminatedAt().toLocalDate().isBefore(end)) {
            end = contract.getTerminatedAt().toLocalDate();
        }
        long totalDays = Math.max(1, ChronoUnit.DAYS.between(
                contract.getStartDate(), contract.getEndDate()));
        LocalDate from = today.minusDays(365);
        LocalDate overlapStart = contract.getStartDate().isAfter(from)
                ? contract.getStartDate() : from;
        LocalDate overlapEnd = end.isBefore(today) ? end : today;
        long overlap = ChronoUnit.DAYS.between(overlapStart, overlapEnd);
        if (overlap <= 0) {
            return ZERO;
        }
        return share.multiply(BigDecimal.valueOf(overlap))
                .divide(BigDecimal.valueOf(totalDays), 2,
                        RoundingMode.HALF_UP);
    }

    private static boolean isActiveContract(ServiceContract contract,
                                            LocalDate today) {
        return contract.getStatus() != null
                && "ACTIVE".equals(contract.getStatus().name())
                && (contract.getEndDate() == null
                        || !contract.getEndDate().isBefore(today));
    }

    private static String groupKey(Equipment equipment) {
        String manufacturer = equipment.getManufacturer() == null ? ""
                : equipment.getManufacturer().getName().trim()
                        .toLowerCase(Locale.ROOT);
        String model = equipment.getModel() == null ? ""
                : equipment.getModel().trim().toLowerCase(Locale.ROOT);
        String category = equipment.getCategory() == null ? ""
                : String.valueOf(equipment.getCategory().getId());
        return manufacturer + "|" + model + "|" + category;
    }

    // ---------- اکسل ----------

    @Override
    @Transactional(readOnly = true)
    public byte[] reportExcel() {
        List<LifecycleDtos.Row> rows = allRows();
        LifecycleDtos.Stats stats = stats(rows);
        List<LifecycleDecision> decisions =
                decisionRepository.findAllByOrderByDecidedAtDescIdDesc();
        Map<Long, String> codeByEquipment = new HashMap<>();
        Map<Long, String> nameByEquipment = new HashMap<>();
        for (LifecycleDtos.Row row : rows) {
            codeByEquipment.put(row.equipmentId(), row.code());
            nameByEquipment.put(row.equipmentId(), row.name());
        }
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = sheet(workbook, "خلاصه");
            int r = writeRow(summary, 0, header, "گزارش تعمیر در برابر "
                    + "تعویض و بازسازی", "مقدار");
            r = writeRow(summary, r, null, "تعداد دستگاه", stats.equipmentTotal());
            r = writeRow(summary, r, null, "پیشنهاد ادامه تعمیر",
                    stats.continueRepair());
            r = writeRow(summary, r, null, "پیشنهاد بازسازی / اورهال",
                    stats.overhaul());
            r = writeRow(summary, r, null, "پیشنهاد تعویض", stats.replace());
            r = writeRow(summary, r, null, "پیشنهاد اسقاط / خروج از سرویس",
                    stats.scrap());
            r = writeRow(summary, r, null, "کاندیدهای اقدام (غیر از ادامه تعمیر)",
                    stats.candidates());
            r = writeRow(summary, r, null,
                    "جمع هزینه انباشته تعمیر همه دستگاه‌ها (تومان)",
                    stats.accumulatedCostTotal());
            r = writeRow(summary, r, null,
                    "جمع هزینه تعمیر ۱۲ ماه اخیر (تومان)",
                    stats.last12CostTotal());
            r = writeRow(summary, r, null,
                    "بودجه جایگزینی کاندیدهای تعویض (تومان)",
                    stats.replacementBudget());
            r = writeRow(summary, r, null, "تصمیم‌های ثبت‌شده مدیر",
                    stats.decisionsTotal());
            writeRow(summary, r, null,
                    "شاخص تعمیر/تعویض = هزینه انباشته (قطعات خالص از "
                            + "برگشت + اجرت دستور کارها + سهم قرارداد "
                            + "سرویس) ÷ قیمت جایگزینی تخمینی", "");
            autoSize(summary, 2);

            writeEquipmentSheet(workbook, header, "همه دستگاه‌ها", rows);
            writeEquipmentSheet(workbook, header, "کاندیدهای تعویض",
                    rows.stream()
                            .filter(row -> "REPLACE".equals(
                                    row.recommendation()))
                            .toList());
            writeEquipmentSheet(workbook, header, "کاندیدهای بازسازی",
                    rows.stream()
                            .filter(row -> "OVERHAUL".equals(
                                    row.recommendation()))
                            .toList());

            Sheet decisionSheet = sheet(workbook, "تصمیم‌های ثبت‌شده");
            int d = writeRow(decisionSheet, 0, header, "کد دستگاه",
                    "دستگاه", "تصمیم مدیر", "پیشنهاد خودکار همان لحظه",
                    "دلیل", "تصمیم‌گیرنده", "تاریخ تصمیم");
            for (LifecycleDecision decision : decisions) {
                Long equipmentId = decision.getEquipment().getId();
                d = writeRow(decisionSheet, d, null,
                        codeByEquipment.getOrDefault(equipmentId, ""),
                        nameByEquipment.getOrDefault(equipmentId, ""),
                        decision.getDecision().labelFa(),
                        decision.getSuggestedDecision() == null ? ""
                                : decision.getSuggestedDecision().labelFa(),
                        decision.getReason(),
                        decision.getDecidedBy() == null ? ""
                                : decision.getDecidedBy().getFullName(),
                        JalaliDate.format(decision.getDecidedAt()
                                .toLocalDate()));
            }
            autoSize(decisionSheet, 7);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("ساخت فایل اکسل ممکن نشد.", ex);
        }
    }

    private void writeEquipmentSheet(Workbook workbook, CellStyle header,
                                     String title,
                                     List<LifecycleDtos.Row> rows) {
        Sheet sheet = sheet(workbook, title);
        int r = writeRow(sheet, 0, header, "اولویت", "کد", "دستگاه",
                "سازنده", "مدل", "بخش", "وضعیت", "تاریخ خرید",
                "قیمت خرید (تومان)", "عمر مفید (سال)", "سن (سال)",
                "عمر باقی‌مانده (سال)", "قیمت جایگزینی (تومان)",
                "هزینه قطعات (تومان)", "اجرت (تومان)",
                "سهم قرارداد (تومان)", "هزینه انباشته (تومان)",
                "هزینه ۱۲ ماه اخیر (تومان)",
                "نسبت به قیمت خرید (٪)", "نسبت به جایگزینی (٪)",
                "نسبت ۱۲ ماه اخیر (٪)", "خرابی کل", "خرابی ۱۲ ماه اخیر",
                "روند خرابی", "زمان خواب ۱۲ ماه (ساعت)", "کلاس خطر",
                "AEM", "گارانتی فعال", "قرارداد فعال", "قطعه زیر حداقل",
                "پیشنهاد", "امتیاز اولویت", "آخرین تصمیم مدیر",
                "دلیل‌های پیشنهاد");
        for (int i = 0; i < rows.size(); i++) {
            LifecycleDtos.Row row = rows.get(i);
            r = writeRow(sheet, r, null, i + 1, row.code(), row.name(),
                    row.manufacturerName(), row.model(), row.locationName(),
                    row.statusLabel(),
                    row.purchaseDate() == null ? ""
                            : JalaliDate.format(row.purchaseDate()),
                    row.purchasePrice(), row.expectedLifeYears(),
                    row.ageYears(), row.remainingLifeYears(),
                    row.replacementCost(), row.partsCost(), row.laborCost(),
                    row.contractCost(), row.accumulatedCost(),
                    row.last12Cost(), row.ratioPurchasePct(),
                    row.ratioReplacementPct(), row.last12RatioPct(),
                    row.failuresTotal(), row.failures12(), row.trendLabel(),
                    row.downtime12Hours(), row.riskClassLabel(),
                    row.aemScore(), row.warrantyActive() ? "بله" : "خیر",
                    row.activeContract() ? "بله" : "خیر",
                    String.join("، ", row.lowStockParts()),
                    row.recommendationLabel(), row.priorityScore(),
                    row.latestDecision() == null ? ""
                            : row.latestDecision().decisionLabel() + " — "
                                    + row.latestDecision().reason(),
                    String.join(" ", row.reasons()));
        }
        autoSize(sheet, 34);
    }

    private Sheet sheet(Workbook workbook, String title) {
        Sheet sheet = workbook.createSheet(title);
        sheet.setRightToLeft(true);
        return sheet;
    }

    private CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private int writeRow(Sheet sheet, int rowIndex, CellStyle style,
                         Object... values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object value = values[i];
            if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(value == null ? "" : value.toString());
            }
            if (style != null) {
                cell.setCellStyle(style);
            }
        }
        return rowIndex + 1;
    }

    private void autoSize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.autoSizeColumn(i);
            if (sheet.getColumnWidth(i) > 12000) {
                sheet.setColumnWidth(i, 12000);
            }
        }
    }

    // ---------- کمکی ----------

    private static boolean contains(String value, String needle) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? null
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal moneyOrNull(BigDecimal value) {
        return value == null ? null : money(value);
    }

    private boolean hasAnyAuthority(Set<String> authorities) {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> authorities.contains(a.getAuthority()));
    }

    private void requireManage() {
        if (!hasAnyAuthority(MANAGE_AUTHORITIES)) {
            throw new ForbiddenException("ویرایش عمر مفید و قیمت "
                    + "جایگزینی و ثبت تصمیم تعمیر/تعویض فقط برای سرپرست "
                    + "نت و مدیر است.");
        }
    }

    private User currentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal()
                        instanceof AppUserDetails details) {
            return userRepository.findById(details.getUserId()).orElse(null);
        }
        return null;
    }
}
