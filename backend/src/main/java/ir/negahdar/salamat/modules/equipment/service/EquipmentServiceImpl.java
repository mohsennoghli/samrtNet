package ir.negahdar.salamat.modules.equipment.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.contract.model.RecallEquipment;
import ir.negahdar.salamat.modules.contract.model.RecallSeverity;
import ir.negahdar.salamat.modules.contract.model.RecallStatus;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipment;
import ir.negahdar.salamat.modules.contract.repository.RecallEquipmentRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractEquipmentRepository;
import ir.negahdar.salamat.modules.contract.service.ContractServiceImpl;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentCategory;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatusHistory;
import ir.negahdar.salamat.modules.equipment.model.Location;
import ir.negahdar.salamat.modules.equipment.model.Manufacturer;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentCategoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentStatusHistoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.LocationRepository;
import ir.negahdar.salamat.modules.equipment.repository.ManufacturerRepository;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.loaner.model.LoanerAssignment;
import ir.negahdar.salamat.modules.loaner.repository.LoanerAssignmentRepository;
import ir.negahdar.salamat.modules.missing.model.DisposalState;
import ir.negahdar.salamat.modules.missing.model.MissingCase;
import ir.negahdar.salamat.modules.missing.model.MissingCaseState;
import ir.negahdar.salamat.modules.missing.repository.DisposalRecordRepository;
import ir.negahdar.salamat.modules.missing.repository.MissingCaseRepository;
import ir.negahdar.salamat.modules.identity.service.UserService;
import ir.negahdar.salamat.modules.planned.model.RiskAssessment;
import ir.negahdar.salamat.modules.planned.repository.RiskAssessmentRepository;
import ir.negahdar.salamat.modules.planned.service.AemScoring;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderAcceptance;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderAcceptanceRepository;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EquipmentServiceImpl implements EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final EquipmentCategoryRepository categoryRepository;
    private final ManufacturerRepository manufacturerRepository;
    private final LocationRepository locationRepository;
    private final EquipmentStatusHistoryRepository statusHistoryRepository;
    private final UserService userService;
    private final WorkOrderService workOrderService;
    private final WorkOrderAcceptanceRepository acceptanceRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final RecallEquipmentRepository recallEquipmentRepository;
    private final ServiceContractEquipmentRepository contractEquipmentRepository;
    private final LoanerAssignmentRepository loanerAssignmentRepository;
    private final MissingCaseRepository missingCaseRepository;
    private final DisposalRecordRepository disposalRecordRepository;

    private final EntityManager entityManager;

    public EquipmentServiceImpl(EquipmentRepository equipmentRepository,
                            EquipmentCategoryRepository categoryRepository,
                            ManufacturerRepository manufacturerRepository,
                            LocationRepository locationRepository,
                            EquipmentStatusHistoryRepository statusHistoryRepository,
                            UserService userService,
                            WorkOrderService workOrderService,
                            WorkOrderAcceptanceRepository acceptanceRepository,
                            RiskAssessmentRepository riskAssessmentRepository,
                            RecallEquipmentRepository recallEquipmentRepository,
                            ServiceContractEquipmentRepository contractEquipmentRepository,
                            LoanerAssignmentRepository loanerAssignmentRepository,
                            MissingCaseRepository missingCaseRepository,
                            DisposalRecordRepository disposalRecordRepository,
                            EntityManager entityManager) {
        this.entityManager = entityManager;
        this.equipmentRepository = equipmentRepository;
        this.categoryRepository = categoryRepository;
        this.manufacturerRepository = manufacturerRepository;
        this.locationRepository = locationRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.userService = userService;
        this.workOrderService = workOrderService;
        this.acceptanceRepository = acceptanceRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.recallEquipmentRepository = recallEquipmentRepository;
        this.contractEquipmentRepository = contractEquipmentRepository;
        this.loanerAssignmentRepository = loanerAssignmentRepository;
        this.missingCaseRepository = missingCaseRepository;
        this.disposalRecordRepository = disposalRecordRepository;
    }

    /**
     * ثبت دستگاه جدید از فرم. اگر کد خالی باشد کد خودکار یکتا ساخته می‌شود
     * (پیشوند دسته + «-» + شماره ۴ رقمی از دنباله equipment_seq)؛ اگر کد دستی
     * داده شود یکتا بودنش بررسی می‌شود. سریال هم اگر پر باشد باید یکتا باشد.
     */
    @Override
    public EquipmentDtos.Response create(EquipmentDtos.Create dto) {
        EquipmentCategory category = findCategory(dto.categoryId());
        validateDates(dto.purchaseDate(), dto.warrantyEnd());

        String serialNo = blankToNull(dto.serialNo());
        if (serialNo != null && equipmentRepository.existsBySerialNoIgnoreCase(serialNo)) {
            throw new ConflictException("شماره سریال تکراری است: " + serialNo
                    + " — این سریال قبلاً برای دستگاه دیگری ثبت شده است");
        }

        String code = blankToNull(dto.code());
        if (code == null) {
            code = nextAutoCode(category);
        } else if (equipmentRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("کد دستگاه تکراری است: " + code
                    + " — این کد قبلاً برای دستگاه دیگری ثبت شده است");
        }

        Equipment equipment = new Equipment();
        equipment.setCode(code);
        equipment.setName(dto.name().trim());
        equipment.setCategory(category);
        equipment.setManufacturer(findManufacturer(dto.manufacturerId()));
        equipment.setModel(blankToNull(dto.model()));
        equipment.setSerialNo(serialNo);
        equipment.setUdi(blankToNull(dto.udi()));
        equipment.setLocation(findLocation(dto.locationId()));
        equipment.setResponsibleUser(findResponsibleUser(dto.responsibleUserId()));
        equipment.setPurchaseDate(dto.purchaseDate());
        equipment.setWarrantyEnd(dto.warrantyEnd());
        equipment.setStatus(dto.status() == null ? EquipmentStatus.ACTIVE : dto.status());
        requireManualStatus(equipment.getStatus(), null);

        Equipment saved = equipmentRepository.save(equipment);
        recordStatusHistory(saved, "ثبت دستگاه در سامانه");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    @Override
    public EquipmentDtos.Response getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    /**
     * پیدا کردن دستگاه با کدش برای اسکن QR/بارکد و ورود دستی کد.
     * فاصله‌های اضافه و ارقام فارسی/عربی (مثلاً «MON-۰۰۰۱» با صفحه‌کلید فارسی)
     * نرمال می‌شوند و بزرگی/کوچکی حروف لاتین مهم نیست.
     */
    @Transactional(readOnly = true)
    @Override
    public EquipmentDtos.Response getByCode(String code) {
        String normalized = normalizeCode(code);
        if (normalized == null) {
            throw new NotFoundException("کد دستگاه وارد نشده است؛ کد روی برچسب را وارد کنید.");
        }
        return equipmentRepository.findByCodeIgnoreCase(normalized)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاهی با کد «" + normalized + "» پیدا نشد؛ کد روی برچسب را بررسی کنید."));
    }

    /** نرمال‌سازی کد ورودی اسکن/دستی: trim و تبدیل ارقام فارسی و عربی به لاتین */
    static String normalizeCode(String code) {
        if (code == null) return null;
        StringBuilder out = new StringBuilder(code.length());
        for (char c : code.trim().toCharArray()) {
            if (c >= '۰' && c <= '۹') out.append((char) ('0' + (c - '۰')));
            else if (c >= '٠' && c <= '٩') out.append((char) ('0' + (c - '٠')));
            else out.append(c);
        }
        String result = out.toString().trim();
        return result.isEmpty() ? null : result;
    }

    @Transactional(readOnly = true)
    @Override
    public List<EquipmentDtos.Response> listAll() {
        return withRiskSummaries(equipmentRepository.findAll());
    }

    @Transactional(readOnly = true)
    @Override
    public List<EquipmentDtos.Response> search(String q) {
        if (q == null || q.isBlank()) {
            return listAll();
        }
        return withRiskSummaries(equipmentRepository.search(q.trim()));
    }

    /**
     * ویرایش دستگاه با فرم کامل: فیلد اختیاریِ خالی مقدار قبلی را پاک می‌کند.
     * یکتا بودن کد و سریال نسبت به دستگاه‌های دیگر بررسی می‌شود و اگر وضعیت
     * عوض شده باشد در سابقه وضعیت ثبت می‌شود.
     */
    @Override
    public EquipmentDtos.Response update(Long id, EquipmentDtos.Update dto) {
        Equipment equipment = findOrThrow(id);
        EquipmentCategory category = findCategory(dto.categoryId());
        validateDates(dto.purchaseDate(), dto.warrantyEnd());

        String code = dto.code().trim();
        if (equipmentRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("کد دستگاه تکراری است: " + code
                    + " — این کد قبلاً برای دستگاه دیگری ثبت شده است");
        }
        String serialNo = blankToNull(dto.serialNo());
        if (serialNo != null && equipmentRepository.existsBySerialNoIgnoreCaseAndIdNot(serialNo, id)) {
            throw new ConflictException("شماره سریال تکراری است: " + serialNo
                    + " — این سریال قبلاً برای دستگاه دیگری ثبت شده است");
        }

        EquipmentStatus previousStatus = equipment.getStatus();
        if (dto.status() != null) {
            requireManualStatus(dto.status(), previousStatus);
        }
        equipment.setCode(code);
        equipment.setName(dto.name().trim());
        equipment.setCategory(category);
        equipment.setManufacturer(findManufacturer(dto.manufacturerId()));
        equipment.setModel(blankToNull(dto.model()));
        equipment.setSerialNo(serialNo);
        equipment.setUdi(blankToNull(dto.udi()));
        equipment.setLocation(findLocation(dto.locationId()));
        equipment.setResponsibleUser(findResponsibleUser(dto.responsibleUserId()));
        equipment.setPurchaseDate(dto.purchaseDate());
        equipment.setWarrantyEnd(dto.warrantyEnd());
        if (dto.status() != null) {
            equipment.setStatus(dto.status());
        }

        Equipment saved = equipmentRepository.save(equipment);
        if (saved.getStatus() != previousStatus) {
            recordStatusHistory(saved, "تغییر وضعیت از فرم ویرایش دستگاه");
        }
        return toResponse(saved);
    }

    /** گزینه‌های انتخابی فرم ثبت/ویرایش دستگاه؛ مسئول فقط از کاربران فعال انتخاب می‌شود */
    @Transactional(readOnly = true)
    @Override
    public EquipmentDtos.FormOptions formOptions() {
        List<EquipmentDtos.CategoryOption> categories = categoryRepository.findAll().stream()
                .sorted(Comparator.comparing(EquipmentCategory::getId))
                .map(c -> new EquipmentDtos.CategoryOption(c.getId(), c.getCode(), c.getName(),
                        c.getParent() == null ? null : c.getParent().getId()))
                .toList();
        List<EquipmentDtos.ManufacturerOption> manufacturers = manufacturerRepository.findAll().stream()
                .sorted(Comparator.comparing(m -> m.getName().toLowerCase()))
                .map(m -> new EquipmentDtos.ManufacturerOption(m.getId(), m.getName(), m.getCountry()))
                .toList();
        List<EquipmentDtos.LocationOption> locations = locationRepository.findAll().stream()
                .sorted(Comparator.comparing(l -> l.getId()))
                .map(l -> new EquipmentDtos.LocationOption(l.getId(), l.getName(),
                        l.getParent() == null ? null : l.getParent().getId(),
                        l.getType() == null ? null : l.getType().name()))
                .toList();
        List<EquipmentDtos.UserOption> responsibleUsers = userService.listAll().stream()
                .filter(u -> u.active())
                .map(u -> new EquipmentDtos.UserOption(u.id(), u.fullName(), u.roleName()))
                .toList();
        return new EquipmentDtos.FormOptions(categories, manufacturers, locations, responsibleUsers);
    }

    /** حذف فقط وقتی هیچ دستور کاری ندارد؛ در غیر این صورت 409 */
    @Override
    public void delete(Long id) {
        Equipment equipment = findOrThrow(id);
        if (workOrderService.existsByEquipmentId(id)) {
            throw new ConflictException("تجهیز دارای دستور کار است و قابل حذف نیست: " + equipment.getCode());
        }
        equipmentRepository.delete(equipment);
    }

    /** پرونده کامل تجهیز: مشخصات + اسناد + سابقه وضعیت + دستور کارها + کالیبراسیون‌ها + برنامه‌های PM */
    @Transactional(readOnly = true)
    @Override
    public EquipmentDtos.CompleteRecord getCompleteRecord(Long id) {
        Equipment equipment = findOrThrow(id);
        return new EquipmentDtos.CompleteRecord(
                toResponse(equipment),
                equipment.getDocuments().stream()
                        .map(d -> new EquipmentDtos.DocumentDto(d.getId(), d.getDocType(), d.getFilePath(), d.getExpiryDate()))
                        .toList(),
                statusHistoryRepository.findByEquipmentIdOrderByIdAsc(id).stream()
                        .map(h -> new EquipmentDtos.StatusHistoryDto(h.getId(), h.getStatus(),
                                h.getChangedBy() == null ? null : h.getChangedBy().getId(),
                                h.getChangedAt() == null ? null : h.getChangedAt().toString(), h.getNote()))
                        .toList(),
                workOrderSummaries(equipment),
                equipment.getCalibrations().stream()
                        .map(c -> new EquipmentDtos.CalibrationSummaryDto(c.getId(),
                                c.getPerformedAt() == null ? null : c.getPerformedAt().toString(),
                                c.getNextDueDate(), c.getResult().name(), c.getMeasuredValue(), c.getTolerance()))
                        .toList(),
                equipment.getPmPlans().stream()
                        .map(p -> new EquipmentDtos.PmPlanSummaryDto(p.getId(), p.getIntervalType().name(),
                                p.getIntervalValue(), p.getNextDueDate(), p.getNextDueMeter(), p.isActive()))
                        .toList()
        );
    }

    /** دستور کارهای پرونده دستگاه همراه سابقه تأیید/رد تحویل هر کدام (گام ۶). */
    private List<EquipmentDtos.WorkOrderSummaryDto> workOrderSummaries(Equipment equipment) {
        List<Long> workOrderIds = equipment.getWorkOrders().stream()
                .map(w -> w.getId()).toList();
        Map<Long, List<WorkOrderAcceptance>> acceptancesByWorkOrder = workOrderIds.isEmpty()
                ? Map.of()
                : acceptanceRepository
                        .findByWorkOrderIdInOrderByDecidedAtAscIdAsc(workOrderIds)
                        .stream()
                        .collect(Collectors.groupingBy(a -> a.getWorkOrder().getId()));
        return equipment.getWorkOrders().stream()
                .map(w -> new EquipmentDtos.WorkOrderSummaryDto(w.getId(), w.getWoNo(),
                        w.getType().name(), w.getStatus().name(), w.getPriority().name(),
                        w.getOpenedAt() == null ? null : w.getOpenedAt().toString(),
                        w.getClosedAt() == null ? null : w.getClosedAt().toString(),
                        w.getAssignedTo() == null ? null : w.getAssignedTo().getFullName(),
                        acceptancesByWorkOrder.getOrDefault(w.getId(), List.of()).stream()
                                .map(a -> new WorkOrderDtos.AcceptanceResponse(
                                        a.getId(), a.getDecision().name(),
                                        a.getDecidedBy().getId(), a.getDecidedBy().getFullName(),
                                        a.getSignerName(), a.getReason(), a.getSignatureImage(),
                                        a.getDecidedAt()))
                                .toList()))
                .toList();
    }

    @Override
    public Equipment findOrThrow(Long id) {
        return equipmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("دستگاه یافت نشد: " + id));
    }

    @Override
    public EquipmentDtos.Response toResponse(Equipment e) {
        RiskAssessment assessment = e.getId() == null ? null : riskAssessmentRepository
                .findFirstByEquipmentIdOrderByAssessedAtDescIdDesc(e.getId())
                .orElse(null);
        return toResponse(e, assessment);
    }

    /** فهرست دستگاه‌ها با خلاصه کلاس خطر/AEM و فراخوان باز هر کدام. */
    private List<EquipmentDtos.Response> withRiskSummaries(List<Equipment> equipment) {
        Map<Long, RiskAssessment> latest = new java.util.LinkedHashMap<>();
        for (RiskAssessment assessment : riskAssessmentRepository
                .findAllByOrderByAssessedAtDescIdDesc()) {
            latest.putIfAbsent(assessment.getEquipment().getId(), assessment);
        }
        Map<Long, RecallSummary> recalls = openRecallSummaries();
        Map<Long, List<ServiceContractEquipment>> contractItems =
                contractItemsByEquipment();
        Map<Long, LoanerSummary> loaners = openLoanerSummaries();
        Map<Long, MissingSummary> missing = missingSummaries();
        return equipment.stream()
                .map(e -> toResponse(e, latest.get(e.getId()),
                        recalls.get(e.getId()),
                        ContractServiceImpl.coverageOf(e,
                                contractItems.getOrDefault(e.getId(),
                                        List.of()),
                                LocalDate.now()),
                        loaners.get(e.getId()), missing.get(e.getId())))
                .toList();
    }

    private Map<Long, List<ServiceContractEquipment>> contractItemsByEquipment() {
        Map<Long, List<ServiceContractEquipment>> map =
                new java.util.LinkedHashMap<>();
        for (ServiceContractEquipment item
                : contractEquipmentRepository.findAll()) {
            map.computeIfAbsent(item.getEquipment().getId(),
                    k -> new java.util.ArrayList<>()).add(item);
        }
        return map;
    }

    /** خلاصه فراخوان‌های باز یک دستگاه برای هشدار کارت (گام ۹). */
    private record RecallSummary(int open, int pending,
                                 RecallSeverity highestSeverity) {
    }

    private Map<Long, RecallSummary> openRecallSummaries() {
        Map<Long, int[]> counts = new java.util.LinkedHashMap<>();
        Map<Long, RecallSeverity> highest = new java.util.LinkedHashMap<>();
        for (RecallEquipment item : recallEquipmentRepository
                .findByRecallStatus(RecallStatus.OPEN)) {
            Long equipmentId = item.getEquipment().getId();
            int[] pair = counts.computeIfAbsent(equipmentId, k -> new int[2]);
            pair[0]++;
            if (!item.getActionStatus().isDone()) {
                pair[1]++;
            }
            RecallSeverity severity = item.getRecall().getSeverity();
            highest.merge(equipmentId, severity,
                    (a, b) -> a.rank() >= b.rank() ? a : b);
        }
        Map<Long, RecallSummary> result = new java.util.LinkedHashMap<>();
        counts.forEach((id, pair) -> result.put(id,
                new RecallSummary(pair[0], pair[1], highest.get(id))));
        return result;
    }

    private EquipmentDtos.Response toResponse(Equipment e, RiskAssessment assessment) {
        return toResponse(e, assessment,
                e.getId() == null ? null : openRecallSummaries().get(e.getId()),
                ContractServiceImpl.coverageOf(e,
                        e.getId() == null ? List.of()
                                : contractEquipmentRepository
                                        .findByEquipmentId(e.getId()),
                        LocalDate.now()),
                e.getId() == null ? null : openLoanerSummaries().get(e.getId()),
                e.getId() == null ? null : missingSummaries().get(e.getId()));
    }

    /**
     * خلاصه پیدا نشد/UTL و اسقاط یک دستگاه برای نشان کارت (گام ۱۲):
     * پرونده باز جستجو یا UTL و درخواست اسقاط در انتظار تأیید.
     */
    private record MissingSummary(MissingCase openCase,
                                  boolean pendingDisposal) {
    }

    private Map<Long, MissingSummary> missingSummaries() {
        Map<Long, MissingCase> open = new java.util.LinkedHashMap<>();
        for (MissingCase missingCase : missingCaseRepository
                .findAllByOrderByReportedAtDescIdDesc()) {
            if (missingCase.getState().isOpen()) {
                open.putIfAbsent(missingCase.getEquipment().getId(),
                        missingCase);
            }
        }
        java.util.Set<Long> pending = new java.util.LinkedHashSet<>();
        for (var disposal : disposalRecordRepository
                .findAllByOrderByRequestedAtDescIdDesc()) {
            if (disposal.getState() == DisposalState.PENDING) {
                pending.add(disposal.getEquipment().getId());
            }
        }
        Map<Long, MissingSummary> result = new java.util.LinkedHashMap<>();
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
        ids.addAll(open.keySet());
        ids.addAll(pending);
        for (Long id : ids) {
            result.put(id, new MissingSummary(open.get(id),
                    pending.contains(id)));
        }
        return result;
    }

    /**
     * وضعیت‌های پیدا نشد، UTL و اسقاط‌شده از فرم دستی گذاشته یا
     * برداشته نمی‌شوند؛ گردش کار گام ۱۲ سابقه‌شان را نگه می‌دارد.
     */
    private void requireManualStatus(EquipmentStatus target,
                                     EquipmentStatus previous) {
        if (target == previous) {
            return;
        }
        if (target == EquipmentStatus.MISSING
                || target == EquipmentStatus.UNABLE_TO_LOCATE
                || target == EquipmentStatus.SCRAPPED) {
            throw new ConflictException("وضعیت «" + target.label()
                    + "» از فرم دستگاه گذاشته نمی‌شود؛ از صفحه "
                    + "«دستگاه پیدا نشد و UTL» با گردش کار و سابقه "
                    + "ثبتش کنید.");
        }
        if (previous == EquipmentStatus.MISSING
                || previous == EquipmentStatus.UNABLE_TO_LOCATE
                || previous == EquipmentStatus.SCRAPPED) {
            throw new ConflictException("دستگاه در وضعیت «"
                    + previous.label() + "» است و وضعیتش از فرم "
                    + "عوض نمی‌شود؛ پیدا شدن یا اسقاط را در صفحه "
                    + "«دستگاه پیدا نشد و UTL» ثبت کنید.");
        }
    }

    /**
     * خلاصه جایگزین یک دستگاه برای نشان کارت (گام ۱۱): تحویل بازِ
     * خودش به‌عنوان جایگزین و تحویل بازِ جایگزینی که برایش آمده است.
     */
    private record LoanerSummary(LoanerAssignment asLoaner,
                                 LoanerAssignment asBroken) {
    }

    private Map<Long, LoanerSummary> openLoanerSummaries() {
        Map<Long, LoanerAssignment> asLoaner = new java.util.LinkedHashMap<>();
        Map<Long, LoanerAssignment> asBroken = new java.util.LinkedHashMap<>();
        for (LoanerAssignment assignment
                : loanerAssignmentRepository
                        .findAllByOrderByAssignedAtDescIdDesc()) {
            if (!assignment.isOpen()) {
                continue;
            }
            asLoaner.putIfAbsent(assignment.getLoanerEquipment().getId(),
                    assignment);
            asBroken.putIfAbsent(assignment.getBrokenEquipment().getId(),
                    assignment);
        }
        Map<Long, LoanerSummary> result = new java.util.LinkedHashMap<>();
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
        ids.addAll(asLoaner.keySet());
        ids.addAll(asBroken.keySet());
        for (Long id : ids) {
            result.put(id, new LoanerSummary(asLoaner.get(id),
                    asBroken.get(id)));
        }
        return result;
    }

    /** وضعیت استخر جایگزین: موجود، در استفاده یا خارج از سرویس. */
    public static String loanerStateOf(Equipment e, LoanerAssignment openAssignment) {
        if (!e.isLoaner()) {
            return null;
        }
        if (openAssignment != null) {
            return "IN_USE";
        }
        return switch (e.getStatus()) {
            case IN_REPAIR, STOPPED, SCRAPPED, MISSING,
                    UNABLE_TO_LOCATE -> "OUT_OF_SERVICE";
            case ACTIVE, RESERVED -> "AVAILABLE";
        };
    }

    public static String loanerStateLabel(String state) {
        if (state == null) {
            return null;
        }
        return switch (state) {
            case "AVAILABLE" -> "جایگزین موجود";
            case "IN_USE" -> "جایگزین در استفاده";
            case "OUT_OF_SERVICE" -> "جایگزین خارج از سرویس";
            default -> state;
        };
    }

    public static boolean loanerOverdue(LoanerAssignment assignment) {
        return assignment != null && assignment.isOpen()
                && assignment.getExpectedReturnDate() != null
                && assignment.getExpectedReturnDate()
                        .isBefore(LocalDate.now());
    }

    private EquipmentDtos.Response toResponse(Equipment e, RiskAssessment assessment,
                                              RecallSummary recall,
                                              ContractServiceImpl.Coverage coverage,
                                              LoanerSummary loaner,
                                              MissingSummary missing) {
        Integer suggested = null;
        if (assessment != null) {
            suggested = assessment.getSuggestedPmIntervalDays() != null
                    ? assessment.getSuggestedPmIntervalDays()
                    : AemScoring.suggestedIntervalDays(
                            assessment.getRiskScore() == null ? 0 : assessment.getRiskScore(),
                            assessment.getDeviceRiskClass());
        }
        return new EquipmentDtos.Response(
                e.getId(), e.getCode(), e.getName(),
                e.getCategory() == null ? null : e.getCategory().getId(),
                e.getCategory() == null ? null : e.getCategory().getName(),
                e.getManufacturer() == null ? null : e.getManufacturer().getId(),
                e.getManufacturer() == null ? null : e.getManufacturer().getName(),
                e.getModel(), e.getSerialNo(), e.getUdi(),
                e.getLocation() == null ? null : e.getLocation().getId(),
                e.getLocation() == null ? null : e.getLocation().getName(),
                e.getResponsibleUser() == null ? null : e.getResponsibleUser().getId(),
                e.getResponsibleUser() == null ? null : e.getResponsibleUser().getFullName(),
                e.getStatus(), e.getPurchaseDate(), e.getWarrantyEnd(),
                assessment == null || assessment.getDeviceRiskClass() == null
                        ? null : assessment.getDeviceRiskClass().name(),
                assessment == null ? null : assessment.getRiskScore(),
                assessment == null ? null : assessment.getRiskClass().name(),
                suggested,
                recall == null ? 0 : recall.open(),
                recall == null ? 0 : recall.pending(),
                recall == null || recall.highestSeverity() == null ? null
                        : recall.highestSeverity().name(),
                e.getWarrantyStart(), e.getWarrantyProvider(),
                coverage.type(), coverage.state(), coverage.stateLabel(),
                coverage.end(), coverage.daysLeft(), coverage.vendor(),
                e.isLoaner(),
                loanerStateOf(e, loaner == null ? null : loaner.asLoaner()),
                loanerStateLabel(loanerStateOf(e,
                        loaner == null ? null : loaner.asLoaner())),
                loaner == null || loaner.asLoaner() == null ? null
                        : loaner.asLoaner().getBrokenEquipment().getCode(),
                loaner == null || loaner.asLoaner() == null
                        || loaner.asLoaner().getDepartmentLocation() == null
                        ? null
                        : loaner.asLoaner().getDepartmentLocation().getName(),
                loaner == null || loaner.asLoaner() == null ? null
                        : loaner.asLoaner().getExpectedReturnDate(),
                loanerOverdue(loaner == null ? null : loaner.asLoaner()),
                loaner == null || loaner.asBroken() == null ? null
                        : loaner.asBroken().getLoanerEquipment().getCode(),
                loaner == null || loaner.asBroken() == null ? null
                        : loaner.asBroken().getLoanerEquipment().getName(),
                loanerOverdue(loaner == null ? null : loaner.asBroken()),
                missing == null || missing.openCase() == null ? null
                        : missing.openCase().getId(),
                missing == null || missing.openCase() == null ? null
                        : missing.openCase().getState().name(),
                missing == null || missing.openCase() == null ? null
                        : missing.openCase().getState().label(),
                missing == null || missing.openCase() == null ? null
                        : missing.openCase().getSearchDeadline(),
                missing != null && missing.openCase() != null
                        && missing.openCase().getState()
                                == MissingCaseState.SEARCHING
                        && missing.openCase().getSearchDeadline()
                                .isBefore(LocalDate.now()),
                missing == null || missing.openCase() == null ? null
                        : Math.max(0, java.time.temporal.ChronoUnit.DAYS
                                .between(missing.openCase().getReportedAt()
                                                .toLocalDate(),
                                        LocalDate.now())),
                missing != null && missing.pendingDisposal()
        );
    }

    /**
     * کد خودکار: پیشوند دسته + شماره دنباله. اگر کد ساخته‌شده قبلاً به‌صورت
     * دستی ثبت شده باشد، شماره بعدی امتحان می‌شود تا کد همیشه یکتا بماند.
     */
    private String nextAutoCode(EquipmentCategory category) {
        for (int attempt = 0; attempt < 1000; attempt++) {
            long seq = ((Number) entityManager
                    .createNativeQuery("SELECT nextval('equipment_seq')")
                    .getSingleResult()).longValue();
            String code = category.getCode() + "-" + String.format("%04d", seq);
            if (!equipmentRepository.existsByCodeIgnoreCase(code)) {
                return code;
            }
        }
        throw new ConflictException("ساخت کد خودکار دستگاه ممکن نشد؛ کد را دستی وارد کنید");
    }

    private void validateDates(LocalDate purchaseDate, LocalDate warrantyEnd) {
        if (purchaseDate != null && purchaseDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("تاریخ خرید نمی‌تواند در آینده باشد");
        }
        if (purchaseDate != null && warrantyEnd != null && warrantyEnd.isBefore(purchaseDate)) {
            throw new IllegalArgumentException("تاریخ پایان گارانتی نمی‌تواند قبل از تاریخ خرید باشد");
        }
    }

    private EquipmentCategory findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new NotFoundException("دسته‌بندی انتخاب‌شده یافت نشد؛ دسته را دوباره انتخاب کنید"));
    }

    private Manufacturer findManufacturer(Long manufacturerId) {
        if (manufacturerId == null) {
            return null;
        }
        return manufacturerRepository.findById(manufacturerId)
                .orElseThrow(() -> new NotFoundException("سازنده انتخاب‌شده یافت نشد؛ سازنده را دوباره انتخاب کنید"));
    }

    private Location findLocation(Long locationId) {
        if (locationId == null) {
            return null;
        }
        return locationRepository.findById(locationId)
                .orElseThrow(() -> new NotFoundException("محل استقرار انتخاب‌شده یافت نشد؛ مکان را دوباره انتخاب کنید"));
    }

    private User findResponsibleUser(Long responsibleUserId) {
        if (responsibleUserId == null) {
            return null;
        }
        return userService.findOrThrow(responsibleUserId);
    }

    /** ثبت سابقه وضعیت با کاربر جاری (اگر وارد شده باشد) */
    private void recordStatusHistory(Equipment equipment, String note) {
        EquipmentStatusHistory history = new EquipmentStatusHistory();
        history.setEquipment(equipment);
        history.setStatus(equipment.getStatus());
        history.setNote(note);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()) {
            userService.findByUsername(authentication.getName()).ifPresent(history::setChangedBy);
        }
        statusHistoryRepository.save(history);
    }

    /** رشته خالی یا فقط فاصله یعنی «بدون مقدار»؛ تا چند دستگاه بدون سریال با هم تداخل نکنند */
    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
