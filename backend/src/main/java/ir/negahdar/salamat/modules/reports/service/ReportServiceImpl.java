package ir.negahdar.salamat.modules.reports.service;

import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.attachment.model.Attachment;
import ir.negahdar.salamat.modules.attachment.model.AttachmentDocType;
import ir.negahdar.salamat.modules.attachment.model.AttachmentOwnerType;
import ir.negahdar.salamat.modules.attachment.repository.AttachmentRepository;
import ir.negahdar.salamat.modules.attachment.service.AttachmentService;
import ir.negahdar.salamat.modules.contract.model.ContractStatus;
import ir.negahdar.salamat.modules.contract.model.RecallEquipment;
import ir.negahdar.salamat.modules.contract.model.RecallStatus;
import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipment;
import ir.negahdar.salamat.modules.contract.repository.RecallEquipmentRepository;
import ir.negahdar.salamat.modules.contract.repository.RecallRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractEquipmentRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractRepository;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentCategory;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.Location;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentCategoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.LocationRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.missing.model.DisposalRecord;
import ir.negahdar.salamat.modules.missing.model.DisposalState;
import ir.negahdar.salamat.modules.missing.model.MissingCase;
import ir.negahdar.salamat.modules.missing.model.MissingCaseState;
import ir.negahdar.salamat.modules.missing.repository.DisposalRecordRepository;
import ir.negahdar.salamat.modules.missing.repository.MissingCaseRepository;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.planned.model.Calibration;
import ir.negahdar.salamat.modules.planned.model.CalibrationResult;
import ir.negahdar.salamat.modules.planned.model.DeviceRiskClass;
import ir.negahdar.salamat.modules.planned.model.PmChecklistExecution;
import ir.negahdar.salamat.modules.planned.model.PmChecklistExecutionStatus;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.model.RiskAssessment;
import ir.negahdar.salamat.modules.planned.repository.CalibrationRepository;
import ir.negahdar.salamat.modules.planned.repository.PmChecklistExecutionRepository;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.planned.repository.RiskAssessmentRepository;
import ir.negahdar.salamat.modules.reports.model.AccreditationSettings;
import ir.negahdar.salamat.modules.reports.repository.AccreditationSettingsRepository;
import ir.negahdar.salamat.modules.reports.web.ReportDtos;
import ir.negahdar.salamat.modules.unplanned.model.AcceptanceDecision;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderAcceptance;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderAcceptanceRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * گزارش اعتباربخشی. خلاصه آماری قدیمی و CSV آن برای دستیار چتی و
 * سازگاری مانده‌اند و بسته اسناد گام ۱۷ روی همان داده واقعی همه
 * ماژول‌ها ساخته می‌شود: شناسنامه دستگاه، برنامه و سابقه PM و
 * چک‌لیست تصویری، کالیبراسیون و گواهی، کلاس خطر/AEM، فراخوان،
 * قرارداد و گارانتی، دستور کار و تأیید بخش، اسناد پیوست،
 * پیدا‌نشده/UTL/اسقاط و کاربران و مسئولان. بازه شمسی فقط فعالیت‌های
 * دوره را می‌برد؛ معوق و پوشش جاری همین لحظه سنجیده می‌شود و این در
 * توضیح بسته نوشته شده است. انطباق رسمی با استاندارد خاصی ادعا
 * نمی‌شود؛ چک‌لیست آمادگی داخلی بر پایه داده ثبت‌شده است.
 */
@Service
@Transactional
public class ReportServiceImpl implements ReportService {

