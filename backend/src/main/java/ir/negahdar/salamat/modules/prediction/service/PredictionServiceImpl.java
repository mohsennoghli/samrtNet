package ir.negahdar.salamat.modules.prediction.service;

import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.inventory.model.PartEquipment;
import ir.negahdar.salamat.modules.inventory.repository.PartEquipmentRepository;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.model.RiskAssessment;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.planned.repository.RiskAssessmentRepository;
import ir.negahdar.salamat.modules.prediction.model.PredictionAlert;
import ir.negahdar.salamat.modules.prediction.model.PredictionSettings;
import ir.negahdar.salamat.modules.prediction.repository.PredictionAlertRepository;
import ir.negahdar.salamat.modules.prediction.repository.PredictionSettingsRepository;
import ir.negahdar.salamat.modules.prediction.web.PredictionDtos;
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
 * پیاده‌سازی گام ۱۹. ویژگی هر دستگاه از داده واقعی خود برنامه
 * حساب می‌شود: سن و عمر مفید (گام ۱۵)، دستور کارهای تعمیری و روند
 * و MTBF و آخرین خرابی، آخرین PM و سررسید برنامه فعال، کلاس خطر و
 * AEM (گام ۸)، هزینه قطعه و اجرت ۱۲ ماه اخیر (گام ۱۴) و خرابی
 * هم‌مدل‌ها (گام ۱۳) و علت تکراری. امتیاز عامل‌ها در ai-service
 * پایتون حساب می‌شود و اگر خاموش بود جاوا با همان قواعد حساب
 * می‌کند؛ دلیل و پیشنهاد اقدام فارسی در جاوا از همان عامل‌ها
 * ساخته می‌شود تا هر دو مسیر یک حرف بزنند.
 *
 * <p>هشدار هم‌مدل‌ها هنگام ساخت دستور کار تعمیری، در بررسی دستی
 * صفحه و زمان‌بند روزانه ساخته می‌شود؛ اعلان داخل برنامه و
 * ایمیل/پیامک از مسیر یادآوری موجود (حالت تست تنظیمات یادآوری)
 * می‌رود و دوره خنک‌سازی از ارسال تکراری بی‌معنا جلوگیری
 * می‌کند.</p>
 */
