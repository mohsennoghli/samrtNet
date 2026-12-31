package ir.negahdar.salamat.modules.dashboard.service;

import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipment;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractEquipmentRepository;
import ir.negahdar.salamat.modules.dashboard.web.DashboardDtos;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentCategory;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.Location;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentCategoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.LocationRepository;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.unplanned.model.RequestStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPart;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.RepairRequestRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderPartRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * داشبورد مدیر (گام ۱۶) روی همان داده‌های موجود ساخته می‌شود و جدول
 * تازه‌ای ندارد: خرابی یعنی دستور کار تعمیری گشوده‌شده در بازه،
 * زمان خواب همان downtime ثبت‌شده روی دستور کار تعمیری است، هزینه
 * دوره از قطعات خالص از برگشت (گام ۱۴) + اجرت ثبت‌شده دستور کار
 * (گام ۱۵) + سهم قرارداد سرویس به نسبت روزهای هم‌پوشانی با بازه
 * (گام ۱۰) ساخته می‌شود و بخش/دسته هر دستگاه محل و دسته جاری آن
 * است. MTBF = ساعت کارکرد ÷ تعداد خرابی و ساعت کارکرد = تعداد
 * دستگاه × روزهای بازه × ۲۴ − زمان خواب ثبت‌شده (فرض کارکرد
 * شبانه‌روزی، شفاف کنار عدد نوشته شده)؛ MTTR میانگین زمان خواب
 * ثبت‌شده تعمیرهای انجام‌شده بازه است. با نمونه کم (کمتر از دو
 * خرابی یا دو زمان خواب) به جای عدد جعلی «داده کافی نیست» برمی‌گردد.
 */
@Service
@Transactional(readOnly = true)
public class ManagerDashboardServiceImpl implements ManagerDashboardService {

    /** دستور کارهای باز: هنوز انجام/بسته نشده‌اند. */
    private static final List<WorkOrderStatus> OPEN_STATUSES = List.of(
            WorkOrderStatus.NEW, WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.WAITING_PART,
            WorkOrderStatus.WAITING_DECISION, WorkOrderStatus.RETURNED);

    /** دستور کار بازِ بیش از این روز از گشایش، معوق شمرده می‌شود. */
    static final int OVERDUE_WORK_ORDER_DAYS = 7;
    /** PM انجام‌شده حداکثر این روز پس از گشایش، به‌موقع است. */
    static final int PM_ON_TIME_DAYS = 7;
    /** کمترین نمونه برای نمایش MTBF و MTTR. */
    static final int MIN_SAMPLE = 2;
    private static final long MAX_PERIOD_DAYS = 1826;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final EquipmentRepository equipmentRepository;
    private final LocationRepository locationRepository;
    private final EquipmentCategoryRepository categoryRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final PmPlanRepository pmPlanRepository;
    private final ServiceContractEquipmentRepository contractEquipmentRepository;

    public ManagerDashboardServiceImpl(
            EquipmentRepository equipmentRepository,
            LocationRepository locationRepository,
            EquipmentCategoryRepository categoryRepository,
            WorkOrderRepository workOrderRepository,
            WorkOrderPartRepository workOrderPartRepository,
            RepairRequestRepository repairRequestRepository,
            PmPlanRepository pmPlanRepository,
            ServiceContractEquipmentRepository contractEquipmentRepository) {
        this.equipmentRepository = equipmentRepository;
        this.locationRepository = locationRepository;
        this.categoryRepository = categoryRepository;
        this.workOrderRepository = workOrderRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.contractEquipmentRepository = contractEquipmentRepository;
    }

    @Override
    public DashboardDtos.Options options() {
        List<Equipment> all = equipmentRepository.findAll();
        Map<Long, Long> byLocation = new HashMap<>();
        Map<Long, Long> byCategory = new HashMap<>();
        for (Equipment equipment : all) {
            if (equipment.getLocation() != null) {
                byLocation.merge(equipment.getLocation().getId(), 1L,
                        Long::sum);
            }
            if (equipment.getCategory() != null) {
                byCategory.merge(equipment.getCategory().getId(), 1L,
                        Long::sum);
            }
        }
        List<DashboardDtos.Option> locations = locationRepository.findAll()
                .stream()
                .filter(l -> byLocation.getOrDefault(l.getId(), 0L) > 0)
                .sorted(Comparator.comparing(Location::getName))
                .map(l -> new DashboardDtos.Option(l.getId(), l.getName(),
                        byLocation.getOrDefault(l.getId(), 0L)))
                .toList();
        List<DashboardDtos.Option> categories = categoryRepository.findAll()
                .stream()
                .filter(c -> byCategory.getOrDefault(c.getId(), 0L) > 0)
                .sorted(Comparator.comparing(EquipmentCategory::getName))
                .map(c -> new DashboardDtos.Option(c.getId(), c.getName(),
                        byCategory.getOrDefault(c.getId(), 0L)))
                .toList();
        return new DashboardDtos.Options(locations, categories);
    }

    /** سهم قرارداد یک دستگاه با بازه پوشش مؤثر آن. */
    private record ContractShare(Long equipmentId, BigDecimal share,
                                 LocalDate start, LocalDate end,
                                 long totalDays) {
        BigDecimal prorated(LocalDate from, LocalDate to) {
            LocalDate overlapStart = start.isAfter(from) ? start : from;
            LocalDate overlapEnd = end.isBefore(to) ? end : to;
            long overlap = ChronoUnit.DAYS.between(overlapStart,
                    overlapEnd) + 1;
            if (overlap <= 0) {
                return ZERO;
            }
            return share.multiply(BigDecimal.valueOf(overlap))
                    .divide(BigDecimal.valueOf(totalDays), 2,
                            RoundingMode.HALF_UP);
        }
    }