    /** دستور کارهای باز: هنوز بسته نشده‌اند */
    private static final List<WorkOrderStatus> OPEN_STATUSES = List.of(
            WorkOrderStatus.NEW, WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.WAITING_PART,
            WorkOrderStatus.WAITING_DECISION, WorkOrderStatus.RETURNED);

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "report:manage", "work_order:manage");
    private static final long MAX_PERIOD_DAYS = 1826;
    private static final int MAX_ZIP_FILES = 200;
    /** PM انجام‌شده حداکثر این روز پس از گشایش، به‌موقع است (مثل داشبورد). */
    private static final int PM_ON_TIME_DAYS = 7;
    /** تأیید بخش بیش از این روز معطل بماند، معوق شمرده می‌شود. */
    private static final int ACCEPTANCE_OVERDUE_DAYS = 7;

    private final EquipmentRepository equipmentRepository;
    private final LocationRepository locationRepository;
    private final EquipmentCategoryRepository categoryRepository;
    private final PmPlanRepository pmPlanRepository;
    private final PmChecklistExecutionRepository pmChecklistRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final CalibrationRepository calibrationRepository;
    private final RecallRepository recallRepository;
    private final RecallEquipmentRepository recallEquipmentRepository;
    private final ServiceContractRepository serviceContractRepository;
    private final ServiceContractEquipmentRepository contractEquipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderAcceptanceRepository acceptanceRepository;
    private final AttachmentRepository attachmentRepository;
    private final AttachmentService attachmentService;
    private final MissingCaseRepository missingCaseRepository;
    private final DisposalRecordRepository disposalRepository;
    private final UserRepository userRepository;
    private final AccreditationSettingsRepository settingsRepository;

    public ReportServiceImpl(EquipmentRepository equipmentRepository,
                             LocationRepository locationRepository,
                             EquipmentCategoryRepository categoryRepository,
                             PmPlanRepository pmPlanRepository,
                             PmChecklistExecutionRepository pmChecklistRepository,
                             RiskAssessmentRepository riskAssessmentRepository,
                             CalibrationRepository calibrationRepository,
                             RecallRepository recallRepository,
                             RecallEquipmentRepository recallEquipmentRepository,
                             ServiceContractRepository serviceContractRepository,
                             ServiceContractEquipmentRepository contractEquipmentRepository,
                             WorkOrderRepository workOrderRepository,
                             WorkOrderAcceptanceRepository acceptanceRepository,
                             AttachmentRepository attachmentRepository,
                             AttachmentService attachmentService,
                             MissingCaseRepository missingCaseRepository,
                             DisposalRecordRepository disposalRepository,
                             UserRepository userRepository,
                             AccreditationSettingsRepository settingsRepository) {
        this.equipmentRepository = equipmentRepository;
        this.locationRepository = locationRepository;
        this.categoryRepository = categoryRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.pmChecklistRepository = pmChecklistRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.calibrationRepository = calibrationRepository;
        this.recallRepository = recallRepository;
        this.recallEquipmentRepository = recallEquipmentRepository;
        this.serviceContractRepository = serviceContractRepository;
        this.contractEquipmentRepository = contractEquipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.attachmentRepository = attachmentRepository;
        this.attachmentService = attachmentService;
        this.missingCaseRepository = missingCaseRepository;
        this.disposalRepository = disposalRepository;
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
    }

    // ================= خلاصه قدیمی و CSV =================

    @Override
    @Transactional(readOnly = true)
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
            deviceRiskClassCounts.put(deviceClass.name(),
                    latestAssessments.stream()
                            .filter(r -> r.getDeviceRiskClass() == deviceClass)
                            .count());
        }

        return new ReportDtos.AccreditationPack(
                equipmentRepository.count(),
                groupBy(equipmentRepository.findAll(),
                        e -> e.getStatus().name()),
                groupBy(latestAssessments, r -> r.getRiskClass().name()),
                deviceRiskClassCounts,
                groupBy(latestAssessments, r -> r.getAemDecision().name()),
                groupBy(calibrationRepository.findAll(),
                        c -> c.getResult().name()),
                activePlans.size(),
                activePlans.stream()
                        .filter(p -> p.getNextDueDate() != null
                                && p.getNextDueDate().isBefore(today))
                        .count(),
                activePlans.stream()
                        .filter(p -> p.getNextDueDate() != null
                                && !p.getNextDueDate().isBefore(today)
                                && !p.getNextDueDate().isAfter(in30))
                        .count(),
                recallRepository.countByStatus(RecallStatus.OPEN),
                serviceContractRepository.findAll().stream()
                        .filter(c -> c.getStatus() == ContractStatus.ACTIVE
                                && c.getEndDate() != null
                                && !c.getEndDate().isBefore(today)
                                && !c.getEndDate().isAfter(in90))
                        .count(),
                groupBy(workOrderRepository.findAll().stream()
                                .filter(w -> OPEN_STATUSES.contains(
                                        w.getStatus()))
                                .toList(),
                        w -> w.getStatus().name()));
    }

    @Override
    @Transactional(readOnly = true)
    public String getAccreditationCsv() {
        ReportDtos.AccreditationPack pack = getAccreditationPack();
        StringBuilder sb = new StringBuilder();
        // BOM برای UTF-8: بدون آن، اکسل ویندوز فایل را ANSI می‌خواند و فارسی «؟» می‌شود.
        sb.append('\uFEFF');
        sb.append("بخش,کلید,مقدار\n");
        row(sb, "کلی", "تجهیزات (کل)", pack.equipmentTotal());
        row(sb, "کلی", "برنامه‌های PM فعال", pack.pmTotal());
        row(sb, "کلی", "برنامه‌های PM سررسیدشده", pack.pmOverdue());
        row(sb, "کلی", "برنامه‌های PM سررسید در ۳۰ روز آینده",
                pack.pmDueIn30Days());
        row(sb, "کلی", "فراخوان‌های باز", pack.openRecalls());
        row(sb, "کلی", "قراردادهای منقضی در ۹۰ روز آینده",
                pack.contractsExpiringIn90Days());
        mapRows(sb, "وضعیت تجهیزات", pack.equipmentByStatus());
        mapRows(sb, "سطح خطر AEM", pack.riskClassCounts());
        pack.deviceRiskClassCounts().forEach((key, value) -> row(sb,
                "کلاس خطر دستگاه", DeviceRiskClass.valueOf(key).labelFa(),
                value));
        mapRows(sb, "تصمیم AEM", pack.aemDecisionCounts());
        mapRows(sb, "نتیجه کالیبراسیون", pack.calibrationResults());
        mapRows(sb, "دستور کار باز بر اساس وضعیت",
                pack.openWorkOrdersByStatus());
        return sb.toString();
    }

    // ================= تنظیم سربرگ و گزینه‌ها =================

    @Override
    @Transactional(readOnly = true)
    public ReportDtos.Options options() {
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
        List<ReportDtos.Option> locations = locationRepository.findAll()
                .stream()
                .filter(l -> byLocation.getOrDefault(l.getId(), 0L) > 0)
                .sorted(Comparator.comparing(Location::getName))
                .map(l -> new ReportDtos.Option(l.getId(), l.getName(),
                        byLocation.getOrDefault(l.getId(), 0L)))
                .toList();
        List<ReportDtos.Option> categories = categoryRepository.findAll()
                .stream()
                .filter(c -> byCategory.getOrDefault(c.getId(), 0L) > 0)
                .sorted(Comparator.comparing(EquipmentCategory::getName))
                .map(c -> new ReportDtos.Option(c.getId(), c.getName(),
                        byCategory.getOrDefault(c.getId(), 0L)))
                .toList();
        return new ReportDtos.Options(locations, categories, settings());
    }

    @Override
    public ReportDtos.Settings updateSettings(String hospitalName,
                                              String unitName) {
        if (!canManage()) {
            throw new ForbiddenException(
                    "ویرایش نام بیمارستان و واحد سربرگ بسته اسناد فقط با "
                            + "سرپرست نت، مدیر بیمارستان یا مدیر سیستم است.");
        }
        String hospital = hospitalName == null ? "" : hospitalName.trim();
        String unit = unitName == null ? "" : unitName.trim();
        if (hospital.isEmpty() || unit.isEmpty()) {
            throw new IllegalArgumentException(
                    "نام بیمارستان و نام واحد هر دو باید نوشته شوند.");
        }
        if (hospital.length() > 200 || unit.length() > 200) {
            throw new IllegalArgumentException(
                    "نام بیمارستان و واحد حداکثر ۲۰۰ نویسه‌اند.");
        }
        AccreditationSettings entity = settingsEntity();
        entity.setHospitalName(hospital);
        entity.setUnitName(unit);
        entity.setUpdatedAt(LocalDateTime.now());
        settingsRepository.save(entity);
        return settings();
    }

    private AccreditationSettings settingsEntity() {
        return settingsRepository.findById(1L).orElseGet(() -> {
            AccreditationSettings created = new AccreditationSettings();
            created.setId(1L);
            created.setHospitalName("نام بیمارستان (ویرایش شود)");
            created.setUnitName("واحد مهندسی پزشکی");
            return settingsRepository.save(created);
        });
    }

    private ReportDtos.Settings settings() {
        AccreditationSettings entity = settingsEntity();
        return new ReportDtos.Settings(entity.getHospitalName(),
                entity.getUnitName(), canManage());
    }

    private boolean canManage() {
        Authentication auth = SecurityContextHolder.getContext()
                .getAuthentication();
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream().anyMatch(a ->
                MANAGE_AUTHORITIES.contains(a.getAuthority()));
    }

    // ================= بسته اسناد (گام ۱۷) =================

    /** داده گردآوری‌شده یک بسته؛ همه بخش‌ها از همین ساخته می‌شوند. */
    private record Ctx(
            LocalDate from, LocalDate to, LocalDate today,
            List<Equipment> equipment, Set<Long> equipmentIds,
            List<Equipment> inService,
            Map<Long, PmPlan> activePlanByEquipment,
            List<WorkOrder> workOrders,
            List<PmChecklistExecution> checklistExecutions,
            Map<Long, Calibration> latestCalibration,
            List<Calibration> calibrations,
            Map<Long, RiskAssessment> latestRisk,
            List<RecallEquipment> recallEquipment,
            List<ServiceContractEquipment> contractEquipment,
            Map<Long, List<WorkOrderAcceptance>> acceptancesByWo,
            List<Attachment> attachments,
            Map<Long, List<Attachment>> attachmentsByEquipment,
            List<MissingCase> missingCases,
            List<DisposalRecord> disposals,
            List<User> users) {
    }

    @Override
    @Transactional(readOnly = true)
    public ReportDtos.Pack pack(LocalDate from, LocalDate to,
                                Long locationId, Long categoryId) {
        Ctx ctx = buildContext(from, to, locationId, categoryId);
        List<ReportDtos.ChecklistItem> checklist = checklist(ctx);
        long complete = checklist.stream()
                .filter(i -> "COMPLETE".equals(i.status())).count();
        double readiness = checklist.isEmpty() ? 100
                : Math.round(complete * 1000.0 / checklist.size()) / 10.0;
        LocalDateTime now = LocalDateTime.now();
        return new ReportDtos.Pack(
                now,
                JalaliDate.format(now.toLocalDate()),
                from, to,
                JalaliDate.format(from), JalaliDate.format(to),
                locationId == null ? null
                        : locationRepository.findById(locationId)
                                .map(Location::getName).orElse("بخش نامشخص"),
                categoryId == null ? null
                        : categoryRepository.findById(categoryId)
                                .map(EquipmentCategory::getName)
                                .orElse("دسته نامشخص"),
                settings(),
                readiness,
                indicators(ctx),
                checklist,
                attachmentRows(ctx),
                notes(),
                sheets(ctx));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] packExcel(LocalDate from, LocalDate to, Long locationId,
                            Long categoryId) {
        return AccreditationExcelWriter.write(
                pack(from, to, locationId, categoryId));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] packPdf(LocalDate from, LocalDate to, Long locationId,
                          Long categoryId) {
        return AccreditationPdfWriter.write(
                pack(from, to, locationId, categoryId));
    }

    private Ctx buildContext(LocalDate from, LocalDate to, Long locationId,
                             Long categoryId) {
        if (from == null || to == null) {
            throw new IllegalArgumentException(
                    "تاریخ شروع و پایان بازه بسته اسناد را مشخص کنید.");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException(
                    "تاریخ پایان بازه نمی‌تواند قبل از تاریخ شروع باشد.");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_PERIOD_DAYS) {
            throw new IllegalArgumentException(
                    "بازه بسته اسناد حداکثر پنج سال است؛ بازه کوتاه‌تری "
                            + "انتخاب کنید.");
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
                .sorted(Comparator.comparing(Equipment::getCode))
                .toList();
        Set<Long> ids = new HashSet<>();
        equipment.forEach(e -> ids.add(e.getId()));
        // دستگاه در سرویس: اسقاط/پیدا‌نشده/UTL از مخرج آمادگی بیرون‌اند
        // و در مورد جدا خودشان دیده می‌شوند.
        List<Equipment> inService = equipment.stream()
                .filter(e -> e.getStatus() != EquipmentStatus.SCRAPPED
                        && e.getStatus() != EquipmentStatus.MISSING
                        && e.getStatus()
                                != EquipmentStatus.UNABLE_TO_LOCATE)
                .toList();

        Map<Long, PmPlan> activePlan = new HashMap<>();
        for (PmPlan plan : pmPlanRepository.findAll()) {
            if (plan.isActive() && plan.getEquipment() != null
                    && ids.contains(plan.getEquipment().getId())) {
                activePlan.merge(plan.getEquipment().getId(), plan,
                        (a, b) -> earlierDue(a, b));
            }
        }
        List<WorkOrder> workOrders = workOrderRepository.findAll().stream()
                .filter(w -> ids.contains(w.getEquipment().getId()))
                .sorted(Comparator.comparing(WorkOrder::getOpenedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        List<PmChecklistExecution> executions =
                pmChecklistRepository.findAll().stream()
                        .filter(x -> ids.contains(x.getEquipment().getId()))
                        .toList();
        List<Calibration> calibrations = calibrationRepository.findAll()
                .stream()
                .filter(c -> ids.contains(c.getEquipment().getId()))
                .sorted(Comparator.comparing(Calibration::getPerformedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Map<Long, Calibration> latestCalibration = new HashMap<>();
        for (Calibration calibration : calibrations) {
            latestCalibration.put(calibration.getEquipment().getId(),
                    calibration);
        }
        Map<Long, RiskAssessment> latestRisk = new HashMap<>();
        for (RiskAssessment assessment : riskAssessmentRepository
                .findAllByOrderByAssessedAtDescIdDesc()) {
            if (ids.contains(assessment.getEquipment().getId())) {
                latestRisk.putIfAbsent(assessment.getEquipment().getId(),
                        assessment);
            }
        }
        List<RecallEquipment> recallEquipment =
                recallEquipmentRepository.findAll().stream()
                        .filter(r -> ids.contains(r.getEquipment().getId()))
                        .toList();
        List<ServiceContractEquipment> contractEquipment =
                contractEquipmentRepository.findAll().stream()
                        .filter(c -> ids.contains(c.getEquipment().getId()))
                        .toList();
        Set<Long> woIds = workOrders.stream().map(WorkOrder::getId)
                .collect(Collectors.toSet());
        Map<Long, List<WorkOrderAcceptance>> acceptances = new HashMap<>();
        for (WorkOrderAcceptance acceptance
                : acceptanceRepository.findAll()) {
            if (woIds.contains(acceptance.getWorkOrder().getId())) {
                acceptances.computeIfAbsent(
                        acceptance.getWorkOrder().getId(),
                        k -> new ArrayList<>()).add(acceptance);
            }
        }
        List<Attachment> attachments = attachmentRepository.findAll()
                .stream()
                .filter(a -> (a.getOwnerType()
                                == AttachmentOwnerType.EQUIPMENT
                                && ids.contains(a.getOwnerId()))
                        || (a.getOwnerType()
                                == AttachmentOwnerType.WORK_ORDER
                                && woIds.contains(a.getOwnerId())))
                .sorted(Comparator.comparing(Attachment::getUploadedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Map<Long, List<Attachment>> byEquipment = new HashMap<>();
        for (Attachment attachment : attachments) {
            if (attachment.getOwnerType() == AttachmentOwnerType.EQUIPMENT) {
                byEquipment.computeIfAbsent(attachment.getOwnerId(),
                        k -> new ArrayList<>()).add(attachment);
            }
        }
        List<MissingCase> missing = missingCaseRepository.findAll().stream()
                .filter(m -> ids.contains(m.getEquipment().getId()))
                .toList();
        List<DisposalRecord> disposals = disposalRepository.findAll()
                .stream()
                .filter(d -> ids.contains(d.getEquipment().getId()))
                .toList();
        return new Ctx(from, to, LocalDate.now(), equipment, ids, inService,
                activePlan, workOrders, executions, latestCalibration,
                calibrations, latestRisk, recallEquipment, contractEquipment,
                acceptances, attachments, byEquipment, missing, disposals,
                userRepository.findAll());
    }

    private static PmPlan earlierDue(PmPlan a, PmPlan b) {
        if (a.getNextDueDate() == null) {
            return b;
        }
        if (b.getNextDueDate() == null) {
            return a;
        }
        return a.getNextDueDate().isBefore(b.getNextDueDate()) ? a : b;
    }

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
            Long current = stack.remove(stack.size() - 1);
            if (result.add(current)) {
                stack.addAll(children.getOrDefault(current, List.of()));
            }
        }
        return result;
    }

    private List<String> notes() {
        return List.of(
                "بازه شمسی فعالیت‌های دوره (PM و چک‌لیست و کالیبراسیون و "
                        + "دستور کار انجام/بسته‌شده) را می‌برد؛ معوق‌ها، "
                        + "پوشش قرارداد/گارانتی و وضعیت جاری دستگاه همین "
                        + "لحظه تولید بسته سنجیده شده‌اند.",
                "دستگاه اسقاط‌شده، پیدا‌نشده و UTL از مخرج موردهای "
                        + "شناسنامه/PM/کالیبراسیون/کلاس خطر/قرارداد/اسناد "
                        + "بیرون‌اند و در مورد «پیدا‌نشده/UTL/اسقاط» جدا "
                        + "دیده می‌شوند.",
                "چک‌لیست آمادگی بر پایه داده ثبت‌شده در سامانه است و "
                        + "انطباق رسمی با استاندارد یا سنجه اعتباربخشی خاصی "
                        + "را ادعا نمی‌کند.",
                "سابقه آموزش کارکنان در سامانه ثبت نمی‌شود؛ مورد کاربران "
                        + "فقط مسئول دستگاه‌ها و کاربران فعال را نشان می‌دهد.",
                "عکس‌های راهنما/نتیجه مرحله‌های چک‌لیست PM در فهرست اسناد "
                        + "بسته نیستند و در سابقه چک‌لیست پرونده دستگاه‌اند؛ "
                        + "اسناد خود دستگاه و دستور کار در بسته‌اند.",
                "نام بیمارستان و واحد سربرگ از تنظیم همین صفحه می‌آید؛ "
                        + "اگر نمایشی است پیش از ارائه به بازرس ویرایشش کنید.");
    }

    // ---------- چک‌لیست آمادگی ----------

    private List<ReportDtos.ChecklistItem> checklist(Ctx ctx) {
        List<ReportDtos.ChecklistItem> items = new ArrayList<>();
        items.add(identityItem(ctx));
        items.add(pmItem(ctx));
        items.add(calibrationItem(ctx));
        items.add(riskItem(ctx));
        items.add(recallItem(ctx));
        items.add(contractItem(ctx));
        items.add(workOrderItem(ctx));
        items.add(attachmentItem(ctx));
        items.add(missingItem(ctx));
        items.add(usersItem(ctx));
        return items;
    }

    private static ReportDtos.ChecklistItem item(String key, String title,
            long total, long ok, long overdue, String detail,
            String fixRoute, String fixLabel, List<String> samples) {
        long issue = Math.max(0, total - ok);
        String status = overdue > 0 ? "OVERDUE"
                : issue > 0 ? "INCOMPLETE" : "COMPLETE";
        return new ReportDtos.ChecklistItem(key, title, status, total, ok,
                issue, overdue, detail, fixRoute, fixLabel,
                samples.stream().limit(5).toList());
    }

    private ReportDtos.ChecklistItem identityItem(Ctx ctx) {
        List<String> samples = new ArrayList<>();
        long ok = 0;
        for (Equipment e : ctx.inService()) {
            List<String> missing = identityGaps(e);
            if (missing.isEmpty()) {
                ok++;
            } else {
                samples.add(e.getCode() + " " + e.getName() + ": "
                        + String.join("، ", missing));
            }
        }
        return item("identity", "شناسنامه، کد و محل دستگاه‌ها",
                ctx.inService().size(), ok, 0,
                "کد، نام، دسته، سازنده، مدل، سریال، بخش و مسئول هر دستگاه "
                        + "در سرویس کامل باشد.",
                "list", "فهرست تجهیزات", samples);
    }

    private static List<String> identityGaps(Equipment e) {
        List<String> missing = new ArrayList<>();
        if (blank(e.getCode())) {
            missing.add("کد ندارد");
        }
        if (blank(e.getName())) {
            missing.add("نام ندارد");
        }
        if (e.getCategory() == null) {
            missing.add("دسته ندارد");
        }
        if (e.getManufacturer() == null) {
            missing.add("سازنده ندارد");
        }
        if (blank(e.getModel())) {
            missing.add("مدل ندارد");
        }
        if (blank(e.getSerialNo())) {
            missing.add("سریال ندارد");
        }
        if (e.getLocation() == null) {
            missing.add("بخش/محل ندارد");
        }
        if (e.getResponsibleUser() == null) {
            missing.add("مسئول ندارد");
        }
        return missing;
    }

    private ReportDtos.ChecklistItem pmItem(Ctx ctx) {
        List<String> samples = new ArrayList<>();
        long ok = 0;
        long overdue = 0;
        for (Equipment e : ctx.inService()) {
            PmPlan plan = ctx.activePlanByEquipment().get(e.getId());
            if (plan == null) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": برنامه PM فعال ندارد");
            } else if (plan.getNextDueDate() != null
                    && plan.getNextDueDate().isBefore(ctx.today())) {
                overdue++;
                samples.add(e.getCode() + " " + e.getName()
                        + ": PM معوق از "
                        + JalaliDate.format(plan.getNextDueDate()));
            } else {
                ok++;
            }
        }
        long pmDone = pmCompleted(ctx).size();
        long checklistDone = ctx.checklistExecutions().stream()
                .filter(x -> x.getStatus()
                                != PmChecklistExecutionStatus.IN_PROGRESS
                        && inPeriod(ctx, x.getCompletedAt()))
                .count();
        long checklistIssues = ctx.checklistExecutions().stream()
                .filter(x -> x.getStatus()
                                == PmChecklistExecutionStatus
                                        .COMPLETED_WITH_ISSUES
                        && inPeriod(ctx, x.getCompletedAt()))
                .count();
        return item("pm", "برنامه و سابقه PM و چک‌لیست",
                ctx.inService().size(), ok, overdue,
                "هر دستگاه در سرویس برنامه PM فعال و سررسید نگذشته داشته "
                        + "باشد. در بازه " + pmDone + " دستور کار PM انجام و "
                        + checklistDone + " چک‌لیست تصویری تمام شده است ("
                        + checklistIssues + " با ایراد).",
                "pm", "سرویس دوره‌ای", samples);
    }

    private ReportDtos.ChecklistItem calibrationItem(Ctx ctx) {
        List<String> samples = new ArrayList<>();
        long ok = 0;
        long overdue = 0;
        long noCertificate = 0;
        for (Equipment e : ctx.inService()) {
            Calibration latest = ctx.latestCalibration().get(e.getId());
            if (latest == null) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": کالیبراسیون ثبت نشده");
                continue;
            }
            boolean hasCertificate = latest.getCertificateDoc() != null
                    || ctx.attachmentsByEquipment()
                            .getOrDefault(e.getId(), List.of()).stream()
                            .anyMatch(a -> a.getDocType()
                                    == AttachmentDocType.CERTIFICATE);
            if (!hasCertificate) {
                noCertificate++;
            }
            if (latest.getNextDueDate() != null
                    && latest.getNextDueDate().isBefore(ctx.today())) {
                overdue++;
                samples.add(e.getCode() + " " + e.getName()
                        + ": کالیبراسیون معوق از "
                        + JalaliDate.format(latest.getNextDueDate()));
            } else if (latest.getResult() == CalibrationResult.RED) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": آخرین کالیبراسیون رد شده است");
            } else if (!hasCertificate) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": گواهی کالیبراسیون پیوست نیست");
            } else {
                ok++;
            }
        }
        long doneInPeriod = ctx.calibrations().stream()
                .filter(c -> inPeriod(ctx, c.getPerformedAt())).count();
        return item("calibration", "کالیبراسیون و گواهی‌ها",
                ctx.inService().size(), ok, overdue,
                "آخرین کالیبراسیون هر دستگاه در سرویس معتبر و قبول و "
                        + "گواهی‌اش پیوست باشد (" + noCertificate
                        + " دستگاه گواهی پیوست ندارد). در بازه "
                        + doneInPeriod + " کالیبراسیون انجام شده است.",
                "pm", "سرویس دوره‌ای و کالیبراسیون", samples);
    }

    private ReportDtos.ChecklistItem riskItem(Ctx ctx) {
        List<String> samples = new ArrayList<>();
        long ok = 0;
        for (Equipment e : ctx.inService()) {
            RiskAssessment risk = ctx.latestRisk().get(e.getId());
            if (risk == null || risk.getDeviceRiskClass() == null) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": ارزیابی کلاس خطر/AEM ندارد");
            } else {
                ok++;
            }
        }
        return item("risk", "کلاس خطر و AEM", ctx.inService().size(), ok, 0,
                "برای هر دستگاه در سرویس کلاس خطر دستگاه و امتیاز AEM جاری "
                        + "ثبت شده باشد.",
                "risk", "کلاس خطر و AEM", samples);
    }

    private ReportDtos.ChecklistItem recallItem(Ctx ctx) {
        List<RecallEquipment> open = ctx.recallEquipment().stream()
                .filter(r -> r.getRecall().getStatus() == RecallStatus.OPEN
                        && !r.getActionStatus().isDone())
                .toList();
        long overdue = open.stream()
                .filter(r -> r.getRecall().getDeadline() != null
                        && r.getRecall().getDeadline()
                                .isBefore(ctx.today()))
                .count();
        long closedInPeriod = ctx.recallEquipment().stream()
                .map(RecallEquipment::getRecall)
                .collect(Collectors.toMap(r -> r.getId(), r -> r,
                        (a, b) -> a))
                .values().stream()
                .filter(r -> r.getStatus() == RecallStatus.CLOSED
                        && inPeriod(ctx, r.getClosedAt()))
                .count();
        List<String> samples = open.stream()
                .map(r -> r.getRecall().getReferenceNo() + " · "
                        + r.getEquipment().getCode() + " "
                        + r.getEquipment().getName() + ": "
                        + r.getActionStatus().label()
                        + (r.getRecall().getDeadline() == null ? ""
                                : "، مهلت " + JalaliDate.format(
                                        r.getRecall().getDeadline())))
                .toList();
        long total = Math.max(open.size(), 1);
        return item("recall", "فراخوان‌های باز و بسته", total,
                open.isEmpty() ? total : 0, overdue,
                open.isEmpty()
                        ? "فراخوان بازِ تمام‌نشده‌ای روی دستگاه‌های این "
                                + "محدوده نیست؛ در بازه " + closedInPeriod
                                + " فراخوان بسته شده است."
                        : open.size() + " دستگاه مشمول فراخوان باز هنوز "
                                + "اقدامش تمام نشده است؛ در بازه "
                                + closedInPeriod + " فراخوان بسته شده است.",
                "recalls", "فراخوان دستگاه و قطعه", samples);
    }

    private ReportDtos.ChecklistItem contractItem(Ctx ctx) {
        List<String> samples = new ArrayList<>();
        long ok = 0;
        long overdue = 0;
        for (Equipment e : ctx.inService()) {
            boolean covered = hasCoverage(ctx, e);
            boolean expiredActive = ctx.contractEquipment().stream()
                    .anyMatch(c -> c.getEquipment().getId().equals(e.getId())
                            && c.getContract().getStatus()
                                    == ContractStatus.ACTIVE
                            && c.getContract().getEndDate() != null
                            && c.getContract().getEndDate()
                                    .isBefore(ctx.today()));
            if (covered) {
                ok++;
            } else if (expiredActive) {
                overdue++;
                samples.add(e.getCode() + " " + e.getName()
                        + ": قرارداد فعالش منقضی شده و پوشش جاری ندارد");
            } else {
                samples.add(e.getCode() + " " + e.getName()
                        + ": قرارداد یا گارانتی معتبر ندارد");
            }
        }
        long expiring90 = ctx.contractEquipment().stream()
                .map(ServiceContractEquipment::getContract)
                .collect(Collectors.toMap(c -> c.getId(), c -> c,
                        (a, b) -> a))
                .values().stream()
                .filter(c -> c.getStatus() == ContractStatus.ACTIVE
                        && c.getEndDate() != null
                        && !c.getEndDate().isBefore(ctx.today())
                        && !c.getEndDate().isAfter(ctx.today().plusDays(90)))
                .count();
        return item("contract", "قرارداد و گارانتی معتبر",
                ctx.inService().size(), ok, overdue,
                "هر دستگاه در سرویس قرارداد سرویس فعالِ پوشش‌دهنده امروز "
                        + "یا گارانتی معتبر داشته باشد؛ " + expiring90
                        + " قرارداد این محدوده در ۹۰ روز آینده منقضی می‌شود.",
                "contracts", "قرارداد سرویس و گارانتی", samples);
    }

    private boolean hasCoverage(Ctx ctx, Equipment e) {
        if (e.getWarrantyEnd() != null
                && !e.getWarrantyEnd().isBefore(ctx.today())) {
            return true;
        }
        return ctx.contractEquipment().stream()
                .anyMatch(c -> c.getEquipment().getId().equals(e.getId())
                        && c.getContract().getStatus()
                                == ContractStatus.ACTIVE
                        && (c.getContract().getStartDate() == null
                                || !c.getContract().getStartDate()
                                        .isAfter(ctx.today()))
                        && (c.getContract().getEndDate() == null
                                || !c.getContract().getEndDate()
                                        .isBefore(ctx.today())));
    }

    private ReportDtos.ChecklistItem workOrderItem(Ctx ctx) {
        List<WorkOrder> closedInPeriod = ctx.workOrders().stream()
                .filter(w -> w.getStatus() == WorkOrderStatus.CLOSED
                        && inPeriod(ctx, w.getClosedAt()))
                .toList();
        List<WorkOrder> awaiting = ctx.workOrders().stream()
                .filter(w -> w.getStatus() == WorkOrderStatus.DONE)
                .toList();
        long withAcceptance = closedInPeriod.stream()
                .filter(w -> hasApprovedAcceptance(ctx, w)).count();
        long overdue = awaiting.stream()
                .filter(w -> w.getCompletedAt() != null
                        && w.getCompletedAt().toLocalDate()
                                .isBefore(ctx.today().minusDays(
                                        ACCEPTANCE_OVERDUE_DAYS)))
                .count();
        List<String> samples = new ArrayList<>();
        awaiting.forEach(w -> samples.add(w.getWoNo() + " · "
                + w.getEquipment().getCode()
                + ": انجام‌شده و در انتظار تأیید بخش از "
                + (w.getCompletedAt() == null ? "—"
                        : JalaliDate.format(
                                w.getCompletedAt().toLocalDate()))));
        closedInPeriod.stream()
                .filter(w -> !hasApprovedAcceptance(ctx, w))
                .forEach(w -> samples.add(w.getWoNo() + " · "
                        + w.getEquipment().getCode()
                        + ": در بازه بسته شده ولی تأیید بخش ندارد"));
        long total = closedInPeriod.size() + awaiting.size();
        long ok = withAcceptance;
        if (total == 0) {
            total = 1;
            ok = 1;
        }
        return item("workorder", "دستور کارهای بسته با تأیید بخش", total,
                ok, overdue,
                "دستور کار بسته‌شده در بازه تأیید تحویل بخش داشته باشد و "
                        + "کاری در انتظار تأیید نماند (" + awaiting.size()
                        + " کار اکنون در انتظار تأیید است).",
                "workorders", "دستور کارها", samples);
    }

    private boolean hasApprovedAcceptance(Ctx ctx, WorkOrder wo) {
        return ctx.acceptancesByWo().getOrDefault(wo.getId(), List.of())
                .stream()
                .anyMatch(a -> a.getDecision()
                        == AcceptanceDecision.APPROVED);
    }

    private ReportDtos.ChecklistItem attachmentItem(Ctx ctx) {
        List<String> samples = new ArrayList<>();
        long ok = 0;
        long overdue = 0;
        for (Equipment e : ctx.inService()) {
            List<Attachment> docs = ctx.attachmentsByEquipment()
                    .getOrDefault(e.getId(), List.of());
            boolean expired = docs.stream()
                    .anyMatch(a -> a.getExpiryDate() != null
                            && a.getExpiryDate().isBefore(ctx.today()));
            if (docs.isEmpty()) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": سند پیوست ندارد");
            } else if (expired) {
                overdue++;
                samples.add(e.getCode() + " " + e.getName()
                        + ": سند پیوست منقضی دارد");
            } else {
                ok++;
            }
        }
        return item("attachments", "اسناد پیوست دستگاه‌ها",
                ctx.inService().size(), ok, overdue,
                "برای هر دستگاه در سرویس دست‌کم یک سند پیوست (عکس، دفترچه، "
                        + "گواهی، گارانتی یا قرارداد) باشد و سند منقضی "
                        + "نمانده باشد. فهرست کامل و دانلود یکجا پایین صفحه است.",
                "list", "فهرست تجهیزات و پرونده دستگاه", samples);
    }

    private ReportDtos.ChecklistItem missingItem(Ctx ctx) {
        List<MissingCase> open = ctx.missingCases().stream()
                .filter(m -> m.getState().isOpen()).toList();
        long overdue = open.stream()
                .filter(m -> m.getState() == MissingCaseState.UTL
                        || (m.getSearchDeadline() != null
                                && m.getSearchDeadline()
                                        .isBefore(ctx.today())))
                .count();
        long pendingDisposal = ctx.disposals().stream()
                .filter(d -> d.getState() == DisposalState.PENDING)
                .count();
        List<String> samples = new ArrayList<>();
        open.forEach(m -> samples.add(m.getEquipment().getCode() + " "
                + m.getEquipment().getName() + ": " + m.getState().label()
                + (m.getSearchDeadline() == null ? ""
                        : "، مهلت جستجو " + JalaliDate.format(
                                m.getSearchDeadline()))));
        ctx.disposals().stream()
                .filter(d -> d.getState() == DisposalState.PENDING)
                .forEach(d -> samples.add(d.getEquipment().getCode() + " "
                        + d.getEquipment().getName()
                        + ": اسقاط در انتظار تأیید"));
        long total = Math.max(open.size() + pendingDisposal, 1);
        long ok = open.isEmpty() && pendingDisposal == 0 ? total : 0;
        return item("missing", "دستگاه‌های پیدا‌نشده، UTL و اسقاط", total,
                ok, overdue,
                open.isEmpty() && pendingDisposal == 0
                        ? "پرونده پیدا‌نشده/UTL باز و اسقاط در انتظار تأییدی "
                                + "در این محدوده نیست."
                        : open.size() + " پرونده پیدا‌نشده/UTL باز و "
                                + pendingDisposal
                                + " اسقاط در انتظار تأیید هست؛ سابقه همه در "
                                + "جدول بسته آمده است.",
                "missing", "دستگاه پیدا نشد و UTL", samples);
    }

    private ReportDtos.ChecklistItem usersItem(Ctx ctx) {
        List<String> samples = new ArrayList<>();
        long ok = 0;
        for (Equipment e : ctx.inService()) {
            if (e.getResponsibleUser() == null) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": مسئول ندارد");
            } else if (!e.getResponsibleUser().isActive()) {
                samples.add(e.getCode() + " " + e.getName()
                        + ": مسئولش کاربر غیرفعال است");
            } else {
                ok++;
            }
        }
        long activeUsers = ctx.users().stream().filter(User::isActive)
                .count();
        return item("users", "کاربران و مسئولان دستگاه‌ها",
                ctx.inService().size(), ok, 0,
                "مسئول هر دستگاه در سرویس کاربر فعال باشد (" + activeUsers
                        + " کاربر فعال در سامانه). سابقه آموزش کارکنان در "
                        + "سامانه ثبت نمی‌شود.",
                "users", "کاربران", samples);
    }

    // ---------- شاخص‌های خلاصه ----------

    private List<ReportDtos.Indicator> indicators(Ctx ctx) {
        List<WorkOrder> pmDone = pmCompleted(ctx);
        long pmOnTime = pmDone.stream()
                .filter(w -> w.getOpenedAt() != null
                        && w.getCompletedAt() != null
                        && ChronoUnit.DAYS.between(
                                w.getOpenedAt().toLocalDate(),
                                w.getCompletedAt().toLocalDate())
                                <= PM_ON_TIME_DAYS)
                .count();
        long pmOverdue = ctx.inService().stream()
                .map(e -> ctx.activePlanByEquipment().get(e.getId()))
                .filter(p -> p != null && p.getNextDueDate() != null
                        && p.getNextDueDate().isBefore(ctx.today()))
                .count();
        long calibrationOverdue = ctx.inService().stream()
                .map(e -> ctx.latestCalibration().get(e.getId()))
                .filter(c -> c != null && c.getNextDueDate() != null
                        && c.getNextDueDate().isBefore(ctx.today()))
                .count();
        long calibrationMissing = ctx.inService().stream()
                .filter(e -> !ctx.latestCalibration().containsKey(e.getId()))
                .count();
        long openRecalls = ctx.recallEquipment().stream()
                .filter(r -> r.getRecall().getStatus() == RecallStatus.OPEN
                        && !r.getActionStatus().isDone())
                .map(r -> r.getRecall().getId()).distinct().count();
        long expiredContracts = ctx.contractEquipment().stream()
                .map(ServiceContractEquipment::getContract)
                .collect(Collectors.toMap(c -> c.getId(), c -> c,
                        (a, b) -> a))
                .values().stream()
                .filter(c -> c.getStatus() == ContractStatus.ACTIVE
                        && c.getEndDate() != null
                        && c.getEndDate().isBefore(ctx.today()))
                .count();
        long uncovered = ctx.inService().stream()
                .filter(e -> !hasCoverage(ctx, e)).count();
        long noDocuments = ctx.inService().stream()
                .filter(e -> ctx.attachmentsByEquipment()
                        .getOrDefault(e.getId(), List.of()).isEmpty())
                .count();
        long expiredDocuments = ctx.attachments().stream()
                .filter(a -> a.getExpiryDate() != null
                        && a.getExpiryDate().isBefore(ctx.today()))
                .count();
        long awaiting = ctx.workOrders().stream()
                .filter(w -> w.getStatus() == WorkOrderStatus.DONE).count();
        long missingUtl = ctx.missingCases().stream()
                .filter(m -> m.getState().isOpen()).count();
        String pmPct = pmDone.isEmpty() ? "داده کافی نیست"
                : Math.round(pmOnTime * 1000.0 / pmDone.size()) / 10.0
                        + "٪";
        return List.of(
                indicator("equipment", "تعداد دستگاه",
                        String.valueOf(ctx.equipment().size()),
                        "همه دستگاه‌های محدوده فیلتر؛ در سرویس "
                                + ctx.inService().size() + " دستگاه.",
                        false),
                indicator("pmDone", "PM انجام‌شده در بازه",
                        String.valueOf(pmDone.size()),
                        "دستور کار PM انجام/بسته‌شده با تاریخ انجام در بازه.",
                        false),
                indicator("pmOnTime", "PM به‌موقع",
                        pmOnTime + " از " + pmDone.size() + " (" + pmPct
                                + ")",
                        "PM انجام‌شده حداکثر " + PM_ON_TIME_DAYS
                                + " روز پس از گشایش دستور کار.",
                        false),
                indicator("pmOverdue", "PM معوق",
                        String.valueOf(pmOverdue),
                        "برنامه PM فعال دستگاه در سرویس که سررسیدش گذشته است.",
                        pmOverdue > 0),
                indicator("calibrationOverdue", "کالیبراسیون معوق",
                        String.valueOf(calibrationOverdue),
                        "آخرین کالیبراسیون دستگاه در سرویس که سررسید "
                                + "بعدی‌اش گذشته است؛ "
                                + calibrationMissing
                                + " دستگاه هم کالیبراسیون ثبت‌شده ندارد.",
                        calibrationOverdue > 0 || calibrationMissing > 0),
                indicator("openRecalls", "فراخوان باز",
                        String.valueOf(openRecalls),
                        "فراخوان بازی که اقدام دست‌کم یک دستگاه مشمول این "
                                + "محدوده هنوز تمام نشده است.",
                        openRecalls > 0),
                indicator("expiredContracts", "قرارداد منقضی",
                        String.valueOf(expiredContracts),
                        "قرارداد فعالِ دستگاه‌های محدوده که تاریخ پایانش "
                                + "گذشته و تمدید/فسخ نشده است؛ " + uncovered
                                + " دستگاه در سرویس پوشش قرارداد/گارانتی "
                                + "جاری ندارد.",
                        expiredContracts > 0 || uncovered > 0),
                indicator("documents", "اسناد ناقص",
                        String.valueOf(noDocuments + expiredDocuments),
                        noDocuments + " دستگاه در سرویس سند پیوست ندارد و "
                                + expiredDocuments
                                + " سند پیوست منقضی شده است.",
                        noDocuments + expiredDocuments > 0),
                indicator("awaiting", "در انتظار تأیید بخش",
                        String.valueOf(awaiting),
                        "دستور کار انجام‌شده‌ای که بخش درخواست‌کننده هنوز "
                                + "تحویلش را تأیید نکرده است.",
                        awaiting > 0),
                indicator("missing", "پیدا‌نشده و UTL",
                        String.valueOf(missingUtl),
                        "پرونده باز پیدا‌نشده/UTL در محدوده فیلتر.",
                        missingUtl > 0));
    }

    private static ReportDtos.Indicator indicator(String key, String label,
            String value, String definition, boolean alert) {
        return new ReportDtos.Indicator(key, label, value, definition,
                alert);
    }

    private List<WorkOrder> pmCompleted(Ctx ctx) {
        return ctx.workOrders().stream()
                .filter(w -> w.getType() == WorkOrderType.PM
                        && (w.getStatus() == WorkOrderStatus.DONE
                                || w.getStatus() == WorkOrderStatus.CLOSED)
                        && inPeriod(ctx, w.getCompletedAt()))
                .toList();
    }

    private static boolean inPeriod(Ctx ctx, LocalDateTime at) {
        return at != null && !at.toLocalDate().isBefore(ctx.from())
                && !at.toLocalDate().isAfter(ctx.to());
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    // ---------- جدول‌های کامل بسته ----------

    private List<ReportDtos.SheetData> sheets(Ctx ctx) {
        return List.of(
                equipmentSheet(ctx), pmSheet(ctx), calibrationSheet(ctx),
                riskSheet(ctx), recallSheet(ctx), contractSheet(ctx),
                workOrderSheet(ctx), attachmentSheet(ctx), missingSheet(ctx),
                usersSheet(ctx));
    }

    private ReportDtos.SheetData equipmentSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (Equipment e : ctx.equipment()) {
            List<String> gaps = identityGaps(e);
            rows.add(row(e.getCode(), e.getName(),
                    e.getCategory() == null ? "" : e.getCategory().getName(),
                    e.getManufacturer() == null ? ""
                            : e.getManufacturer().getName(),
                    e.getModel(), e.getSerialNo(), e.getUdi(),
                    e.getLocation() == null ? "" : e.getLocation().getName(),
                    userName(e.getResponsibleUser()), e.getStatus().label(),
                    jalali(e.getPurchaseDate()),
                    gaps.isEmpty() ? "کامل" : String.join("، ", gaps)));
        }
        return sheet("شناسنامه دستگاه‌ها",
                List.of("کد", "نام", "دسته", "سازنده", "مدل", "سریال", "UDI",
                        "بخش", "مسئول", "وضعیت", "تاریخ خرید",
                        "نقص شناسنامه"),
                rows);
    }

    private ReportDtos.SheetData pmSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (Equipment e : ctx.equipment()) {
            PmPlan plan = ctx.activePlanByEquipment().get(e.getId());
            List<WorkOrder> pmDone = ctx.workOrders().stream()
                    .filter(w -> w.getEquipment().getId().equals(e.getId())
                            && w.getType() == WorkOrderType.PM
                            && inPeriod(ctx, w.getCompletedAt()))
                    .toList();
            LocalDateTime lastPm = ctx.workOrders().stream()
                    .filter(w -> w.getEquipment().getId().equals(e.getId())
                            && w.getType() == WorkOrderType.PM
                            && w.getCompletedAt() != null)
                    .map(WorkOrder::getCompletedAt)
                    .max(Comparator.naturalOrder()).orElse(null);
            long checklistDone = ctx.checklistExecutions().stream()
                    .filter(x -> x.getEquipment().getId().equals(e.getId())
                            && x.getStatus()
                                    != PmChecklistExecutionStatus
                                            .IN_PROGRESS
                            && inPeriod(ctx, x.getCompletedAt()))
                    .count();
            long checklistIssues = ctx.checklistExecutions().stream()
                    .filter(x -> x.getEquipment().getId().equals(e.getId())
                            && x.getStatus()
                                    == PmChecklistExecutionStatus
                                            .COMPLETED_WITH_ISSUES
                            && inPeriod(ctx, x.getCompletedAt()))
                    .count();
            String dueStatus = plan == null ? "برنامه فعال ندارد"
                    : plan.getNextDueDate() == null ? "سررسید ثبت نشده"
                    : plan.getNextDueDate().isBefore(ctx.today()) ? "معوق"
                    : "در موعد";
            rows.add(row(e.getCode(), e.getName(),
                    e.getLocation() == null ? "" : e.getLocation().getName(),
                    plan == null ? "ندارد" : "دارد",
                    plan == null || plan.getIntervalValue() == null ? ""
                            : plan.getIntervalValue() + " "
                                    + intervalLabel(plan),
                    plan == null ? "" : jalali(plan.getNextDueDate()),
                    dueStatus, String.valueOf(pmDone.size()),
                    jalali(lastPm), String.valueOf(checklistDone),
                    String.valueOf(checklistIssues)));
        }
        return sheet("PM و چک‌لیست",
                List.of("کد", "دستگاه", "بخش", "برنامه PM فعال", "فاصله",
                        "سررسید بعدی", "وضعیت سررسید",
                        "PM انجام‌شده در بازه", "آخرین PM",
                        "چک‌لیست تمام‌شده در بازه", "چک‌لیست با ایراد"),
                rows);
    }

    private ReportDtos.SheetData calibrationSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (Equipment e : ctx.equipment()) {
            Calibration latest = ctx.latestCalibration().get(e.getId());
            if (latest == null) {
                rows.add(row(e.getCode(), e.getName(), "", "", "", "", "",
                        "ثبت نشده", "ندارد"));
                continue;
            }
            boolean certificate = latest.getCertificateDoc() != null
                    || ctx.attachmentsByEquipment()
                            .getOrDefault(e.getId(), List.of()).stream()
                            .anyMatch(a -> a.getDocType()
                                    == AttachmentDocType.CERTIFICATE);
            String status = latest.getNextDueDate() != null
                    && latest.getNextDueDate().isBefore(ctx.today())
                    ? "معوق"
                    : latest.getResult() == CalibrationResult.RED ? "رد"
                    : "معتبر";
            rows.add(row(e.getCode(), e.getName(),
                    jalali(latest.getPerformedAt()),
                    calibrationResultLabel(latest.getResult()),
                    latest.getMeasuredValue(), latest.getTolerance(),
                    jalali(latest.getNextDueDate()), status,
                    certificate ? "دارد" : "ندارد"));
        }
        return sheet("کالیبراسیون",
                List.of("کد", "دستگاه", "آخرین کالیبراسیون", "نتیجه",
                        "مقدار اندازه‌گیری", "تلرانس", "سررسید بعدی",
                        "وضعیت", "گواهی پیوست"),
                rows);
    }

    private ReportDtos.SheetData riskSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (Equipment e : ctx.equipment()) {
            RiskAssessment risk = ctx.latestRisk().get(e.getId());
            if (risk == null) {
                rows.add(row(e.getCode(), e.getName(), "", "", "", "", "",
                        "", ""));
                continue;
            }
            rows.add(row(e.getCode(), e.getName(),
                    risk.getDeviceRiskClass() == null ? ""
                            : risk.getDeviceRiskClass().labelFa(),
                    risk.getRiskScore() == null ? ""
                            : String.valueOf(risk.getRiskScore()),
                    riskClassLabel(risk.getRiskClass() == null ? ""
                            : risk.getRiskClass().name()),
                    aemDecisionLabel(risk.getAemDecision() == null ? ""
                            : risk.getAemDecision().name()),
                    risk.getSuggestedPmIntervalDays() == null ? ""
                            : risk.getSuggestedPmIntervalDays() + " روز",
                    jalali(risk.getAssessedAt()),
                    userName(risk.getAssessedBy())));
        }
        return sheet("کلاس خطر و AEM",
                List.of("کد", "دستگاه", "کلاس خطر دستگاه", "امتیاز AEM",
                        "سطح خطر", "تصمیم AEM", "فاصله PM پیشنهادی",
                        "تاریخ ارزیابی", "ارزیاب"),
                rows);
    }

    private ReportDtos.SheetData recallSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (RecallEquipment r : ctx.recallEquipment()) {
            rows.add(row(r.getRecall().getReferenceNo(),
                    r.getRecall().getTitle(),
                    r.getRecall().getSourceType().label(),
                    r.getRecall().getSeverity().label(),
                    r.getRecall().getStatus().label(),
                    jalali(r.getRecall().getDeadline()),
                    r.getEquipment().getCode(), r.getEquipment().getName(),
                    r.getActionStatus().label(),
                    userName(r.getResponsibleUser()), r.getMatchReason()));
        }
        return sheet("فراخوان‌ها",
                List.of("شماره اطلاعیه", "عنوان", "منبع", "شدت",
                        "وضعیت فراخوان", "مهلت", "کد دستگاه", "دستگاه",
                        "وضعیت اقدام", "مسئول پیگیری", "دلیل مشمول شدن"),
                rows);
    }

    private ReportDtos.SheetData contractSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (Equipment e : ctx.equipment()) {
            List<ServiceContractEquipment> contracts =
                    ctx.contractEquipment().stream()
                            .filter(c -> c.getEquipment().getId()
                                    .equals(e.getId()))
                            .toList();
            String coverage = hasCoverage(ctx, e) ? "دارد" : "ندارد";
            if (contracts.isEmpty()) {
                rows.add(row(e.getCode(), e.getName(), coverage, "", "", "",
                        "", "", jalali(e.getWarrantyEnd()),
                        e.getWarrantyProvider()));
                continue;
            }
            for (ServiceContractEquipment link : contracts) {
                ServiceContract c = link.getContract();
                String status = c.getStatus().label()
                        + (c.getStatus() == ContractStatus.ACTIVE
                                && c.getEndDate() != null
                                && c.getEndDate().isBefore(ctx.today())
                                ? " — منقضی" : "");
                rows.add(row(e.getCode(), e.getName(), coverage,
                        c.getContractNo(), c.getVendorName(),
                        jalali(c.getStartDate()), jalali(c.getEndDate()),
                        status, jalali(e.getWarrantyEnd()),
                        e.getWarrantyProvider()));
            }
        }
        return sheet("قرارداد و گارانتی",
                List.of("کد", "دستگاه", "پوشش جاری", "شماره قرارداد",
                        "شرکت طرف قرارداد", "شروع قرارداد", "پایان قرارداد",
                        "وضعیت قرارداد", "گارانتی تا", "شرکت گارانتی‌کننده"),
                rows);
    }

    private ReportDtos.SheetData workOrderSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (WorkOrder w : ctx.workOrders()) {
            boolean inScope = inPeriod(ctx, w.getOpenedAt())
                    || inPeriod(ctx, w.getCompletedAt())
                    || inPeriod(ctx, w.getClosedAt())
                    || w.getStatus() == WorkOrderStatus.DONE;
            if (!inScope) {
                continue;
            }
            WorkOrderAcceptance approved = ctx.acceptancesByWo()
                    .getOrDefault(w.getId(), List.of()).stream()
                    .filter(a -> a.getDecision()
                            == AcceptanceDecision.APPROVED)
                    .max(Comparator.comparing(
                            WorkOrderAcceptance::getDecidedAt))
                    .orElse(null);
            String acceptance = approved != null ? "تأیید شده"
                    : w.getStatus() == WorkOrderStatus.DONE
                            ? "در انتظار تأیید بخش"
                    : w.getStatus() == WorkOrderStatus.CLOSED
                            ? "بدون تأیید بخش" : "—";
            rows.add(row(w.getWoNo(), w.getEquipment().getCode(),
                    w.getEquipment().getName(), workOrderTypeLabel(w.getType()),
                    workOrderStatusLabel(w.getStatus()),
                    jalali(w.getOpenedAt()), jalali(w.getCompletedAt()),
                    jalali(w.getClosedAt()), acceptance,
                    approved == null ? "" : approved.getSignerName(),
                    userName(w.getAssignedTo())));
        }
        return sheet("دستور کار و تأیید بخش",
                List.of("شماره دستور کار", "کد دستگاه", "دستگاه", "نوع",
                        "وضعیت", "گشایش", "انجام", "بسته‌شدن", "تأیید بخش",
                        "امضاکننده تأیید", "تکنسین"),
                rows);
    }

    private ReportDtos.SheetData attachmentSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (ReportDtos.AttachmentRow a : attachmentRows(ctx)) {
            rows.add(row(a.equipmentCode(), a.equipmentName(),
                    a.ownerLabel(), a.docTypeLabel(), a.originalName(),
                    a.description(), fileSize(a.sizeBytes()),
                    jalali(a.expiryDate()),
                    a.expiryDate() == null ? "بدون انقضا"
                            : a.expired() ? "منقضی" : "معتبر",
                    jalali(a.uploadedAt()), a.uploadedByName()));
        }
        return sheet("اسناد پیوست",
                List.of("کد دستگاه", "دستگاه", "مالک سند", "نوع سند",
                        "نام فایل", "توضیح", "حجم", "تاریخ انقضا",
                        "وضعیت انقضا", "تاریخ بارگذاری", "بارگذار"),
                rows);
    }

    private ReportDtos.SheetData missingSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (MissingCase m : ctx.missingCases()) {
            rows.add(row(m.getEquipment().getCode(),
                    m.getEquipment().getName(), "پرونده پیدا‌نشده",
                    m.getState().label(),
                    m.getLastKnownLocation() == null ? ""
                            : m.getLastKnownLocation().getName(),
                    jalali(m.getSearchDeadline()),
                    userName(m.getSearchResponsible()), m.getDescription()));
        }
        for (DisposalRecord d : ctx.disposals()) {
            rows.add(row(d.getEquipment().getCode(),
                    d.getEquipment().getName(), "درخواست اسقاط",
                    d.getState().label(), "",
                    jalali(d.getRequestedAt() == null ? null
                            : d.getRequestedAt().toLocalDate()),
                    userName(d.getRequestedBy()),
                    d.getReason() == null ? d.getReasonNote()
                            : d.getReason().label()
                                    + (blank(d.getReasonNote()) ? ""
                                            : " — " + d.getReasonNote())));
        }
        return sheet("پیدا‌نشده، UTL و اسقاط",
                List.of("کد", "دستگاه", "نوع پرونده", "وضعیت",
                        "آخرین محل", "مهلت جستجو / تاریخ درخواست", "مسئول",
                        "توضیح"),
                rows);
    }

    private ReportDtos.SheetData usersSheet(Ctx ctx) {
        List<List<String>> rows = new ArrayList<>();
        for (User user : ctx.users()) {
            long devices = ctx.equipment().stream()
                    .filter(e -> e.getResponsibleUser() != null
                            && e.getResponsibleUser().getId()
                                    .equals(user.getId()))
                    .count();
            rows.add(row(user.getFullName(),
                    user.getRole() == null ? "" : user.getRole().getName(),
                    user.isActive() ? "فعال" : "غیرفعال",
                    String.valueOf(devices)));
        }
        return sheet("کاربران و مسئولان",
                List.of("نام", "نقش", "وضعیت", "دستگاه‌های تحت مسئولیت "
                        + "در محدوده"),
                rows);
    }

    private List<ReportDtos.AttachmentRow> attachmentRows(Ctx ctx) {
        Map<Long, Equipment> equipmentById = ctx.equipment().stream()
                .collect(Collectors.toMap(Equipment::getId, e -> e));
        Map<Long, WorkOrder> woById = ctx.workOrders().stream()
                .collect(Collectors.toMap(WorkOrder::getId, w -> w));
        List<ReportDtos.AttachmentRow> rows = new ArrayList<>();
        for (Attachment a : ctx.attachments()) {
            Equipment equipment;
            String ownerLabel;
            if (a.getOwnerType() == AttachmentOwnerType.EQUIPMENT) {
                equipment = equipmentById.get(a.getOwnerId());
                ownerLabel = "دستگاه";
            } else {
                WorkOrder wo = woById.get(a.getOwnerId());
                equipment = wo == null ? null : wo.getEquipment();
                ownerLabel = wo == null ? "دستور کار"
                        : "دستور کار " + wo.getWoNo();
            }
            rows.add(new ReportDtos.AttachmentRow(a.getId(),
                    equipment == null ? null : equipment.getId(),
                    equipment == null ? "" : equipment.getCode(),
                    equipment == null ? "" : equipment.getName(),
                    ownerLabel, a.getDocType().name(),
                    docTypeLabel(a.getDocType()), a.getOriginalName(),
                    a.getDescription(), a.getSizeBytes(), a.getExpiryDate(),
                    a.getExpiryDate() != null
                            && a.getExpiryDate().isBefore(ctx.today()),
                    a.getUploadedAt(), userName(a.getUploadedBy())));
        }
        return rows;
    }

    // ---------- دانلود یکجای اسناد (zip) ----------

    @Override
    @Transactional(readOnly = true)
    public byte[] attachmentsZip(List<Long> attachmentIds) {
        if (attachmentIds == null || attachmentIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "دست‌کم یک سند برای دانلود یکجا انتخاب کنید.");
        }
        List<Long> ids = attachmentIds.stream().distinct().toList();
        if (ids.size() > MAX_ZIP_FILES) {
            throw new IllegalArgumentException(
                    "دانلود یکجا حداکثر " + MAX_ZIP_FILES
                            + " سند است؛ انتخاب را کمتر کنید.");
        }
        StringBuilder manifest = new StringBuilder();
        manifest.append("فهرست اسناد بسته اعتباربخشی — تولید ")
                .append(JalaliDate.format(LocalDate.now())).append("\n\n");
        Set<String> usedNames = new HashSet<>();
        int included = 0;
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(out,
                     StandardCharsets.UTF_8)) {
            for (Long id : ids) {
                Attachment attachment = attachmentRepository.findById(id)
                        .orElse(null);
                if (attachment == null) {
                    manifest.append("نیامد: سند با شناسه ").append(id)
                            .append(" پیدا نشد.\n");
                    continue;
                }
                String folder = zipFolder(attachment);
                String entryName = uniqueEntry(usedNames, folder + "/"
                        + safeFileName(attachment.getOriginalName()));
                try {
                    AttachmentService.FileContent file =
                            attachmentService.file(id);
                    zip.putNextEntry(new ZipEntry(entryName));
                    Files.copy(file.path(), zip);
                    zip.closeEntry();
                    included++;
                    manifest.append("آمد: ").append(entryName)
                            .append(" (").append(
                                    docTypeLabel(attachment.getDocType()))
                            .append(")\n");
                } catch (NotFoundException | IOException ex) {
                    manifest.append("نیامد: ")
                            .append(attachment.getOriginalName())
                            .append(" — فایل روی سرور پیدا نشد.\n");
                }
            }
            if (included == 0) {
                throw new IllegalArgumentException(
                        "هیچ‌کدام از سندهای انتخاب‌شده روی سرور پیدا نشد؛ "
                                + "فهرست اسناد را تازه کنید.");
            }
            zip.putNextEntry(new ZipEntry("فهرست-اسناد.txt"));
            zip.write(manifest.toString().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.finish();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "ساخت فایل zip اسناد ممکن نشد.", ex);
        }
    }

    private String zipFolder(Attachment attachment) {
        if (attachment.getOwnerType() == AttachmentOwnerType.EQUIPMENT) {
            return equipmentRepository.findById(attachment.getOwnerId())
                    .map(e -> safeFileName(e.getCode() + " " + e.getName()))
                    .orElse("دستگاه نامشخص");
        }
        if (attachment.getOwnerType() == AttachmentOwnerType.WORK_ORDER) {
            return workOrderRepository.findById(attachment.getOwnerId())
                    .map(w -> safeFileName("دستور کار " + w.getWoNo() + " "
                            + w.getEquipment().getCode()))
                    .orElse("دستور کار نامشخص");
        }
        return "سایر اسناد";
    }

    private static String safeFileName(String name) {
        String safe = name == null ? "سند" : name
                .replaceAll("[\\\\/:*?\"<>|]", "-").trim();
        return safe.isEmpty() ? "سند" : safe;
    }

    private static String uniqueEntry(Set<String> used, String name) {
        if (used.add(name)) {
            return name;
        }
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 2; ; i++) {
            String candidate = base + " (" + i + ")" + ext;
            if (used.add(candidate)) {
                return candidate;
            }
        }
    }

    // ---------- برچسب و کمکی ----------

    private static ReportDtos.SheetData sheet(String title,
            List<String> headers, List<List<String>> rows) {
        return new ReportDtos.SheetData(title, headers, rows);
    }

    private static List<String> row(Object... values) {
        List<String> row = new ArrayList<>();
        for (Object value : values) {
            row.add(value == null ? "" : value.toString());
        }
        return row;
    }

    private static String userName(User user) {
        return user == null ? "" : user.getFullName();
    }

    private static String jalali(LocalDate date) {
        return date == null ? "" : JalaliDate.format(date);
    }

    private static String jalali(LocalDateTime at) {
        return at == null ? "" : JalaliDate.format(at.toLocalDate());
    }

    private static String fileSize(long bytes) {
        if (bytes >= 1024 * 1024) {
            return Math.round(bytes * 10.0 / (1024 * 1024)) / 10.0
                    + " مگابایت";
        }
        if (bytes >= 1024) {
            return Math.round(bytes / 1024.0) + " کیلوبایت";
        }
        return bytes + " بایت";
    }

    private static String intervalLabel(PmPlan plan) {
        return switch (plan.getIntervalType()) {
            case TIME -> "روز";
            case METER -> "واحد کارکرد";
            case BOTH -> "روز/کارکرد";
        };
    }

    private static String calibrationResultLabel(CalibrationResult result) {
        if (result == null) {
            return "";
        }
        return switch (result) {
            case GREEN -> "قبول";
            case YELLOW -> "مشروط";
            case RED -> "رد";
        };
    }

    private static String riskClassLabel(String name) {
        return switch (name) {
            case "HIGH" -> "بالا";
            case "MEDIUM" -> "متوسط";
            case "LOW" -> "کم";
            default -> name;
        };
    }

    private static String aemDecisionLabel(String name) {
        return switch (name) {
            case "FULL_PM" -> "PM کامل";
            case "ALTERNATIVE" -> "نگهداری جایگزین (AEM)";
            default -> name;
        };
    }

    private static String workOrderTypeLabel(WorkOrderType type) {
        return switch (type) {
            case REPAIR -> "تعمیر";
            case PM -> "سرویس دوره‌ای (PM)";
            case CALIBRATION -> "کالیبراسیون";
            case INSPECTION -> "بازرسی";
            case INSTALL -> "نصب";
            case RELOCATION -> "جابه‌جایی";
        };
    }

    private static String workOrderStatusLabel(WorkOrderStatus status) {
        return switch (status) {
            case NEW -> "جدید";
            case ASSIGNED -> "ارجاع شده";
            case IN_PROGRESS -> "در حال انجام";
            case WAITING_PART -> "در انتظار قطعه";
            case WAITING_DECISION -> "در انتظار تصمیم";
            case DONE -> "انجام‌شده، در انتظار تأیید بخش";
            case RETURNED -> "برگشت برای اصلاح";
            case CLOSED -> "بسته شده";
        };
    }

    private static String docTypeLabel(AttachmentDocType type) {
        return switch (type) {
            case EQUIPMENT_PHOTO -> "عکس دستگاه";
            case WORK_PHOTO -> "عکس کار";
            case BEFORE_PHOTO -> "عکس قبل از تعمیر";
            case AFTER_PHOTO -> "عکس بعد از تعمیر";
            case MANUAL -> "دفترچه راهنما";
            case WARRANTY -> "گارانتی";
            case INVOICE -> "فاکتور";
            case MINUTES -> "صورت‌جلسه";
            case CERTIFICATE -> "گواهی / مجوز";
            case SERVICE_REPORT -> "گزارش سرویس / تعمیر";
            case CONTRACT -> "قرارداد";
            case PM_GUIDE_PHOTO -> "عکس راهنمای مرحله PM";
            case PM_RESULT_PHOTO -> "عکس نتیجه مرحله PM";
            case OTHER -> "سایر";
        };
    }

    /** ارزیابی جاری هر دستگاه: تازه‌ترین سطر آن. */
    private List<RiskAssessment> latestAssessments() {
        Map<Long, RiskAssessment> latest = new LinkedHashMap<>();
        for (RiskAssessment assessment : riskAssessmentRepository
                .findAllByOrderByAssessedAtDescIdDesc()) {
            latest.putIfAbsent(assessment.getEquipment().getId(),
                    assessment);
        }
        return List.copyOf(latest.values());
    }

    private void mapRows(StringBuilder sb, String section,
                         Map<String, Long> values) {
        values.forEach((key, value) -> row(sb, section, key, value));
    }

    private void row(StringBuilder sb, String section, String key,
                     long value) {
        sb.append(escape(section)).append(',')
                .append(escape(key)).append(',')
                .append(value).append('\n');
    }

    /** در CSV اگر فیلدی ویرگول، نقل‌قول یا خط جدید دارد، داخل "..." می‌آید و " دو برابر می‌شود. */
    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static <T> Map<String, Long> groupBy(List<T> items,
            Function<T, String> keyFn) {
        return items.stream().collect(Collectors.groupingBy(keyFn,
                java.util.TreeMap::new, Collectors.counting()));
    }
}