@Service
@Transactional
public class PredictionServiceImpl implements PredictionService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "prediction:manage",
            "work_order:manage");
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final String METHOD_NOTE =
            "روش محاسبه: امتیاز خطر قاعده‌محور و شفاف است، نه مدل "
                    + "آموخته‌شده؛ از داده واقعی همین برنامه حساب "
                    + "می‌شود (سن و عمر مفید، خرابی و روند، MTBF، "
                    + "آخرین خرابی و PM، PM معوق، کلاس خطر و AEM، "
                    + "هزینه ۱۲ ماه اخیر و خرابی هم‌مدل‌ها) و برای هر "
                    + "دستگاه دلیلش دیده می‌شود. با داده کم (خرابی "
                    + "ثبت‌شده کم یا سن/AEM نامشخص) امتیاز فقط "
                    + "نشانه‌ای برای بازرسی است و دقت پیش‌بینی ادعا "
                    + "نمی‌شود؛ هرچه سابقه خرابی کامل‌تر ثبت شود، "
                    + "امتیاز قابل اعتمادتر می‌شود. دستگاه اسقاط‌شده، "
                    + "پیدا‌نشده و UTL در فهرست نیستند.";

    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final PmPlanRepository pmPlanRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final PartEquipmentRepository partEquipmentRepository;
    private final PredictionSettingsRepository settingsRepository;
    private final PredictionAlertRepository alertRepository;
    private final NotificationLogRepository logRepository;
    private final UserRepository userRepository;
    private final InAppNotificationService inAppNotificationService;
    private final ReminderService reminderService;
    private final PredictionPythonClient pythonClient;

    public PredictionServiceImpl(
            EquipmentRepository equipmentRepository,
            WorkOrderRepository workOrderRepository,
            WorkOrderPartRepository workOrderPartRepository,
            PmPlanRepository pmPlanRepository,
            RiskAssessmentRepository riskAssessmentRepository,
            PartEquipmentRepository partEquipmentRepository,
            PredictionSettingsRepository settingsRepository,
            PredictionAlertRepository alertRepository,
            NotificationLogRepository logRepository,
            UserRepository userRepository,
            InAppNotificationService inAppNotificationService,
            ReminderService reminderService,
            PredictionPythonClient pythonClient) {
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.partEquipmentRepository = partEquipmentRepository;
        this.settingsRepository = settingsRepository;
        this.alertRepository = alertRepository;
        this.logRepository = logRepository;
        this.userRepository = userRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.reminderService = reminderService;
        this.pythonClient = pythonClient;
    }

    // ---------- گزینه‌ها و گزارش ----------

    @Override
    @Transactional(readOnly = true)
    public PredictionDtos.Options options() {
        Map<Long, String> locations = new LinkedHashMap<>();
        Map<Long, String> categories = new LinkedHashMap<>();
        for (Equipment equipment : equipmentRepository.findAll()) {
            if (equipment.getLocation() != null) {
                locations.put(equipment.getLocation().getId(),
                        equipment.getLocation().getName());
            }
            if (equipment.getCategory() != null) {
                categories.put(equipment.getCategory().getId(),
                        equipment.getCategory().getName());
            }
        }
        return new PredictionDtos.Options(toOptions(locations),
                toOptions(categories));
    }

    private static List<PredictionDtos.Option> toOptions(
            Map<Long, String> map) {
        return map.entrySet().stream()
                .map(e -> new PredictionDtos.Option(e.getKey(),
                        e.getValue()))
                .sorted(Comparator.comparing(PredictionDtos.Option::name))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PredictionDtos.Report report(String level, Long locationId,
                                        Long categoryId, String q,
                                        String sort) {
        Computed computed = computeAll();
        List<PredictionDtos.Row> all = computed.rows().stream()
                .filter(r -> isPredictable(r.status())).toList();
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<PredictionDtos.Row> rows = new ArrayList<>(all.stream()
                .filter(r -> level == null || level.isBlank()
                        || level.trim().equalsIgnoreCase(r.level()))
                .filter(r -> locationId == null
                        || locationId.equals(r.locationId()))
                .filter(r -> categoryId == null
                        || categoryId.equals(r.categoryId()))
                .filter(r -> needle.isEmpty()
                        || contains(r.code(), needle)
                        || contains(r.name(), needle)
                        || contains(r.model(), needle)
                        || contains(r.manufacturerName(), needle)
                        || contains(r.locationName(), needle)
                        || contains(r.categoryName(), needle))
                .toList());
        rows.sort(rowComparator(sort));
        return new PredictionDtos.Report(stats(all), rows,
                computed.trend(), computed.pareto(), computed.engine(),
                engineLabel(computed.engine()), METHOD_NOTE,
                toSettingsDto(loadSettings()));
    }

    private static Comparator<PredictionDtos.Row> rowComparator(
            String sort) {
        return switch (sort == null ? "" : sort) {
            case "scoreAsc" -> Comparator
                    .comparingInt(PredictionDtos.Row::score)
                    .thenComparing(PredictionDtos.Row::code);
            case "failuresDesc" -> Comparator
                    .comparingInt(PredictionDtos.Row::failures12)
                    .reversed()
                    .thenComparing(Comparator
                            .comparingInt(PredictionDtos.Row::score)
                            .reversed())
                    .thenComparing(PredictionDtos.Row::code);
            case "mtbfAsc" -> Comparator
                    .comparing((PredictionDtos.Row r) -> r.mtbfDays() == null
                            ? Double.MAX_VALUE : r.mtbfDays())
                    .thenComparing(PredictionDtos.Row::code);
            default -> Comparator
                    .comparingInt(PredictionDtos.Row::score).reversed()
                    .thenComparing(Comparator
                            .comparingInt(PredictionDtos.Row::failures12)
                            .reversed())
                    .thenComparing(PredictionDtos.Row::code);
        };
    }

    @Override
    @Transactional(readOnly = true)
    public PredictionDtos.Detail detail(Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه پیدا نشد."));
        Computed computed = computeAll();
        PredictionDtos.Row row = computed.rows().stream()
                .filter(r -> r.equipmentId().equals(equipment.getId()))
                .findFirst().orElseThrow(() -> new NotFoundException(
                        "دستگاه پیدا نشد."));
        List<PredictionDtos.AlertItem> alerts = alertRepository
                .findByEquipmentIdOrderByCreatedAtDescIdDesc(equipmentId)
                .stream().map(this::toAlertItem).toList();
        List<PredictionDtos.RecentFailure> recent = computed
                .failuresByEquipment()
                .getOrDefault(equipmentId, List.of()).stream()
                .sorted(Comparator.comparing(WorkOrder::getOpenedAt,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed())
                .limit(8)
                .map(wo -> new PredictionDtos.RecentFailure(wo.getWoNo(),
                        wo.getOpenedAt(),
                        wo.getStatus() == null ? null
                                : wo.getStatus().name(),
                        wo.getFailureCause() == null ? null
                                : wo.getFailureCause().getName()))
                .toList();
        return new PredictionDtos.Detail(row, alerts, recent,
                computed.engine(), engineLabel(computed.engine()),
                METHOD_NOTE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PredictionDtos.Row> topRisk(int limit) {
        return computeAll().rows().stream()
                .filter(r -> isPredictable(r.status()))
                .sorted(rowComparator("scoreDesc"))
                .limit(Math.max(1, limit)).toList();
    }

    private static boolean isPredictable(String status) {
        return !"SCRAPPED".equals(status)
                && !"MISSING".equals(status)
                && !"UNABLE_TO_LOCATE".equals(status);
    }

    private static String engineLabel(String engine) {
        return "PYTHON".equals(engine)
                ? "محاسبه در ai-service پایتون روی داده واقعی برنامه"
                : "سرویس پایتون در دسترس نیست؛ محاسبه با همان قواعد "
                        + "در جاوا انجام شد (fallback)";
    }

    // ---------- تنظیمات ----------

    @Override
    @Transactional(readOnly = true)
    public PredictionDtos.Settings settings() {
        return toSettingsDto(loadSettings());
    }

    @Override
    public PredictionDtos.Settings updateSettings(
            PredictionDtos.SettingsRequest dto) {
        requireManage();
        if (!(dto.criticalThreshold() > dto.highThreshold()
                && dto.highThreshold() > dto.mediumThreshold())) {
            throw new IllegalArgumentException(
                    "آستانه‌ها باید نزولی باشند: بحرانی بزرگ‌تر از بالا "
                            + "و بالا بزرگ‌تر از متوسط.");
        }
        PredictionSettings settings = loadSettings();
        settings.setCriticalThreshold(dto.criticalThreshold());
        settings.setHighThreshold(dto.highThreshold());
        settings.setMediumThreshold(dto.mediumThreshold());
        settings.setAlertsEnabled(dto.alertsEnabled());
        settings.setSameModelFailureThreshold(
                dto.sameModelFailureThreshold());
        settings.setSameModelWindowDays(dto.sameModelWindowDays());
        settings.setAlertCooldownDays(dto.alertCooldownDays());
        settingsRepository.save(settings);
        return toSettingsDto(settings);
    }

    private PredictionSettings loadSettings() {
        return settingsRepository
                .findById(PredictionSettings.SINGLETON_ID)
                .orElseGet(() -> settingsRepository.save(
                        new PredictionSettings()));
    }

    private static PredictionDtos.Settings toSettingsDto(
            PredictionSettings settings) {
        return new PredictionDtos.Settings(
                settings.getCriticalThreshold(),
                settings.getHighThreshold(),
                settings.getMediumThreshold(),
                settings.isAlertsEnabled(),
                settings.getSameModelFailureThreshold(),
                settings.getSameModelWindowDays(),
                settings.getAlertCooldownDays());
    }

    // ---------- محاسبه روی داده واقعی ----------

    private record Computed(
            List<PredictionDtos.Row> rows,
            List<PredictionDtos.TrendMonth> trend,
            List<PredictionDtos.ParetoRow> pareto,
            String engine,
            Map<Long, List<WorkOrder>> failuresByEquipment,
            Map<String, List<Equipment>> groups) {
    }

    /** تجمیع خام هر دستگاه پیش از امتیازدهی. */
    private static final class Agg {
        final Equipment equipment;
        int failuresTotal;
        int failures12;
        int failuresPrev12;
        int failures90;
        LocalDate firstFailure;
        LocalDate lastFailure;
        LocalDate lastPm;
        BigDecimal cost12 = ZERO;
        final Map<String, Integer> causeCount12 = new HashMap<>();

        Agg(Equipment equipment) {
            this.equipment = equipment;
        }
    }

    private Computed computeAll() {
        LocalDate today = LocalDate.now();
        PredictionSettings settings = loadSettings();
        List<Equipment> allEquipment = equipmentRepository.findAll();
        Map<Long, Agg> aggs = new LinkedHashMap<>();
        for (Equipment equipment : allEquipment) {
            aggs.put(equipment.getId(), new Agg(equipment));
        }
        Map<Long, BigDecimal> partsByWo = new HashMap<>();
        for (WorkOrderPart part : workOrderPartRepository.findAll()) {
            partsByWo.merge(part.getWorkOrder().getId(), part.netCost(),
                    BigDecimal::add);
        }
        Map<Long, List<WorkOrder>> failuresByEquipment = new HashMap<>();
        Map<String, Integer> paretoCounts = new HashMap<>();
        Map<String, Integer> trendCounts = new LinkedHashMap<>();
        Map<String, BigDecimal> trendCosts = new LinkedHashMap<>();
        List<String> trendKeys = trendKeys(today);
        for (String key : trendKeys) {
            trendCounts.put(key, 0);
            trendCosts.put(key, ZERO);
        }
        LocalDateTime from12 = today.minusDays(365).atStartOfDay();
        LocalDateTime fromPrev12 = today.minusDays(730).atStartOfDay();
        LocalDateTime from90 = today.minusDays(90).atStartOfDay();
        for (WorkOrder wo : workOrderRepository.findAll()) {
            Agg agg = aggs.get(wo.getEquipment().getId());
            if (agg == null || wo.getOpenedAt() == null) {
                continue;
            }
            LocalDate opened = wo.getOpenedAt().toLocalDate();
            boolean in12 = !wo.getOpenedAt().isBefore(from12);
            if (in12) {
                BigDecimal labor = wo.getLaborCost() == null ? ZERO
                        : wo.getLaborCost();
                agg.cost12 = agg.cost12.add(labor).add(
                        partsByWo.getOrDefault(wo.getId(), ZERO));
            }
            if (wo.getType() == WorkOrderType.PM) {
                if (agg.lastPm == null || opened.isAfter(agg.lastPm)) {
                    agg.lastPm = opened;
                }
                continue;
            }
            if (wo.getType() != WorkOrderType.REPAIR) {
                continue;
            }
            failuresByEquipment
                    .computeIfAbsent(agg.equipment.getId(),
                            k -> new ArrayList<>()).add(wo);
            agg.failuresTotal++;
            if (agg.firstFailure == null
                    || opened.isBefore(agg.firstFailure)) {
                agg.firstFailure = opened;
            }
            if (agg.lastFailure == null
                    || opened.isAfter(agg.lastFailure)) {
                agg.lastFailure = opened;
            }
            if (in12) {
                agg.failures12++;
                String cause = wo.getFailureCause() == null
                        ? "علت ثبت نشده"
                        : wo.getFailureCause().getName();
                paretoCounts.merge(cause, 1, Integer::sum);
                if (wo.getFailureCause() != null) {
                    agg.causeCount12.merge(cause, 1, Integer::sum);
                }
            } else if (!wo.getOpenedAt().isBefore(fromPrev12)) {
                agg.failuresPrev12++;
            }
            if (!wo.getOpenedAt().isBefore(from90)) {
                agg.failures90++;
            }
            String key = trendKey(opened);
            if (trendCounts.containsKey(key)) {
                trendCounts.merge(key, 1, Integer::sum);
                BigDecimal labor = wo.getLaborCost() == null ? ZERO
                        : wo.getLaborCost();
                trendCosts.merge(key, labor.add(
                        partsByWo.getOrDefault(wo.getId(), ZERO)),
                        BigDecimal::add);
            }
        }
        Map<Long, PmPlan> nextPlan = new HashMap<>();
        for (PmPlan plan : pmPlanRepository.findAll()) {
            if (!plan.isActive() || plan.getEquipment() == null
                    || plan.getNextDueDate() == null) {
                continue;
            }
            Long equipmentId = plan.getEquipment().getId();
            PmPlan current = nextPlan.get(equipmentId);
            if (current == null || plan.getNextDueDate()
                    .isBefore(current.getNextDueDate())) {
                nextPlan.put(equipmentId, plan);
            }
        }
        Map<Long, RiskAssessment> risk = new HashMap<>();
        for (RiskAssessment assessment : riskAssessmentRepository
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
        Map<String, List<Equipment>> groups = new LinkedHashMap<>();
        for (Equipment equipment : allEquipment) {
            groups.computeIfAbsent(groupKey(equipment),
                    k -> new ArrayList<>()).add(equipment);
        }

        List<FailureRiskScoring.Features> features = new ArrayList<>();
        Map<Long, FailureRiskScoring.Features> featuresById =
                new HashMap<>();
        for (Agg agg : aggs.values()) {
            FailureRiskScoring.Features feature = featuresOf(agg, today,
                    nextPlan.get(agg.equipment.getId()),
                    risk.get(agg.equipment.getId()), groups, aggs);
            features.add(feature);
            featuresById.put(agg.equipment.getId(), feature);
        }
        Map<Long, Map<String, Integer>> pythonPoints =
                pythonClient.scoreAll(features);
        String engine = pythonPoints != null ? "PYTHON" : "JAVA_FALLBACK";

        List<PredictionDtos.Row> rows = new ArrayList<>();
        for (Agg agg : aggs.values()) {
            FailureRiskScoring.Features feature =
                    featuresById.get(agg.equipment.getId());
            Map<String, Integer> points = pythonPoints != null
                    ? pythonPoints.get(agg.equipment.getId())
                    : FailureRiskScoring.factorPoints(feature);
            if (points == null) {
                points = FailureRiskScoring.factorPoints(feature);
            }
            rows.add(toRow(agg, feature, points, today, settings,
                    nextPlan.get(agg.equipment.getId()),
                    risk.get(agg.equipment.getId()),
                    lowStock.getOrDefault(agg.equipment.getId(),
                            List.of()),
                    groups.getOrDefault(groupKey(agg.equipment),
                            List.of()).size()));
        }
        List<PredictionDtos.TrendMonth> trend = trendKeys.stream()
                .map(key -> new PredictionDtos.TrendMonth(
                        trendLabel(key), trendCounts.get(key),
                        money(trendCosts.get(key))))
                .toList();
        return new Computed(rows, trend, pareto(paretoCounts), engine,
                failuresByEquipment, groups);
    }

    private FailureRiskScoring.Features featuresOf(
            Agg agg, LocalDate today, PmPlan plan,
            RiskAssessment risk, Map<String, List<Equipment>> groups,
            Map<Long, Agg> aggs) {
        Equipment equipment = agg.equipment;
        Double ageYears = ageYears(equipment, today);
        Double ageRatio = ageYears != null
                && equipment.getExpectedLifeYears() != null
                && equipment.getExpectedLifeYears() > 0
                ? ageYears / equipment.getExpectedLifeYears() : null;
        Double mtbf = mtbfDays(agg);
        Integer daysSinceFailure = agg.lastFailure == null ? null
                : (int) ChronoUnit.DAYS.between(agg.lastFailure, today);
        boolean hasPlan = plan != null;
        Integer pmOverdue = hasPlan
                ? Math.max(0, (int) ChronoUnit.DAYS.between(
                        plan.getNextDueDate(), today)) : null;
        Integer pmDueIn = hasPlan
                ? (int) ChronoUnit.DAYS.between(today,
                        plan.getNextDueDate()) : null;
        BigDecimal replacement = equipment.getReplacementCostEstimate()
                != null ? equipment.getReplacementCostEstimate()
                : equipment.getPurchasePrice();
        Double costRatio = replacement != null
                && replacement.signum() > 0
                ? agg.cost12.doubleValue() / replacement.doubleValue()
                : null;
        int groupFailures90 = 0;
        for (Equipment member : groups.getOrDefault(
                groupKey(equipment), List.of())) {
            if (!member.getId().equals(equipment.getId())) {
                Agg memberAgg = aggs.get(member.getId());
                if (memberAgg != null) {
                    groupFailures90 += memberAgg.failures90;
                }
            }
        }
        int repeatCause = agg.causeCount12.values().stream()
                .mapToInt(Integer::intValue).max().orElse(0);
        return new FailureRiskScoring.Features(equipment.getId(),
                ageRatio, agg.failures12, agg.failuresPrev12, mtbf,
                daysSinceFailure, hasPlan, pmOverdue, pmDueIn,
                risk == null ? null : risk.getRiskScore(),
                risk == null || risk.getDeviceRiskClass() == null ? null
                        : risk.getDeviceRiskClass().name(),
                costRatio, groupFailures90, repeatCause);
    }

    /** MTBF از فاصله اولین تا آخرین خرابی؛ با کمتر از دو خرابی تعریف نمی‌شود. */
    private static Double mtbfDays(Agg agg) {
        if (agg.failuresTotal < 2 || agg.firstFailure == null
                || agg.lastFailure == null) {
            return null;
        }
        long span = ChronoUnit.DAYS.between(agg.firstFailure,
                agg.lastFailure);
        if (span <= 0) {
            return 0.0;
        }
        return Math.round(span / (double) (agg.failuresTotal - 1) * 10.0)
                / 10.0;
    }

    private static Double ageYears(Equipment equipment, LocalDate today) {
        if (equipment.getPurchaseDate() == null) {
            return null;
        }
        return Math.round(ChronoUnit.DAYS.between(
                equipment.getPurchaseDate(), today) / 365.25 * 10.0)
                / 10.0;
    }

    private PredictionDtos.Row toRow(
            Agg agg, FailureRiskScoring.Features feature,
            Map<String, Integer> points, LocalDate today,
            PredictionSettings settings, PmPlan plan,
            RiskAssessment risk, List<String> lowStockParts,
            int sameModelCount) {
        Equipment equipment = agg.equipment;
        int score = FailureRiskScoring.score(points);
        String level = FailureRiskScoring.levelOf(score,
                settings.getCriticalThreshold(),
                settings.getHighThreshold(),
                settings.getMediumThreshold());
        Double ageYears = ageYears(equipment, today);
        Double remaining = ageYears != null
                && equipment.getExpectedLifeYears() != null
                ? Math.round((equipment.getExpectedLifeYears() - ageYears)
                        * 10.0) / 10.0 : null;
        List<PredictionDtos.Factor> factors = factorsOf(agg, feature,
                points, today, plan, risk, sameModelCount);
        List<String> reasons = factors.stream()
                .filter(f -> f.points() > 0)
                .sorted(Comparator.comparingInt(
                        PredictionDtos.Factor::points).reversed())
                .map(PredictionDtos.Factor::detail).toList();
        String quality = dataQuality(agg, ageYears, risk);
        return new PredictionDtos.Row(
                equipment.getId(), equipment.getCode(), equipment.getName(),
                equipment.getManufacturer() == null ? null
                        : equipment.getManufacturer().getName(),
                equipment.getModel(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getId(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getName(),
                equipment.getCategory() == null ? null
                        : equipment.getCategory().getId(),
                equipment.getCategory() == null ? null
                        : equipment.getCategory().getName(),
                equipment.getStatus().name(),
                equipment.getStatus().label(),
                equipment.getResponsibleUser() == null ? null
                        : equipment.getResponsibleUser().getFullName(),
                score, level, FailureRiskScoring.levelLabelFa(level),
                ageYears, equipment.getExpectedLifeYears(), remaining,
                agg.failuresTotal, agg.failures12, agg.failuresPrev12,
                agg.failures90, trendLabelOf(agg),
                feature.mtbfDays(), agg.lastFailure,
                feature.daysSinceLastFailure(), agg.lastPm,
                agg.lastPm == null ? null
                        : (int) ChronoUnit.DAYS.between(agg.lastPm, today),
                plan == null ? null : plan.getNextDueDate(),
                feature.pmOverdueDays(), feature.hasActivePmPlan(),
                feature.deviceRiskClass(),
                risk == null || risk.getDeviceRiskClass() == null ? null
                        : risk.getDeviceRiskClass().labelFa(),
                feature.aemScore(), money(agg.cost12),
                feature.costRatio12() == null ? null
                        : Math.round(feature.costRatio12() * 1000.0) / 10.0,
                sameModelCount, feature.sameModelFailures90(),
                feature.repeatCauseCount12(), lowStockParts,
                quality, qualityLabel(quality), factors, reasons,
                actionsOf(agg, feature, level, lowStockParts));
    }

    private static String dataQuality(Agg agg, Double ageYears,
                                      RiskAssessment risk) {
        if (agg.failuresTotal >= 3 && ageYears != null && risk != null) {
            return "HIGH";
        }
        if (agg.failuresTotal >= 1
                || (ageYears != null && risk != null)) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private static String qualityLabel(String quality) {
        return switch (quality) {
            case "HIGH" -> "داده کافی";
            case "MEDIUM" -> "داده متوسط";
            default -> "داده کم — فقط نشانه بازرسی";
        };
    }

    private static String trendLabelOf(Agg agg) {
        if (agg.failures12 == 0 && agg.failuresPrev12 == 0) {
            return "بدون خرابی ثبت‌شده در دو سال اخیر";
        }
        if (agg.failures12 > agg.failuresPrev12) {
            return "رو به افزایش";
        }
        if (agg.failures12 < agg.failuresPrev12) {
            return "رو به کاهش";
        }
        return "ثابت";
    }

    private List<PredictionDtos.Factor> factorsOf(
            Agg agg, FailureRiskScoring.Features f,
            Map<String, Integer> points, LocalDate today, PmPlan plan,
            RiskAssessment risk, int sameModelCount) {
        Equipment equipment = agg.equipment;
        Double ageYears = ageYears(equipment, today);
        List<PredictionDtos.Factor> factors = new ArrayList<>();
        factors.add(factor("AGE", "سن و عمر باقی‌مانده", points,
                ageYears == null
                        ? "تاریخ خرید ثبت نشده است؛ سن نامشخص و این "
                                + "عامل صفر است (داده کافی نیست)."
                        : "سن دستگاه " + fa(ageYears) + " سال از عمر "
                                + "مفید "
                                + (equipment.getExpectedLifeYears() == null
                                        ? "نامشخص"
                                        : equipment.getExpectedLifeYears()
                                                + " سال")
                                + " است"
                                + (f.ageRatio() != null
                                        && f.ageRatio() >= 1
                                        ? " و از عمر مفید گذشته است."
                                        : ".")));
        factors.add(factor("FAILURES", "تعداد و روند خرابی", points,
                "در ۱۲ ماه اخیر " + agg.failures12 + " خرابی و در ۱۲ "
                        + "ماه پیش از آن " + agg.failuresPrev12
                        + " خرابی ثبت شده است (روند: "
                        + trendLabelOf(agg) + ")؛ کل خرابی‌ها "
                        + agg.failuresTotal + " مورد."));
        factors.add(factor("MTBF", "MTBF (میانگین زمان بین خرابی‌ها)",
                points,
                f.mtbfDays() == null
                        ? "با کمتر از دو خرابی ثبت‌شده MTBF تعریف "
                                + "نمی‌شود؛ این عامل صفر است (داده کافی "
                                + "نیست)."
                        : "MTBF دستگاه " + fa(f.mtbfDays())
                                + " روز است."));
        factors.add(factor("RECENCY", "تازگی آخرین خرابی", points,
                agg.lastFailure == null
                        ? "خرابی ثبت‌شده‌ای ندارد."
                        : "آخرین خرابی " + f.daysSinceLastFailure()
                                + " روز پیش بود ("
                                + JalaliDate.format(agg.lastFailure)
                                + ")."));
        factors.add(factor("PM", "PM معوق یا نزدیک و آخرین PM", points,
                pmDetail(agg, f, plan, today)));
        factors.add(factor("RISK_CLASS", "کلاس خطر و AEM", points,
                risk == null
                        ? "ارزیابی کلاس خطر/AEM ثبت نشده است؛ این عامل "
                                + "صفر است (داده کافی نیست)."
                        : "کلاس خطر "
                                + (risk.getDeviceRiskClass() == null
                                        ? "نامشخص"
                                        : risk.getDeviceRiskClass()
                                                .labelFa())
                                + " و امتیاز AEM "
                                + (risk.getRiskScore() == null
                                        ? "نامشخص" : risk.getRiskScore())
                                + " است."));
        factors.add(factor("COST", "هزینه تعمیر ۱۲ ماه اخیر", points,
                "هزینه قطعه و اجرت ۱۲ ماه اخیر "
                        + money(agg.cost12).toPlainString() + " تومان"
                        + (f.costRatio12() == null
                                ? " است و قیمت جایگزینی/خرید برای نسبت "
                                        + "گرفتن ثبت نشده است."
                                : "، یعنی "
                                        + fa(Math.round(
                                                f.costRatio12() * 1000.0)
                                                / 10.0)
                                        + "٪ قیمت جایگزینی است.")));
        factors.add(factor("SAME_MODEL", "خرابی تکراری هم‌مدل‌ها", points,
                sameModelCount <= 1
                        ? "دستگاه هم‌مدلی در برنامه نیست"
                                + repeatDetail(f)
                        : "گروه هم‌مدل " + sameModelCount + " دستگاه "
                                + "دارد و هم‌مدل‌ها در ۹۰ روز اخیر "
                                + f.sameModelFailures90()
                                + " خرابی داشته‌اند"
                                + repeatDetail(f)));
        return factors;
    }

    private static String repeatDetail(
            FailureRiskScoring.Features f) {
        return f.repeatCauseCount12() >= 2
                ? " و یک علت خرابی در ۱۲ ماه اخیر "
                        + f.repeatCauseCount12()
                        + " بار روی همین دستگاه تکرار شده است."
                : ".";
    }

    private static String pmDetail(Agg agg,
                                   FailureRiskScoring.Features f,
                                   PmPlan plan, LocalDate today) {
        String lastPm = agg.lastPm == null
                ? "PM انجام‌شده‌ای ثبت نشده است"
                : "آخرین PM "
                        + ChronoUnit.DAYS.between(agg.lastPm, today)
                        + " روز پیش بود (" + JalaliDate.format(agg.lastPm)
                        + ")";
        if (!f.hasActivePmPlan()) {
            return "برنامه PM فعالی ندارد؛ " + lastPm + ".";
        }
        if (f.pmOverdueDays() != null && f.pmOverdueDays() > 0) {
            return "PM " + f.pmOverdueDays() + " روز معوق است "
                    + "(سررسید "
                    + JalaliDate.format(plan.getNextDueDate()) + ")؛ "
                    + lastPm + ".";
        }
        return "سررسید PM بعدی "
                + JalaliDate.format(plan.getNextDueDate()) + " است؛ "
                + lastPm + ".";
    }

    private static PredictionDtos.Factor factor(
            String key, String label, Map<String, Integer> points,
            String detail) {
        return new PredictionDtos.Factor(key, label,
                points.getOrDefault(key, 0),
                FailureRiskScoring.FACTOR_MAX.getOrDefault(key, 0),
                detail);
    }

    private List<PredictionDtos.Action> actionsOf(
            Agg agg, FailureRiskScoring.Features f, String level,
            List<String> lowStockParts) {
        List<PredictionDtos.Action> actions = new ArrayList<>();
        if ("CRITICAL".equals(level)) {
            actions.add(new PredictionDtos.Action("URGENT_INSPECTION",
                    "بازرسی فوری و تصمیم ادامه کار",
                    "خطر بحرانی است؛ پیش از ادامه کار بالینی بازرسی "
                            + "شود و در صورت نیاز دستگاه جایگزین "
                            + "گذاشته شود.", "loaners"));
        }
        if (!f.hasActivePmPlan()
                || (f.pmOverdueDays() != null && f.pmOverdueDays() > 0)
                || (f.pmDueInDays() != null && f.pmDueInDays() <= 30)) {
            actions.add(new PredictionDtos.Action("PM_EARLY",
                    f.hasActivePmPlan() ? "PM را زودتر انجام دهید"
                            : "برای دستگاه برنامه PM بسازید",
                    f.hasActivePmPlan()
                            ? "PM معوق یا نزدیک است؛ جلو انداختن آن "
                                    + "ارزان‌ترین کاهش خطر است."
                            : "بدون برنامه PM فعال، خرابی بعدی دیر دیده "
                                    + "می‌شود.", "pm"));
        }
        if (agg.failures12 >= 3
                || ("HIGH".equals(level) && agg.failures12 >= 2)) {
            actions.add(new PredictionDtos.Action("INSPECTION",
                    "بازرسی و ریشه‌یابی خرابی تکراری",
                    "خرابی در ۱۲ ماه اخیر تکرار شده است؛ علت ریشه‌ای "
                            + "و قطعه فرسوده بررسی شود.", "workorders"));
        }
        if (!lowStockParts.isEmpty() || f.sameModelFailures90() >= 2) {
            actions.add(new PredictionDtos.Action("SPARE_PART",
                    "قطعه آماده نگه دارید",
                    !lowStockParts.isEmpty()
                            ? "قطعه مرتبط زیر حداقل انبار است: "
                                    + String.join("، ", lowStockParts)
                            : "هم‌مدل‌ها تازه خراب شده‌اند؛ قطعه "
                                    + "پرمصرف گروه آماده باشد.",
                    "inventory"));
        }
        if (f.sameModelFailures90() >= 1) {
            actions.add(new PredictionDtos.Action("SAME_MODEL",
                    "اقدام گروهی هم‌مدل‌ها",
                    "خرابی هم‌مدل‌ها دیده شده است؛ PM یا هشدار گروهی "
                            + "برای همه گروه بررسی شود.", "samemodel"));
        }
        if ((f.ageRatio() != null && f.ageRatio() >= 0.85)
                || (f.costRatio12() != null && f.costRatio12() >= 0.25)) {
            actions.add(new PredictionDtos.Action("OVERHAUL_REPLACE",
                    "بازسازی یا تعویض را بررسی کنید",
                    "سن یا هزینه تعمیر به مرز اقتصادی نزدیک است؛ "
                            + "پیشنهاد تعمیر/تعویض دستگاه دیده شود.",
                    "lifecycle"));
        }
        if (actions.isEmpty()) {
            actions.add(new PredictionDtos.Action("MONITOR",
                    "پایش عادی",
                    "نشانه خطر جدی نیست؛ PM طبق برنامه و ثبت دقیق "
                            + "خرابی‌ها ادامه پیدا کند.", "pm"));
        }
        return actions;
    }

    private PredictionDtos.Stats stats(List<PredictionDtos.Row> rows) {
        int low = 0;
        int medium = 0;
        int high = 0;
        int critical = 0;
        int frequent = 0;
        int pmOverdue = 0;
        int failures12 = 0;
        int withoutHistory = 0;
        long scoreSum = 0;
        for (PredictionDtos.Row row : rows) {
            switch (row.level()) {
                case "CRITICAL" -> critical++;
                case "HIGH" -> high++;
                case "MEDIUM" -> medium++;
                default -> low++;
            }
            if (row.failures12() >= 3) {
                frequent++;
            }
            if (row.pmOverdueDays() != null && row.pmOverdueDays() > 0) {
                pmOverdue++;
            }
            failures12 += row.failures12();
            if (row.failuresTotal() == 0) {
                withoutHistory++;
            }
            scoreSum += row.score();
        }
        double average = rows.isEmpty() ? 0
                : Math.round(scoreSum * 10.0 / rows.size()) / 10.0;
        return new PredictionDtos.Stats(rows.size(), low, medium, high,
                critical, high + critical, frequent, pmOverdue,
                (int) alertRepository.countByStatus("OPEN"), average,
                failures12, withoutHistory);
    }

    private static List<PredictionDtos.ParetoRow> pareto(
            Map<String, Integer> counts) {
        int total = counts.values().stream().mapToInt(Integer::intValue)
                .sum();
        List<Map.Entry<String, Integer>> sorted = counts.entrySet()
                .stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue()
                        .reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(10).toList();
        List<PredictionDtos.ParetoRow> rows = new ArrayList<>();
        double cumulative = 0;
        for (Map.Entry<String, Integer> entry : sorted) {
            double share = total == 0 ? 0
                    : Math.round(entry.getValue() * 1000.0 / total)
                            / 10.0;
            cumulative = Math.round((cumulative + share) * 10.0) / 10.0;
            rows.add(new PredictionDtos.ParetoRow(entry.getKey(),
                    entry.getValue(), share, Math.min(cumulative, 100)));
        }
        return rows;
    }

    /** کلید ۱۲ ماه شمسی اخیر، قدیمی به تازه. */
    private static List<String> trendKeys(LocalDate today) {
        int[] parts = JalaliDate.parts(today);
        List<String> keys = new ArrayList<>();
        int year = parts[0];
        int month = parts[1];
        for (int i = 11; i >= 0; i--) {
            int m = month - i;
            int y = year;
            while (m <= 0) {
                m += 12;
                y--;
            }
            keys.add(y + "-" + m);
        }
        return keys;
    }

    private static String trendKey(LocalDate date) {
        int[] parts = JalaliDate.parts(date);
        return parts[0] + "-" + parts[1];
    }

    private static String trendLabel(String key) {
        String[] split = key.split("-");
        return JalaliDate.monthName(Integer.parseInt(split[1])) + " "
                + split[0];
    }

    static String groupKey(Equipment equipment) {
        String manufacturer = equipment.getManufacturer() == null ? ""
                : equipment.getManufacturer().getName().trim()
                        .toLowerCase(Locale.ROOT);
        String model = equipment.getModel() == null ? ""
                : equipment.getModel().trim().toLowerCase(Locale.ROOT);
        String category = equipment.getCategory() == null ? ""
                : String.valueOf(equipment.getCategory().getId());
        return manufacturer + "|" + model + "|" + category;
    }

    private static boolean contains(String value, String needle) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String fa(double value) {
        return String.valueOf(value).replace(".0", "");
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? ZERO
                : value.setScale(0, RoundingMode.HALF_UP);
    }

    // ---------- هشدار هم‌مدل‌ها و پرخطرها ----------

    @Override
    @Transactional(readOnly = true)
    public List<PredictionDtos.AlertItem> alerts(String status) {
        return alertRepository.findAllByOrderByCreatedAtDescIdDesc()
                .stream()
                .filter(a -> status == null || status.isBlank()
                        || status.trim().equalsIgnoreCase(a.getStatus()))
                .map(this::toAlertItem).toList();
    }

    @Override
    public PredictionDtos.ScanResult scanAlerts(boolean requireManage) {
        if (requireManage) {
            requireManage();
        }
        PredictionSettings settings = loadSettings();
        if (!settings.isAlertsEnabled()) {
            return new PredictionDtos.ScanResult(0, 0, 0, 0,
                    "هشدار پیش‌بینی خرابی در تنظیمات خاموش است.");
        }
        Computed computed = computeAll();
        Map<Long, PredictionDtos.Row> rowById = new HashMap<>();
        for (PredictionDtos.Row row : computed.rows()) {
            rowById.put(row.equipmentId(), row);
        }
        LocalDateTime cooldownFrom = LocalDateTime.now()
                .minusDays(settings.getAlertCooldownDays());
        int[] counters = new int[4];
        // الگوی خرابی گروه هم‌مدل در بازه تنظیمات.
        LocalDateTime windowFrom = LocalDate.now()
                .minusDays(settings.getSameModelWindowDays())
                .atStartOfDay();
        for (Map.Entry<String, List<Equipment>> entry
                : computed.groups().entrySet()) {
            List<Equipment> members = entry.getValue().stream()
                    .filter(e -> isPredictable(e.getStatus().name()))
                    .toList();
            if (members.size() < 2) {
                continue;
            }
            int groupFailures = 0;
            for (Equipment member : members) {
                for (WorkOrder wo : computed.failuresByEquipment()
                        .getOrDefault(member.getId(), List.of())) {
                    if (wo.getOpenedAt() != null
                            && !wo.getOpenedAt().isBefore(windowFrom)) {
                        groupFailures++;
                    }
                }
            }
            if (groupFailures < settings
                    .getSameModelFailureThreshold()) {
                continue;
            }
            if (settings.getAlertCooldownDays() > 0
                    && alertRepository
                            .existsByGroupKeyAndAlertTypeAndCreatedAtAfter(
                                    entry.getKey(), "GROUP_PATTERN",
                                    cooldownFrom)) {
                counters[3]++;
                continue;
            }
            Equipment sample = members.get(0);
            for (Equipment member : members) {
                PredictionDtos.Row row = rowById.get(member.getId());
                String title = "هشدار الگوی خرابی هم‌مدل‌ها: "
                        + member.getName() + " (" + member.getCode()
                        + ")";
                String message = "گروه هم‌مدل "
                        + groupLabel(sample) + " در "
                        + settings.getSameModelWindowDays()
                        + " روز اخیر " + groupFailures
                        + " خرابی داشته است. دستگاه " + member.getName()
                        + " (" + member.getCode() + ") در "
                        + (member.getLocation() == null ? "محل نامشخص"
                                : member.getLocation().getName())
                        + " بازرسی و PM آن بررسی شود. امتیاز خطر "
                        + "فعلی دستگاه " + row.score() + " ("
                        + row.levelLabel() + ") است.";
                createAlert(member, null, "GROUP_PATTERN",
                        entry.getKey(), row, title, message, counters);
            }
        }
        // دستگاه‌های پرخطر و بحرانی.
        for (PredictionDtos.Row row : computed.rows()) {
            if (!isPredictable(row.status())
                    || !("HIGH".equals(row.level())
                            || "CRITICAL".equals(row.level()))) {
                continue;
            }
            if (settings.getAlertCooldownDays() > 0
                    && alertRepository
                            .existsByEquipmentIdAndAlertTypeAndCreatedAtAfter(
                                    row.equipmentId(), "HIGH_RISK",
                                    cooldownFrom)) {
                counters[3]++;
                continue;
            }
            Equipment equipment = equipmentRepository
                    .findById(row.equipmentId()).orElse(null);
            if (equipment == null) {
                continue;
            }
            String title = "هشدار خطر خرابی " + row.levelLabel() + ": "
                    + row.name() + " (" + row.code() + ")";
            String message = "امتیاز خطر خرابی دستگاه " + row.name()
                    + " (" + row.code() + ") " + row.score()
                    + " از ۱۰۰ و سطح آن «" + row.levelLabel()
                    + "» است. دلیل‌های اصلی: "
                    + String.join(" ", row.reasons().stream().limit(3)
                            .toList())
                    + " پیشنهاد اقدام: " + row.actions().stream()
                            .map(PredictionDtos.Action::label)
                            .reduce((a, b) -> a + "، " + b).orElse("");
            createAlert(equipment, null, "HIGH_RISK",
                    groupKey(equipment), row, title, message, counters);
        }
        String message = counters[0] == 0
                ? "هشدار تازه‌ای ساخته نشد"
                        + (counters[3] > 0
                                ? "؛ " + counters[3]
                                        + " مورد در دوره خنک‌سازی "
                                        + "ضدتکرار بود."
                                : "؛ الگوی خرابی یا دستگاه پرخطر "
                                        + "تازه‌ای نیست.")
                : counters[0] + " هشدار تازه ساخته شد و برای مسئولان "
                        + "دستگاه‌ها و سرپرست نت اعلان و پیام رفت "
                        + "(حالت تست تنظیمات یادآوری رعایت می‌شود).";
        return new PredictionDtos.ScanResult(counters[0], counters[1],
                counters[2], counters[3], message);
    }

    @Override
    public void onRepairWorkOrder(Long equipmentId, String woNo) {
        PredictionSettings settings = loadSettings();
        if (!settings.isAlertsEnabled()) {
            return;
        }
        Equipment source = equipmentRepository.findById(equipmentId)
                .orElse(null);
        if (source == null) {
            return;
        }
        String key = groupKey(source);
        List<Equipment> members = equipmentRepository.findAll().stream()
                .filter(e -> key.equals(groupKey(e)))
                .filter(e -> !e.getId().equals(source.getId()))
                .filter(e -> isPredictable(e.getStatus().name()))
                .toList();
        if (members.isEmpty()) {
            return;
        }
        if (settings.getAlertCooldownDays() > 0
                && alertRepository
                        .existsByGroupKeyAndAlertTypeAndCreatedAtAfter(
                                key, "SAME_MODEL_FAILURE",
                                LocalDateTime.now().minusDays(
                                        settings.getAlertCooldownDays()))) {
            return;
        }
        Computed computed = computeAll();
        Map<Long, PredictionDtos.Row> rowById = new HashMap<>();
        for (PredictionDtos.Row row : computed.rows()) {
            rowById.put(row.equipmentId(), row);
        }
        int[] counters = new int[4];
        for (Equipment member : members) {
            PredictionDtos.Row row = rowById.get(member.getId());
            String title = "هشدار هم‌مدل: " + source.getName() + " ("
                    + source.getCode() + ") خراب شد";
            String message = "دستگاه هم‌مدل " + source.getName() + " ("
                    + source.getCode() + ") با دستور کار " + woNo
                    + " خراب شد. دستگاه " + member.getName() + " ("
                    + member.getCode() + ") در "
                    + (member.getLocation() == null ? "محل نامشخص"
                            : member.getLocation().getName())
                    + " بازرسی شود و PM و قطعه آماده آن بررسی شود. "
                    + "امتیاز خطر فعلی دستگاه " + row.score() + " ("
                    + row.levelLabel() + ") است.";
            createAlert(member, source, "SAME_MODEL_FAILURE", key, row,
                    title, message, counters);
        }
    }

    /** ساخت هشدار و ارسال اعلان داخل برنامه و ایمیل/پیامک یادآوری. */
    private void createAlert(Equipment target, Equipment source,
                             String alertType, String groupKey,
                             PredictionDtos.Row row, String title,
                             String message, int[] counters) {
        PredictionAlert alert = new PredictionAlert();
        alert.setEquipment(target);
        alert.setSourceEquipment(source);
        alert.setAlertType(alertType);
        alert.setGroupKey(groupKey);
        alert.setLevel(row.level());
        alert.setScore(row.score());
        alert.setTitle(title);
        alert.setMessage(message);
        alert.setStatus("OPEN");
        alert.setCreatedBy(currentUser());
        alert.setCreatedAt(LocalDateTime.now());
        alert = alertRepository.save(alert);
        counters[0]++;

        Map<Long, User> recipients = new LinkedHashMap<>();
        if (target.getResponsibleUser() != null
                && target.getResponsibleUser().isActive()) {
            recipients.put(target.getResponsibleUser().getId(),
                    target.getResponsibleUser());
        }
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            recipients.putIfAbsent(supervisor.getId(), supervisor);
        }
        String triggerKey = "PRED-ALERT-" + alert.getId();
        counters[1] += inAppNotificationService.notifyEquipment(
                recipients.keySet(), null, title, message,
                target.getId(), triggerKey);
        counters[2] += reminderService.sendPredictionNotice(target,
                recipients.values(), title, message, triggerKey).size();
    }

    @Override
    public PredictionDtos.AlertItem acknowledge(Long alertId) {
        PredictionAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new NotFoundException(
                        "هشدار پیدا نشد."));
        User actor = currentUser();
        boolean responsible = actor != null
                && alert.getEquipment().getResponsibleUser() != null
                && actor.getId().equals(alert.getEquipment()
                        .getResponsibleUser().getId());
        if (!responsible && !hasAnyAuthority(MANAGE_AUTHORITIES)) {
            throw new ForbiddenException(
                    "دیده‌شدن هشدار فقط برای مسئول دستگاه و سرپرست نت "
                            + "و مدیر است.");
        }
        if ("OPEN".equals(alert.getStatus())) {
            alert.setStatus("ACKNOWLEDGED");
            alert.setAcknowledgedBy(actor);
            alert.setAcknowledgedAt(LocalDateTime.now());
            alertRepository.save(alert);
        }
        return toAlertItem(alert);
    }

    private PredictionDtos.AlertItem toAlertItem(PredictionAlert alert) {
        List<PredictionDtos.AlertLog> logs = logRepository
                .findByEquipmentIdAndTriggerKeyOrderByCreatedAtDescIdDesc(
                        alert.getEquipment().getId(),
                        "PRED-ALERT-" + alert.getId())
                .stream().map(PredictionServiceImpl::toAlertLog).toList();
        return new PredictionDtos.AlertItem(
                alert.getId(), alert.getAlertType(),
                alertTypeLabel(alert.getAlertType()),
                alert.getEquipment().getId(),
                alert.getEquipment().getCode(),
                alert.getEquipment().getName(),
                alert.getSourceEquipment() == null ? null
                        : alert.getSourceEquipment().getId(),
                alert.getSourceEquipment() == null ? null
                        : alert.getSourceEquipment().getCode(),
                alert.getSourceEquipment() == null ? null
                        : alert.getSourceEquipment().getName(),
                alert.getLevel(),
                FailureRiskScoring.levelLabelFa(alert.getLevel()),
                alert.getScore(), alert.getTitle(), alert.getMessage(),
                alert.getStatus(),
                "OPEN".equals(alert.getStatus()) ? "باز" : "دیده‌شده",
                alert.getCreatedAt(),
                alert.getAcknowledgedBy() == null ? null
                        : alert.getAcknowledgedBy().getFullName(),
                alert.getAcknowledgedAt(), logs);
    }

    private static PredictionDtos.AlertLog toAlertLog(
            NotificationLog log) {
        return new PredictionDtos.AlertLog(log.getRecipientName(),
                log.getChannel() == null ? null : log.getChannel().name(),
                log.getStatus() == null ? null : log.getStatus().name(),
                log.getDestination(), log.getCreatedAt());
    }

    private static String alertTypeLabel(String alertType) {
        return switch (alertType == null ? "" : alertType) {
            case "SAME_MODEL_FAILURE" -> "خرابی هم‌مدل";
            case "GROUP_PATTERN" -> "الگوی خرابی گروه هم‌مدل";
            case "HIGH_RISK" -> "دستگاه پرخطر";
            default -> alertType;
        };
    }

    private static String groupLabel(Equipment equipment) {
        String manufacturer = equipment.getManufacturer() == null ? ""
                : equipment.getManufacturer().getName();
        String model = equipment.getModel() == null ? ""
                : equipment.getModel();
        String category = equipment.getCategory() == null ? ""
                : equipment.getCategory().getName();
        return (manufacturer + " " + model + " (" + category + ")")
                .trim();
    }

    // ---------- اکسل ----------

    @Override
    @Transactional(readOnly = true)
    public byte[] reportExcel() {
        Computed computed = computeAll();
        List<PredictionDtos.Row> all = computed.rows().stream()
                .filter(r -> isPredictable(r.status()))
                .sorted(rowComparator("scoreDesc")).toList();
        PredictionDtos.Stats stats = stats(all);
        List<PredictionDtos.AlertItem> alerts = alerts(null);
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = sheet(workbook, "خلاصه");
            int r = writeRow(summary, 0, header,
                    "گزارش پیش‌بینی خرابی", "مقدار");
            r = writeRow(summary, r, null, "تعداد دستگاه", stats
                    .equipmentTotal());
            r = writeRow(summary, r, null, "خطر کم", stats.low());
            r = writeRow(summary, r, null, "خطر متوسط", stats.medium());
            r = writeRow(summary, r, null, "خطر بالا", stats.high());
            r = writeRow(summary, r, null, "خطر بحرانی",
                    stats.critical());
            r = writeRow(summary, r, null,
                    "دستگاه پرخرابی (۳ خرابی و بیشتر در ۱۲ ماه اخیر)",
                    stats.frequentFailures());
            r = writeRow(summary, r, null, "PM معوق", stats.pmOverdue());
            r = writeRow(summary, r, null, "هشدار باز",
                    stats.openAlerts());
            r = writeRow(summary, r, null, "میانگین امتیاز خطر",
                    stats.averageScore());
            r = writeRow(summary, r, null, "خرابی ۱۲ ماه اخیر",
                    stats.failures12Total());
            r = writeRow(summary, r, null,
                    "دستگاه بدون سابقه خرابی ثبت‌شده",
                    stats.withoutFailureHistory());
            r = writeRow(summary, r, null, "موتور محاسبه",
                    engineLabel(computed.engine()));
            writeRow(summary, r, null, METHOD_NOTE, "");
            autoSize(summary, 2);

            writeRowSheet(workbook, header, "همه دستگاه‌ها", all);
            writeRowSheet(workbook, header, "پرخطرها و پرخرابی‌ها",
                    all.stream()
                            .filter(row -> "HIGH".equals(row.level())
                                    || "CRITICAL".equals(row.level())
                                    || row.failures12() >= 3)
                            .toList());

            Sheet trend = sheet(workbook, "روند خرابی ماهانه");
            r = writeRow(trend, 0, header, "ماه شمسی", "خرابی",
                    "هزینه قطعه و اجرت (تومان)");
            for (PredictionDtos.TrendMonth month : computed.trend()) {
                r = writeRow(trend, r, null, month.label(),
                        month.failures(), month.cost());
            }
            autoSize(trend, 3);

            Sheet paretoSheet = sheet(workbook, "پارتو علت خرابی");
            r = writeRow(paretoSheet, 0, header, "علت خرابی",
                    "تعداد ۱۲ ماه اخیر", "سهم ٪", "تجمعی ٪");
            for (PredictionDtos.ParetoRow pareto : computed.pareto()) {
                r = writeRow(paretoSheet, r, null, pareto.cause(),
                        pareto.failures(), pareto.sharePct(),
                        pareto.cumulativePct());
            }
            autoSize(paretoSheet, 4);

            Sheet alertsSheet = sheet(workbook, "هشدارها");
            r = writeRow(alertsSheet, 0, header, "نوع هشدار", "دستگاه",
                    "کد", "دستگاه ماشه", "سطح", "امتیاز", "وضعیت",
                    "عنوان", "متن", "تاریخ ساخت");
            for (PredictionDtos.AlertItem alert : alerts) {
                r = writeRow(alertsSheet, r, null,
                        alert.alertTypeLabel(), alert.equipmentName(),
                        alert.equipmentCode(),
                        alert.sourceEquipmentCode(), alert.levelLabel(),
                        alert.score(), alert.statusLabel(),
                        alert.title(), alert.message(),
                        alert.createdAt() == null ? null
                                : JalaliDate.format(alert.createdAt()
                                        .toLocalDate()));
            }
            autoSize(alertsSheet, 10);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(
                    "ساخت گزارش اکسل پیش‌بینی خرابی ناموفق بود.", e);
        }
    }

    private void writeRowSheet(Workbook workbook, CellStyle header,
                               String name,
                               List<PredictionDtos.Row> rows) {
        Sheet sheet = sheet(workbook, name);
        int r = writeRow(sheet, 0, header, "کد", "دستگاه", "سازنده",
                "مدل", "بخش", "دسته", "وضعیت", "مسئول", "امتیاز خطر",
                "سطح خطر", "کیفیت داده", "سن (سال)", "عمر مفید (سال)",
                "عمر باقی‌مانده (سال)", "خرابی کل", "خرابی ۱۲ ماه",
                "خرابی ۱۲ ماه پیش", "روند", "MTBF (روز)",
                "آخرین خرابی", "آخرین PM", "سررسید PM", "PM معوق (روز)",
                "کلاس خطر", "AEM", "هزینه ۱۲ ماه (تومان)",
                "خرابی هم‌مدل‌ها ۹۰ روز", "دلیل‌ها", "پیشنهاد اقدام");
        for (PredictionDtos.Row row : rows) {
            r = writeRow(sheet, r, null, row.code(), row.name(),
                    row.manufacturerName(), row.model(),
                    row.locationName(), row.categoryName(),
                    row.statusLabel(), row.responsibleName(), row.score(),
                    row.levelLabel(), row.dataQualityLabel(),
                    row.ageYears(), row.expectedLifeYears(),
                    row.remainingLifeYears(), row.failuresTotal(),
                    row.failures12(), row.failuresPrev12(),
                    row.trendLabel(), row.mtbfDays(),
                    jalali(row.lastFailureDate()),
                    jalali(row.lastPmDate()), jalali(row.nextPmDue()),
                    row.pmOverdueDays(), row.deviceRiskClassLabel(),
                    row.aemScore(), row.cost12(),
                    row.sameModelFailures90(),
                    String.join(" ", row.reasons()),
                    row.actions().stream()
                            .map(PredictionDtos.Action::label)
                            .reduce((a, b) -> a + "، " + b).orElse(""));
        }
        autoSize(sheet, 29);
    }

    private static String jalali(LocalDate date) {
        return date == null ? null : JalaliDate.format(date);
    }

    private static Sheet sheet(Workbook workbook, String name) {
        Sheet sheet = workbook.createSheet(name);
        sheet.setRightToLeft(true);
        return sheet;
    }

    private static CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private static int writeRow(Sheet sheet, int rowIndex,
                                CellStyle style, Object... values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object value = values[i];
            if (value == null) {
                cell.setCellValue("");
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(String.valueOf(value));
            }
            if (style != null) {
                cell.setCellStyle(style);
            }
        }
        return rowIndex + 1;
    }

    private static void autoSize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.setColumnWidth(i, 22 * 256);
        }
    }

    // ---------- مجوز و کاربر جاری ----------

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
            throw new ForbiddenException(
                    "تنظیم آستانه‌ها و بررسی هشدار پیش‌بینی خرابی فقط "
                            + "برای سرپرست نت و مدیر است.");
        }
    }

    private User currentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal()
                        instanceof AppUserDetails details) {
            return userRepository.findById(details.getUserId())
                    .orElse(null);
        }
        return null;
    }
}