    /** داده‌های تجمیعی یک محاسبه داشبورد. */
    private record Context(
            LocalDate from, LocalDate to, long periodDays,
            List<Equipment> equipment, Set<Long> equipmentIds,
            List<WorkOrder> workOrders,
            Map<Long, BigDecimal> partsByWorkOrder,
            List<ContractShare> contractShares) {
        BigDecimal partsCost(WorkOrder wo) {
            return partsByWorkOrder.getOrDefault(wo.getId(), ZERO);
        }

        BigDecimal laborCost(WorkOrder wo) {
            return wo.getLaborCost() == null ? ZERO : wo.getLaborCost();
        }

        BigDecimal workOrderCost(WorkOrder wo) {
            return partsCost(wo).add(laborCost(wo));
        }

        BigDecimal contractCost(Set<Long> ids, LocalDate rangeFrom,
                                LocalDate rangeTo) {
            BigDecimal sum = ZERO;
            for (ContractShare share : contractShares) {
                if (ids.contains(share.equipmentId())) {
                    sum = sum.add(share.prorated(rangeFrom, rangeTo));
                }
            }
            return sum;
        }
    }

    private Context buildContext(LocalDate from, LocalDate to,
                                 Long locationId, Long categoryId) {
        if (from == null || to == null) {
            throw new IllegalArgumentException(
                    "تاریخ شروع و پایان بازه داشبورد را مشخص کنید.");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException(
                    "تاریخ پایان بازه نمی‌تواند قبل از تاریخ شروع باشد.");
        }
        long periodDays = ChronoUnit.DAYS.between(from, to) + 1;
        if (periodDays > MAX_PERIOD_DAYS) {
            throw new IllegalArgumentException(
                    "بازه داشبورد حداکثر پنج سال است؛ بازه کوتاه‌تری انتخاب کنید.");
        }
        Set<Long> locationIds = locationId == null ? null
                : descendantLocations(locationId);
        Set<Long> categoryIds = categoryId == null ? null
                : descendantCategories(categoryId);
        List<Equipment> equipment = equipmentRepository.findAll().stream()
                .filter(e -> locationIds == null
                        || (e.getLocation() != null
                                && locationIds.contains(
                                        e.getLocation().getId())))
                .filter(e -> categoryIds == null
                        || (e.getCategory() != null
                                && categoryIds.contains(
                                        e.getCategory().getId())))
                .toList();
        Set<Long> equipmentIds = new HashSet<>();
        equipment.forEach(e -> equipmentIds.add(e.getId()));
        List<WorkOrder> workOrders = workOrderRepository.findAll().stream()
                .filter(wo -> equipmentIds.contains(
                        wo.getEquipment().getId()))
                .toList();
        Map<Long, BigDecimal> partsByWo = new HashMap<>();
        for (WorkOrderPart part : workOrderPartRepository.findAll()) {
            if (equipmentIds.contains(
                    part.getWorkOrder().getEquipment().getId())) {
                partsByWo.merge(part.getWorkOrder().getId(), part.netCost(),
                        BigDecimal::add);
            }
        }
        return new Context(from, to, periodDays, equipment, equipmentIds,
                workOrders, partsByWo, contractShares(equipmentIds));
    }

    /** بخش انتخاب‌شده و زیربخش‌هایش (ساختمان ← طبقه ← بخش). */
    private Set<Long> descendantLocations(Long rootId) {
        Map<Long, List<Long>> children = new HashMap<>();
        for (Location location : locationRepository.findAll()) {
            if (location.getParent() != null) {
                children.computeIfAbsent(location.getParent().getId(),
                        k -> new ArrayList<>()).add(location.getId());
            }
        }
        return collectDescendants(rootId, children);
    }

    private Set<Long> descendantCategories(Long rootId) {
        Map<Long, List<Long>> children = new HashMap<>();
        for (EquipmentCategory category : categoryRepository.findAll()) {
            if (category.getParent() != null) {
                children.computeIfAbsent(category.getParent().getId(),
                        k -> new ArrayList<>()).add(category.getId());
            }
        }
        return collectDescendants(rootId, children);
    }

    private static Set<Long> collectDescendants(
            Long rootId, Map<Long, List<Long>> children) {
        Set<Long> result = new HashSet<>();
        List<Long> stack = new ArrayList<>(List.of(rootId));
        while (!stack.isEmpty()) {
            Long id = stack.remove(stack.size() - 1);
            if (result.add(id)) {
                stack.addAll(children.getOrDefault(id, List.of()));
            }
        }
        return result;
    }

    /**
     * سهم هر دستگاه از قراردادها (همان قاعده گام ۱۰ و ۱۵: سهم دستی
     * همان است و باقی‌مانده مساوی تقسیم می‌شود؛ قرارداد فسخ‌شده فقط
     * تا تاریخ فسخ پوشش دارد).
     */
    private List<ContractShare> contractShares(Set<Long> equipmentIds) {
        Map<Long, List<ServiceContractEquipment>> byContract =
                new HashMap<>();
        for (ServiceContractEquipment item
                : contractEquipmentRepository.findAll()) {
            byContract.computeIfAbsent(item.getContract().getId(),
                    k -> new ArrayList<>()).add(item);
        }
        List<ContractShare> shares = new ArrayList<>();
        for (List<ServiceContractEquipment> items : byContract.values()) {
            ServiceContract contract = items.get(0).getContract();
            if (contract.getStartDate() == null
                    || contract.getEndDate() == null) {
                continue;
            }
            LocalDate end = contract.getEndDate();
            if (contract.getStatus() != null
                    && "TERMINATED".equals(contract.getStatus().name())
                    && contract.getTerminatedAt() != null
                    && contract.getTerminatedAt().toLocalDate()
                            .isBefore(end)) {
                end = contract.getTerminatedAt().toLocalDate();
            }
            long totalDays = Math.max(1, ChronoUnit.DAYS.between(
                    contract.getStartDate(), contract.getEndDate()) + 1);
            Map<Long, BigDecimal> amounts = shareAmounts(contract, items);
            for (ServiceContractEquipment item : items) {
                Long equipmentId = item.getEquipment().getId();
                if (equipmentIds.contains(equipmentId)) {
                    shares.add(new ContractShare(equipmentId,
                            amounts.getOrDefault(equipmentId, ZERO),
                            contract.getStartDate(), end, totalDays));
                }
            }
        }
        return shares;
    }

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
                shares.put(unallocated.get(i).getEquipment().getId(), share);
            }
        }
        return shares;
    }

    private static boolean inPeriod(Context ctx, LocalDateTime value) {
        return value != null
                && !value.toLocalDate().isBefore(ctx.from())
                && !value.toLocalDate().isAfter(ctx.to());
    }

    private static double downtime(WorkOrder wo) {
        return wo.getDowntimeHours() == null ? 0
                : wo.getDowntimeHours().doubleValue();
    }

    @Override
    public DashboardDtos.Manager manager(LocalDate from, LocalDate to,
                                         Long locationId, Long categoryId) {
        Context ctx = buildContext(from, to, locationId, categoryId);
        List<WorkOrder> periodOrders = ctx.workOrders().stream()
                .filter(wo -> inPeriod(ctx, wo.getOpenedAt())).toList();
        List<WorkOrder> failures = periodOrders.stream()
                .filter(wo -> wo.getType() == WorkOrderType.REPAIR).toList();

        DashboardDtos.Kpis kpis = kpis(ctx, periodOrders, failures);
        List<DashboardDtos.ReliabilityRow> byCategory =
                reliabilityGroups(ctx, failures, true);
        List<DashboardDtos.ReliabilityRow> byLocation =
                reliabilityGroups(ctx, failures, false);
        return new DashboardDtos.Manager(
                ctx.from(), ctx.to(), ctx.periodDays(), kpis,
                pareto(ctx, failures, ManagerDashboardServiceImpl::causeKey,
                        ManagerDashboardServiceImpl::causeLabel),
                pareto(ctx, failures, ManagerDashboardServiceImpl::modeKey,
                        ManagerDashboardServiceImpl::modeLabel),
                pareto(ctx, failures, ManagerDashboardServiceImpl::systemKey,
                        ManagerDashboardServiceImpl::systemLabel),
                reliability(ctx, "all", "همه دستگاه‌های فیلتر",
                        ctx.equipment(), failures),
                byCategory, byLocation,
                topFailureDevices(ctx, failures),
                costGroups(ctx, periodOrders, failures, false),
                costGroups(ctx, periodOrders, failures, true),
                trend(ctx, periodOrders, failures),
                failureWorkOrders(ctx, failures),
                notes());
    }

    private DashboardDtos.Kpis kpis(Context ctx,
                                    List<WorkOrder> periodOrders,
                                    List<WorkOrder> failures) {
        LocalDate today = LocalDate.now();
        LocalDateTime overdueBefore = LocalDateTime.now()
                .minusDays(OVERDUE_WORK_ORDER_DAYS);
        long active = 0;
        long inRepair = 0;
        long outOfService = 0;
        long scrapped = 0;
        for (Equipment equipment : ctx.equipment()) {
            EquipmentStatus status = equipment.getStatus();
            if (status == EquipmentStatus.ACTIVE
                    || status == EquipmentStatus.RESERVED) {
                active++;
            } else if (status == EquipmentStatus.IN_REPAIR) {
                inRepair++;
            } else if (status == EquipmentStatus.SCRAPPED) {
                scrapped++;
            } else {
                outOfService++;
            }
        }
        long open = ctx.workOrders().stream()
                .filter(wo -> OPEN_STATUSES.contains(wo.getStatus()))
                .count();
        long overdue = ctx.workOrders().stream()
                .filter(wo -> OPEN_STATUSES.contains(wo.getStatus())
                        && wo.getOpenedAt() != null
                        && wo.getOpenedAt().isBefore(overdueBefore))
                .count();
        long pendingRequests = repairRequestRepository.findAll().stream()
                .filter(r -> ctx.equipmentIds().contains(
                        r.getEquipment().getId()))
                .filter(r -> r.getStatus() == RequestStatus.NEW
                        || r.getStatus() == RequestStatus.TRIAGE)
                .count();
        List<WorkOrder> pmCompleted = ctx.workOrders().stream()
                .filter(wo -> wo.getType() == WorkOrderType.PM
                        && inPeriod(ctx, wo.getCompletedAt()))
                .toList();
        long pmOnTime = pmCompleted.stream()
                .filter(wo -> wo.getOpenedAt() != null
                        && !wo.getCompletedAt().isAfter(
                                wo.getOpenedAt().plusDays(PM_ON_TIME_DAYS)))
                .count();
        long overduePmPlans = pmPlanRepository.findAll().stream()
                .filter(plan -> plan.isActive()
                        && plan.getNextDueDate() != null
                        && plan.getNextDueDate().isBefore(today))
                .filter(plan -> plan.getEquipment() != null
                        && ctx.equipmentIds().contains(
                                plan.getEquipment().getId()))
                .count();
        List<Double> responseHours = new ArrayList<>();
        for (WorkOrder wo : periodOrders) {
            if (wo.getRequest() != null
                    && wo.getRequest().getCreatedAt() != null
                    && wo.getOpenedAt() != null
                    && !wo.getOpenedAt().isBefore(
                            wo.getRequest().getCreatedAt())) {
                responseHours.add(hoursBetween(
                        wo.getRequest().getCreatedAt(), wo.getOpenedAt()));
            }
        }
        List<Double> completionHours = new ArrayList<>();
        for (WorkOrder wo : ctx.workOrders()) {
            if (inPeriod(ctx, wo.getCompletedAt())
                    && wo.getOpenedAt() != null
                    && !wo.getCompletedAt().isBefore(wo.getOpenedAt())) {
                completionHours.add(hoursBetween(wo.getOpenedAt(),
                        wo.getCompletedAt()));
            }
        }
        double downtimeHours = failures.stream()
                .mapToDouble(ManagerDashboardServiceImpl::downtime).sum();
        BigDecimal parts = periodOrders.stream().map(ctx::partsCost)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal labor = periodOrders.stream().map(ctx::laborCost)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal contract = ctx.contractCost(ctx.equipmentIds(),
                ctx.from(), ctx.to());
        return new DashboardDtos.Kpis(
                ctx.equipment().size(), active, inRepair, outOfService,
                scrapped, open, overdue, pendingRequests,
                pmCompleted.size(), pmOnTime,
                pmCompleted.isEmpty() ? null
                        : round1(pmOnTime * 100.0 / pmCompleted.size()),
                overduePmPlans,
                average(responseHours), responseHours.size(),
                average(completionHours), completionHours.size(),
                failures.size(), round1(downtimeHours),
                uptime(ctx.equipment().size(), ctx.periodDays(),
                        downtimeHours),
                money(parts), money(labor), money(contract),
                money(parts.add(labor).add(contract)));
    }

    private static List<String> notes() {
        return List.of(
                "خرابی یعنی دستور کار تعمیری گشوده‌شده در بازه؛ زمان خواب فقط همان downtime ثبت‌شده روی دستور کار تعمیری است و توقف ثبت‌نشده در آپ‌تایم دیده نمی‌شود.",
                "ساعت کارکرد با فرض کارکرد شبانه‌روزی حساب می‌شود: تعداد دستگاه × روزهای بازه × ۲۴ − زمان خواب ثبت‌شده؛ برای دستگاهی که فقط در ساعت اداری کار می‌کند آپ‌تایم واقعی کمتر از این عدد است.",
                "هزینه دوره: قطعات خالص از برگشت + اجرت ثبت‌شده دستور کارهای گشوده‌شده در بازه + سهم قرارداد سرویس به نسبت روزهای هم‌پوشانی؛ اگر قرارداد قطعه یا اجرت را پوشش دهد، هزینه ثبت‌شده دستور کار و سهم قرارداد ممکن است هم‌پوشانی داشته باشند.",
                "بخش و دسته هر دستگاه، محل و دسته جاری آن است؛ جابه‌جایی گذشته دستگاه هزینه و خرابی گذشته را به بخش قبلی برنمی‌گرداند.",
                "MTBF و MTTR با نمونه کمتر از دو (دو خرابی یا دو زمان خواب ثبت‌شده) نمایش داده نمی‌شوند و «داده کافی نیست» می‌آیند تا عدد جعلی ساخته نشود.");
    }

    // ---------- پارتو ----------

    private static String causeKey(WorkOrder wo) {
        return wo.getFailureCause() == null ? "none"
                : String.valueOf(wo.getFailureCause().getId());
    }

    private static String causeLabel(WorkOrder wo) {
        return wo.getFailureCause() == null ? "علت ثبت‌نشده"
                : wo.getFailureCause().getName();
    }

    private static String modeKey(WorkOrder wo) {
        return wo.getFailureMode() == null ? "none"
                : String.valueOf(wo.getFailureMode().getId());
    }

    private static String modeLabel(WorkOrder wo) {
        return wo.getFailureMode() == null ? "حالت خرابی ثبت‌نشده"
                : wo.getFailureMode().getName();
    }

    private static String systemKey(WorkOrder wo) {
        return wo.getFailureMode() == null
                || wo.getFailureMode().getSystem() == null ? "none"
                : String.valueOf(wo.getFailureMode().getSystem().getId());
    }

    private static String systemLabel(WorkOrder wo) {
        return wo.getFailureMode() == null
                || wo.getFailureMode().getSystem() == null
                ? "سیستم خرابی ثبت‌نشده"
                : wo.getFailureMode().getSystem().getName();
    }

    private List<DashboardDtos.ParetoRow> pareto(
            Context ctx, List<WorkOrder> failures,
            Function<WorkOrder, String> keyFn,
            Function<WorkOrder, String> labelFn) {
        Map<String, List<WorkOrder>> groups = new LinkedHashMap<>();
        Map<String, String> labels = new HashMap<>();
        for (WorkOrder wo : failures) {
            String key = keyFn.apply(wo);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(wo);
            labels.putIfAbsent(key, labelFn.apply(wo));
        }
        List<Map.Entry<String, List<WorkOrder>>> sorted =
                new ArrayList<>(groups.entrySet());
        sorted.sort(Comparator
                .comparingInt((Map.Entry<String, List<WorkOrder>> e) ->
                        e.getValue().size())
                .reversed()
                .thenComparing(e -> labels.get(e.getKey())));
        List<DashboardDtos.ParetoRow> rows = new ArrayList<>();
        long cumulative = 0;
        for (Map.Entry<String, List<WorkOrder>> entry : sorted) {
            cumulative += entry.getValue().size();
            double pct = failures.isEmpty() ? 0
                    : entry.getValue().size() * 100.0 / failures.size();
            double cumulativePct = failures.isEmpty() ? 0
                    : cumulative * 100.0 / failures.size();
            rows.add(new DashboardDtos.ParetoRow(entry.getKey(),
                    labels.get(entry.getKey()), entry.getValue().size(),
                    round1(pct), round1(cumulativePct),
                    round1(entry.getValue().stream()
                            .mapToDouble(
                                    ManagerDashboardServiceImpl::downtime)
                            .sum()),
                    money(entry.getValue().stream()
                            .map(ctx::workOrderCost)
                            .reduce(ZERO, BigDecimal::add))));
        }
        return rows;
    }

    // ---------- قابلیت اطمینان و آپ‌تایم ----------

    private static Double uptime(long equipmentCount, long periodDays,
                                 double downtimeHours) {
        if (equipmentCount == 0 || periodDays == 0) {
            return null;
        }
        double deviceHours = equipmentCount * periodDays * 24.0;
        double pct = 100.0 * (1 - downtimeHours / deviceHours);
        return round2(Math.max(0, Math.min(100, pct)));
    }

    private DashboardDtos.ReliabilityRow reliability(
            Context ctx, String key, String label,
            List<Equipment> equipment, List<WorkOrder> failures) {
        double downtimeHours = failures.stream()
                .mapToDouble(ManagerDashboardServiceImpl::downtime).sum();
        List<Double> mttrSamples = failures.stream()
                .filter(wo -> wo.getCompletedAt() != null
                        && wo.getDowntimeHours() != null)
                .map(wo -> wo.getDowntimeHours().doubleValue())
                .toList();
        Double mtbf = null;
        if (failures.size() >= MIN_SAMPLE && !equipment.isEmpty()) {
            double deviceHours = equipment.size() * ctx.periodDays() * 24.0;
            double operating = Math.max(0, deviceHours - downtimeHours);
            mtbf = round1(operating / failures.size());
        }
        Double mttr = mttrSamples.size() >= MIN_SAMPLE
                ? round1(mttrSamples.stream().mapToDouble(Double::doubleValue)
                        .average().orElse(0))
                : null;
        return new DashboardDtos.ReliabilityRow(key, label,
                equipment.size(), failures.size(), round1(downtimeHours),
                mtbf, mttr, mttrSamples.size(),
                uptime(equipment.size(), ctx.periodDays(), downtimeHours),
                mtbf != null && mttr != null);
    }

    /** گروه‌بندی دستگاه‌ها بر اساس دسته (true) یا بخش (false). */
    private Map<String, List<Equipment>> equipmentGroups(
            Context ctx, boolean byCategory) {
        Map<String, List<Equipment>> groups = new LinkedHashMap<>();
        for (Equipment equipment : ctx.equipment()) {
            String key = byCategory
                    ? (equipment.getCategory() == null ? "none"
                            : String.valueOf(equipment.getCategory().getId()))
                    : (equipment.getLocation() == null ? "none"
                            : String.valueOf(equipment.getLocation().getId()));
            groups.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(equipment);
        }
        return groups;
    }

    private static String groupLabel(List<Equipment> equipment,
                                     boolean byCategory) {
        Equipment first = equipment.get(0);
        if (byCategory) {
            return first.getCategory() == null ? "بدون دسته"
                    : first.getCategory().getName();
        }
        return first.getLocation() == null ? "بدون بخش"
                : first.getLocation().getName();
    }

    private List<DashboardDtos.ReliabilityRow> reliabilityGroups(
            Context ctx, List<WorkOrder> failures, boolean byCategory) {
        List<DashboardDtos.ReliabilityRow> rows = new ArrayList<>();
        for (Map.Entry<String, List<Equipment>> entry
                : equipmentGroups(ctx, byCategory).entrySet()) {
            Set<Long> ids = new HashSet<>();
            entry.getValue().forEach(e -> ids.add(e.getId()));
            rows.add(reliability(ctx, entry.getKey(),
                    groupLabel(entry.getValue(), byCategory),
                    entry.getValue(),
                    failures.stream()
                            .filter(wo -> ids.contains(
                                    wo.getEquipment().getId()))
                            .toList()));
        }
        rows.sort(Comparator
                .comparingLong(DashboardDtos.ReliabilityRow::failures)
                .reversed()
                .thenComparing(DashboardDtos.ReliabilityRow::label));
        return rows;
    }

    private List<DashboardDtos.ReliabilityRow> topFailureDevices(
            Context ctx, List<WorkOrder> failures) {
        Map<Long, List<WorkOrder>> byEquipment = new HashMap<>();
        for (WorkOrder wo : failures) {
            byEquipment.computeIfAbsent(wo.getEquipment().getId(),
                    k -> new ArrayList<>()).add(wo);
        }
        Map<Long, Equipment> equipmentById = new HashMap<>();
        ctx.equipment().forEach(e -> equipmentById.put(e.getId(), e));
        List<DashboardDtos.ReliabilityRow> rows = new ArrayList<>();
        for (Map.Entry<Long, List<WorkOrder>> entry
                : byEquipment.entrySet()) {
            Equipment equipment = equipmentById.get(entry.getKey());
            rows.add(reliability(ctx, String.valueOf(entry.getKey()),
                    equipment.getCode() + " — " + equipment.getName(),
                    List.of(equipment), entry.getValue()));
        }
        rows.sort(Comparator
                .comparingLong(DashboardDtos.ReliabilityRow::failures)
                .reversed()
                .thenComparing(
                        DashboardDtos.ReliabilityRow::downtimeHours,
                        Comparator.reverseOrder())
                .thenComparing(DashboardDtos.ReliabilityRow::label));
        return rows.stream().limit(10).toList();
    }

    // ---------- هزینه بخش و دسته ----------

    private List<DashboardDtos.CostRow> costGroups(
            Context ctx, List<WorkOrder> periodOrders,
            List<WorkOrder> failures, boolean byCategory) {
        BigDecimal totalAll = periodOrders.stream()
                .map(ctx::workOrderCost).reduce(ZERO, BigDecimal::add)
                .add(ctx.contractCost(ctx.equipmentIds(), ctx.from(),
                        ctx.to()));
        List<DashboardDtos.CostRow> rows = new ArrayList<>();
        for (Map.Entry<String, List<Equipment>> entry
                : equipmentGroups(ctx, byCategory).entrySet()) {
            Set<Long> ids = new HashSet<>();
            entry.getValue().forEach(e -> ids.add(e.getId()));
            List<WorkOrder> orders = periodOrders.stream()
                    .filter(wo -> ids.contains(wo.getEquipment().getId()))
                    .toList();
            BigDecimal parts = orders.stream().map(ctx::partsCost)
                    .reduce(ZERO, BigDecimal::add);
            BigDecimal labor = orders.stream().map(ctx::laborCost)
                    .reduce(ZERO, BigDecimal::add);
            BigDecimal contract = ctx.contractCost(ids, ctx.from(),
                    ctx.to());
            BigDecimal total = parts.add(labor).add(contract);
            rows.add(new DashboardDtos.CostRow(entry.getKey(),
                    groupLabel(entry.getValue(), byCategory),
                    entry.getValue().size(),
                    failures.stream()
                            .filter(wo -> ids.contains(
                                    wo.getEquipment().getId()))
                            .count(),
                    money(parts), money(labor), money(contract),
                    money(total),
                    totalAll.signum() == 0 ? 0
                            : round1(total.multiply(BigDecimal.valueOf(100))
                                    .divide(totalAll, 4,
                                            RoundingMode.HALF_UP)
                                    .doubleValue())));
        }
        rows.sort(Comparator.comparing(DashboardDtos.CostRow::totalCost)
                .reversed()
                .thenComparing(DashboardDtos.CostRow::label));
        return rows;
    }

    // ---------- روند ماهانه شمسی ----------

    private List<DashboardDtos.TrendRow> trend(
            Context ctx, List<WorkOrder> periodOrders,
            List<WorkOrder> failures) {
        List<LocalDate[]> buckets = new ArrayList<>();
        LocalDate cursor = ctx.from();
        while (!cursor.isAfter(ctx.to())) {
            int[] jalali = JalaliDate.parts(cursor);
            LocalDate bucketEnd = cursor;
            while (!bucketEnd.plusDays(1).isAfter(ctx.to())) {
                int[] next = JalaliDate.parts(bucketEnd.plusDays(1));
                if (next[0] != jalali[0] || next[1] != jalali[1]) {
                    break;
                }
                bucketEnd = bucketEnd.plusDays(1);
            }
            buckets.add(new LocalDate[]{cursor, bucketEnd});
            cursor = bucketEnd.plusDays(1);
        }
        List<DashboardDtos.TrendRow> rows = new ArrayList<>();
        for (LocalDate[] bucket : buckets) {
            LocalDate bucketFrom = bucket[0];
            LocalDate bucketTo = bucket[1];
            int[] jalali = JalaliDate.parts(bucketFrom);
            List<WorkOrder> bucketFailures = failures.stream()
                    .filter(wo -> inRange(wo.getOpenedAt(), bucketFrom,
                            bucketTo))
                    .toList();
            List<WorkOrder> bucketOrders = periodOrders.stream()
                    .filter(wo -> inRange(wo.getOpenedAt(), bucketFrom,
                            bucketTo))
                    .toList();
            long pmCompleted = ctx.workOrders().stream()
                    .filter(wo -> wo.getType() == WorkOrderType.PM
                            && inRange(wo.getCompletedAt(), bucketFrom,
                                    bucketTo))
                    .count();
            BigDecimal parts = bucketOrders.stream().map(ctx::partsCost)
                    .reduce(ZERO, BigDecimal::add);
            BigDecimal labor = bucketOrders.stream().map(ctx::laborCost)
                    .reduce(ZERO, BigDecimal::add);
            BigDecimal contract = ctx.contractCost(ctx.equipmentIds(),
                    bucketFrom, bucketTo);
            rows.add(new DashboardDtos.TrendRow(
                    JalaliDate.monthName(jalali[1]) + " " + jalali[0],
                    bucketFrom, bucketTo, bucketFailures.size(),
                    pmCompleted,
                    round1(bucketFailures.stream()
                            .mapToDouble(
                                    ManagerDashboardServiceImpl::downtime)
                            .sum()),
                    money(parts), money(labor), money(contract),
                    money(parts.add(labor).add(contract))));
        }
        return rows;
    }

    private static boolean inRange(LocalDateTime value, LocalDate from,
                                   LocalDate to) {
        return value != null && !value.toLocalDate().isBefore(from)
                && !value.toLocalDate().isAfter(to);
    }

    private List<DashboardDtos.FailureWorkOrder> failureWorkOrders(
            Context ctx, List<WorkOrder> failures) {
        return failures.stream()
                .sorted(Comparator.comparing(WorkOrder::getOpenedAt,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed())
                .map(wo -> new DashboardDtos.FailureWorkOrder(
                        wo.getId(), wo.getWoNo(), wo.getEquipment().getId(),
                        wo.getEquipment().getCode(),
                        wo.getEquipment().getName(),
                        wo.getEquipment().getLocation() == null ? "بدون بخش"
                                : wo.getEquipment().getLocation().getName(),
                        wo.getEquipment().getCategory() == null ? "بدون دسته"
                                : wo.getEquipment().getCategory().getName(),
                        causeKey(wo), causeLabel(wo), modeKey(wo),
                        modeLabel(wo), systemKey(wo), systemLabel(wo),
                        wo.getStatus() == null ? null
                                : wo.getStatus().name(),
                        wo.getOpenedAt(), wo.getCompletedAt(),
                        wo.getDowntimeHours() == null ? null
                                : wo.getDowntimeHours().doubleValue(),
                        money(ctx.workOrderCost(wo))))
                .toList();
    }

    // ---------- اکسل ----------

    private static final List<String[]> DEFINITIONS = List.of(
            new String[]{"دستگاه فعال",
                    "دستگاه با وضعیت فعال یا رزرو شده (آماده‌به‌کار) در همین لحظه"},
            new String[]{"دستگاه خراب",
                    "دستگاه با وضعیت در حال تعمیر در همین لحظه"},
            new String[]{"دستگاه خارج از سرویس",
                    "دستگاه متوقف، پیدا‌نشده یا UTL در همین لحظه (اسقاط‌شده جدا شمرده می‌شود)"},
            new String[]{"دستور کار باز",
                    "دستور کار انجام‌نشده و بسته‌نشده در همین لحظه"},
            new String[]{"دستور کار معوق",
                    "دستور کار باز که بیش از ۷ روز از گشایش آن گذشته است"},
            new String[]{"درخواست تعمیر در انتظار",
                    "درخواست تعمیر جدید یا در حال بررسی (هنوز به دستور کار تبدیل نشده)"},
            new String[]{"PM انجام‌شده و به‌موقع",
                    "دستور کار PM تمام‌شده در بازه؛ به‌موقع یعنی حداکثر ۷ روز پس از گشایش تمام شده باشد"},
            new String[]{"PM معوق",
                    "برنامه PM فعال که سررسید بعدی آن گذشته است"},
            new String[]{"میانگین زمان پاسخ",
                    "از ثبت درخواست تعمیر تا گشایش دستور کار حاصل از آن، برای دستور کارهای گشوده‌شده در بازه"},
            new String[]{"میانگین زمان انجام",
                    "از گشایش تا انجام دستور کارهای تمام‌شده در بازه"},
            new String[]{"خرابی",
                    "دستور کار تعمیری گشوده‌شده در بازه"},
            new String[]{"MTBF (میانگین زمان بین خرابی‌ها)",
                    "ساعت کارکرد ÷ تعداد خرابی؛ ساعت کارکرد = تعداد دستگاه × روزهای بازه × ۲۴ − زمان خواب ثبت‌شده (فرض کارکرد شبانه‌روزی)"},
            new String[]{"MTTR (میانگین زمان تعمیر)",
                    "میانگین زمان خواب ثبت‌شده دستور کارهای تعمیری انجام‌شده بازه"},
            new String[]{"آپ‌تایم / دسترس‌پذیری",
                    "(ساعت دستگاه در بازه − زمان خواب ثبت‌شده) ÷ ساعت دستگاه در بازه × ۱۰۰؛ توقف ثبت‌نشده دیده نمی‌شود"},
            new String[]{"هزینه دوره",
                    "قطعات خالص از برگشت + اجرت ثبت‌شده دستور کارهای گشوده‌شده در بازه + سهم قرارداد سرویس به نسبت روزهای هم‌پوشانی با بازه"},
            new String[]{"داده کافی نیست",
                    "MTBF با کمتر از دو خرابی و MTTR با کمتر از دو زمان خواب ثبت‌شده نمایش داده نمی‌شود"});

    @Override
    public byte[] managerExcel(LocalDate from, LocalDate to,
                               Long locationId, Long categoryId) {
        DashboardDtos.Manager data = manager(from, to, locationId,
                categoryId);
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);
            writeSummarySheet(workbook, header, data);
            Sheet definitions = sheet(workbook, "تعریف شاخص‌ها");
            int d = writeRow(definitions, 0, header, "شاخص", "تعریف");
            for (String[] definition : DEFINITIONS) {
                d = writeRow(definitions, d, null, definition[0],
                        definition[1]);
            }
            for (String note : data.notes()) {
                d = writeRow(definitions, d, null, "محدودیت داده", note);
            }
            autoSize(definitions, 2);
            writeParetoSheet(workbook, header, "پارتو علت خرابی",
                    data.paretoByCause());
            writeParetoSheet(workbook, header, "پارتو حالت خرابی",
                    data.paretoByMode());
            writeParetoSheet(workbook, header, "پارتو سیستم خرابی",
                    data.paretoBySystem());
            writeReliabilitySheet(workbook, header, data);
            writeCostSheet(workbook, header, "هزینه هر بخش",
                    data.costByLocation());
            writeCostSheet(workbook, header, "هزینه هر دسته",
                    data.costByCategory());
            writeTrendSheet(workbook, header, data);
            writeFailureSheet(workbook, header, data);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("ساخت فایل اکسل ممکن نشد.", ex);
        }
    }

    private void writeSummarySheet(Workbook workbook, CellStyle header,
                                   DashboardDtos.Manager data) {
        DashboardDtos.Kpis k = data.kpis();
        Sheet sheet = sheet(workbook, "خلاصه KPI");
        int r = writeRow(sheet, 0, header, "داشبورد مدیر نگهدار سلامت",
                "مقدار");
        r = writeRow(sheet, r, null, "بازه",
                JalaliDate.format(data.from()) + " تا "
                        + JalaliDate.format(data.to()) + " ("
                        + data.periodDays() + " روز)");
        r = writeRow(sheet, r, null, "کل دستگاه‌ها", k.equipmentTotal());
        r = writeRow(sheet, r, null, "دستگاه فعال", k.activeEquipment());
        r = writeRow(sheet, r, null, "دستگاه خراب (در حال تعمیر)",
                k.inRepairEquipment());
        r = writeRow(sheet, r, null, "دستگاه خارج از سرویس",
                k.outOfServiceEquipment());
        r = writeRow(sheet, r, null, "دستگاه اسقاط‌شده",
                k.scrappedEquipment());
        r = writeRow(sheet, r, null, "دستور کار باز", k.openWorkOrders());
        r = writeRow(sheet, r, null, "دستور کار معوق (باز بیش از ۷ روز)",
                k.overdueWorkOrders());
        r = writeRow(sheet, r, null, "درخواست تعمیر در انتظار",
                k.pendingRepairRequests());
        r = writeRow(sheet, r, null, "PM انجام‌شده در بازه",
                k.pmCompleted());
        r = writeRow(sheet, r, null, "PM به‌موقع", k.pmOnTime());
        r = writeRow(sheet, r, null, "درصد PM به‌موقع",
                k.pmOnTimePct() == null ? "داده کافی نیست"
                        : k.pmOnTimePct());
        r = writeRow(sheet, r, null, "برنامه PM معوق", k.overduePmPlans());
        r = writeRow(sheet, r, null, "میانگین زمان پاسخ (ساعت)",
                k.avgResponseHours() == null ? "داده کافی نیست"
                        : k.avgResponseHours());
        r = writeRow(sheet, r, null, "میانگین زمان انجام (ساعت)",
                k.avgCompletionHours() == null ? "داده کافی نیست"
                        : k.avgCompletionHours());
        r = writeRow(sheet, r, null, "خرابی در بازه", k.failures());
        r = writeRow(sheet, r, null, "زمان خواب ثبت‌شده (ساعت)",
                k.downtimeHours());
        r = writeRow(sheet, r, null, "آپ‌تایم (٪)",
                k.uptimePct() == null ? "داده کافی نیست" : k.uptimePct());
        r = writeRow(sheet, r, null, "MTBF کلی (ساعت)",
                data.reliabilityOverall().mtbfHours() == null
                        ? "داده کافی نیست"
                        : data.reliabilityOverall().mtbfHours());
        r = writeRow(sheet, r, null, "MTTR کلی (ساعت)",
                data.reliabilityOverall().mttrHours() == null
                        ? "داده کافی نیست"
                        : data.reliabilityOverall().mttrHours());
        r = writeRow(sheet, r, null, "هزینه قطعات خالص (تومان)",
                k.partsCost());
        r = writeRow(sheet, r, null, "اجرت (تومان)", k.laborCost());
        r = writeRow(sheet, r, null, "سهم قرارداد سرویس (تومان)",
                k.contractCost());
        writeRow(sheet, r, null, "هزینه کل دوره (تومان)", k.totalCost());
        autoSize(sheet, 2);
    }

    private void writeParetoSheet(Workbook workbook, CellStyle header,
                                  String title,
                                  List<DashboardDtos.ParetoRow> rows) {
        Sheet sheet = sheet(workbook, title);
        int r = writeRow(sheet, 0, header, "عنوان", "تعداد خرابی",
                "درصد", "درصد تجمعی", "زمان خواب (ساعت)",
                "هزینه دستور کار (تومان)");
        for (DashboardDtos.ParetoRow row : rows) {
            r = writeRow(sheet, r, null, row.label(), row.count(),
                    row.pct(), row.cumulativePct(), row.downtimeHours(),
                    row.workOrderCost());
        }
        autoSize(sheet, 6);
    }

    private void writeReliabilitySheet(Workbook workbook, CellStyle header,
                                       DashboardDtos.Manager data) {
        Sheet sheet = sheet(workbook, "MTBF و MTTR و آپ‌تایم");
        int r = writeRow(sheet, 0, header, "گروه", "عنوان", "دستگاه",
                "خرابی", "زمان خواب (ساعت)", "MTBF (ساعت)",
                "MTTR (ساعت)", "نمونه MTTR", "آپ‌تایم (٪)");
        r = writeReliabilityRow(sheet, r, "کلی",
                data.reliabilityOverall());
        for (DashboardDtos.ReliabilityRow row
                : data.reliabilityByCategory()) {
            r = writeReliabilityRow(sheet, r, "دسته", row);
        }
        for (DashboardDtos.ReliabilityRow row
                : data.reliabilityByLocation()) {
            r = writeReliabilityRow(sheet, r, "بخش", row);
        }
        for (DashboardDtos.ReliabilityRow row : data.topFailureDevices()) {
            r = writeReliabilityRow(sheet, r, "دستگاه پرخرابی", row);
        }
        autoSize(sheet, 9);
    }

    private int writeReliabilityRow(Sheet sheet, int r, String group,
                                    DashboardDtos.ReliabilityRow row) {
        return writeRow(sheet, r, null, group, row.label(),
                row.equipmentCount(), row.failures(), row.downtimeHours(),
                row.mtbfHours() == null ? "داده کافی نیست"
                        : row.mtbfHours(),
                row.mttrHours() == null ? "داده کافی نیست"
                        : row.mttrHours(),
                row.mttrSamples(),
                row.uptimePct() == null ? "داده کافی نیست"
                        : row.uptimePct());
    }

    private void writeCostSheet(Workbook workbook, CellStyle header,
                                String title,
                                List<DashboardDtos.CostRow> rows) {
        Sheet sheet = sheet(workbook, title);
        int r = writeRow(sheet, 0, header, "عنوان", "دستگاه", "خرابی",
                "قطعات خالص (تومان)", "اجرت (تومان)",
                "سهم قرارداد (تومان)", "جمع (تومان)", "سهم از کل (٪)");
        for (DashboardDtos.CostRow row : rows) {
            r = writeRow(sheet, r, null, row.label(), row.equipmentCount(),
                    row.failures(), row.partsCost(), row.laborCost(),
                    row.contractCost(), row.totalCost(), row.sharePct());
        }
        autoSize(sheet, 8);
    }

    private void writeTrendSheet(Workbook workbook, CellStyle header,
                                 DashboardDtos.Manager data) {
        Sheet sheet = sheet(workbook, "روند ماهانه");
        int r = writeRow(sheet, 0, header, "ماه شمسی", "از", "تا",
                "خرابی", "PM انجام‌شده", "زمان خواب (ساعت)",
                "قطعات (تومان)", "اجرت (تومان)", "سهم قرارداد (تومان)",
                "جمع هزینه (تومان)");
        for (DashboardDtos.TrendRow row : data.trend()) {
            r = writeRow(sheet, r, null, row.label(),
                    JalaliDate.format(row.from()),
                    JalaliDate.format(row.to()), row.failures(),
                    row.pmCompleted(), row.downtimeHours(), row.partsCost(),
                    row.laborCost(), row.contractCost(), row.totalCost());
        }
        autoSize(sheet, 10);
    }

    private void writeFailureSheet(Workbook workbook, CellStyle header,
                                   DashboardDtos.Manager data) {
        Sheet sheet = sheet(workbook, "دستور کارهای تعمیری");
        int r = writeRow(sheet, 0, header, "شماره دستور کار", "کد دستگاه",
                "دستگاه", "بخش", "دسته", "سیستم خرابی", "حالت خرابی",
                "علت خرابی", "وضعیت", "تاریخ گشایش", "تاریخ انجام",
                "زمان خواب (ساعت)", "هزینه قطعه و اجرت (تومان)");
        for (DashboardDtos.FailureWorkOrder row
                : data.failureWorkOrders()) {
            r = writeRow(sheet, r, null, row.woNo(), row.equipmentCode(),
                    row.equipmentName(), row.locationName(),
                    row.categoryName(), row.systemLabel(), row.modeLabel(),
                    row.causeLabel(), row.status(),
                    row.openedAt() == null ? ""
                            : JalaliDate.format(
                                    row.openedAt().toLocalDate()),
                    row.completedAt() == null ? ""
                            : JalaliDate.format(
                                    row.completedAt().toLocalDate()),
                    row.downtimeHours() == null ? "" : row.downtimeHours(),
                    row.workOrderCost());
        }
        autoSize(sheet, 13);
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

    private static double hoursBetween(LocalDateTime start,
                                       LocalDateTime end) {
        return Duration.between(start, end).toMinutes() / 60.0;
    }

    private static Double average(List<Double> values) {
        if (values.isEmpty()) {
            return null;
        }
        return round1(values.stream().mapToDouble(Double::doubleValue)
                .average().orElse(0));
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static double round2(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? ZERO
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
