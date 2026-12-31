package ir.negahdar.salamat.modules.missing.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatusHistory;
import ir.negahdar.salamat.modules.equipment.model.Location;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentStatusHistoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.LocationRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.loaner.repository.LoanerAssignmentRepository;
import ir.negahdar.salamat.modules.missing.model.DisposalReason;
import ir.negahdar.salamat.modules.missing.model.DisposalRecord;
import ir.negahdar.salamat.modules.missing.model.DisposalState;
import ir.negahdar.salamat.modules.missing.model.FoundCondition;
import ir.negahdar.salamat.modules.missing.model.MissingCase;
import ir.negahdar.salamat.modules.missing.model.MissingCaseHistory;
import ir.negahdar.salamat.modules.missing.model.MissingCaseState;
import ir.negahdar.salamat.modules.missing.model.SearchAttempt;
import ir.negahdar.salamat.modules.missing.model.SearchMethod;
import ir.negahdar.salamat.modules.missing.repository.DisposalRecordRepository;
import ir.negahdar.salamat.modules.missing.repository.MissingCaseHistoryRepository;
import ir.negahdar.salamat.modules.missing.repository.MissingCaseRepository;
import ir.negahdar.salamat.modules.missing.repository.SearchAttemptRepository;
import ir.negahdar.salamat.modules.missing.web.MissingDtos;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.service.ReminderServiceImpl;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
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
 * «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲).
 *
 * گزارش پیدا نشدن با آخرین محل و تاریخ آخرین مشاهده و گزارش‌دهنده
 * ثبت می‌شود، دستگاه «پیدا نشد» می‌شود و گردش جستجو با مسئول و
 * مهلت و ثبت هر تلاش شروع می‌شود. پیدا شدن با محل جدید و وضعیت
 * سلامت بسته می‌شود و فقط دستگاه سالم به سرویس برمی‌گردد. بعد از
 * مهلت جستجو و دست‌کم یک تلاش ثبت‌شده، سرپرست نت UTL
 * (Unable To Locate) را تأیید می‌کند. اسقاط و حذف از دارایی با
 * درخواست و دلیل و تأیید سرپرست/مدیر انجام می‌شود و سابقه دستگاه
 * پاک نمی‌شود. هشدار مهلت جستجو و UTL در اجرای روزانه یادآوری
 * موجود می‌رود (ReminderServiceImpl) و از اینجا هم دستی فرستاده
 * می‌شود؛ اعلان داخل برنامه و ایمیل/پیامک.
 */
@Service
@Transactional
public class MissingServiceImpl implements MissingService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");
    private static final Set<String> OPERATE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage",
            "work_order:execute");
    private static final Set<String> REPORT_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage",
            "work_order:execute", "repair_request:create");
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";
    private static final List<MissingCaseState> OPEN_STATES = List.of(
            MissingCaseState.SEARCHING, MissingCaseState.UTL);
    private static final int DEFAULT_SEARCH_DAYS = 7;

    private final MissingCaseRepository caseRepository;
    private final SearchAttemptRepository attemptRepository;
    private final MissingCaseHistoryRepository historyRepository;
    private final DisposalRecordRepository disposalRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentStatusHistoryRepository statusHistoryRepository;
    private final LocationRepository locationRepository;
    private final UserRepository userRepository;
    private final LoanerAssignmentRepository loanerAssignmentRepository;
    private final PmPlanRepository pmPlanRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final InAppNotificationService inAppNotificationService;
    private final ReminderService reminderService;

    public MissingServiceImpl(
            MissingCaseRepository caseRepository,
            SearchAttemptRepository attemptRepository,
            MissingCaseHistoryRepository historyRepository,
            DisposalRecordRepository disposalRepository,
            EquipmentRepository equipmentRepository,
            EquipmentStatusHistoryRepository statusHistoryRepository,
            LocationRepository locationRepository,
            UserRepository userRepository,
            LoanerAssignmentRepository loanerAssignmentRepository,
            PmPlanRepository pmPlanRepository,
            NotificationLogRepository notificationLogRepository,
            InAppNotificationService inAppNotificationService,
            ReminderService reminderService) {
        this.caseRepository = caseRepository;
        this.attemptRepository = attemptRepository;
        this.historyRepository = historyRepository;
        this.disposalRepository = disposalRepository;
        this.equipmentRepository = equipmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
        this.loanerAssignmentRepository = loanerAssignmentRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.reminderService = reminderService;
    }

    // ---------- خواندن ----------

    @Transactional(readOnly = true)
    @Override
    public MissingDtos.Options options() {
        List<MissingDtos.EquipmentOption> equipment = equipmentRepository
                .findAll().stream()
                .sorted(Comparator.comparing(Equipment::getCode))
                .map(e -> new MissingDtos.EquipmentOption(e.getId(),
                        e.getCode(), e.getName(), e.getModel(),
                        e.getSerialNo(), e.getStatus().name(),
                        e.getLocation() == null ? null
                                : e.getLocation().getName(),
                        e.getResponsibleUser() == null ? null
                                : e.getResponsibleUser().getFullName()))
                .toList();
        List<MissingDtos.LocationOption> locations = locationRepository
                .findAll().stream()
                .sorted(Comparator.comparing(Location::getId))
                .map(l -> new MissingDtos.LocationOption(l.getId(),
                        l.getName(),
                        l.getParent() == null ? null : l.getParent().getId(),
                        l.getType().name()))
                .toList();
        List<MissingDtos.UserOption> users = userRepository.findAll()
                .stream().filter(User::isActive)
                .sorted(Comparator.comparing(User::getFullName))
                .map(u -> new MissingDtos.UserOption(u.getId(),
                        u.getFullName(),
                        u.getRole() == null ? null : u.getRole().getName()))
                .toList();
        return new MissingDtos.Options(equipment, locations, users);
    }

    @Transactional(readOnly = true)
    @Override
    public List<MissingDtos.CaseItem> cases(String state, String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return caseRepository.findAllByOrderByReportedAtDescIdDesc()
                .stream().map(this::toCaseItem)
                .filter(item -> state == null || state.isBlank()
                        || item.state().equalsIgnoreCase(state.trim())
                        || ("OPEN".equalsIgnoreCase(state.trim())
                                && ("SEARCHING".equals(item.state())
                                        || "UTL".equals(item.state())))
                        || ("OVERDUE".equalsIgnoreCase(state.trim())
                                && item.overdue()))
                .filter(item -> q.isEmpty()
                        || item.equipmentCode().toLowerCase().contains(q)
                        || item.equipmentName().contains(query.trim())
                        || (item.model() != null
                                && item.model().toLowerCase().contains(q))
                        || (item.serialNo() != null
                                && item.serialNo().toLowerCase().contains(q))
                        || (item.lastKnownLocationName() != null
                                && item.lastKnownLocationName()
                                        .contains(query.trim()))
                        || (item.searchResponsibleName() != null
                                && item.searchResponsibleName()
                                        .contains(query.trim())))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public MissingDtos.CaseDetail caseDetail(Long caseId) {
        MissingCase missingCase = findCase(caseId);
        return new MissingDtos.CaseDetail(toCaseItem(missingCase),
                attemptRepository
                        .findByMissingCaseIdOrderByAttemptedAtAscIdAsc(caseId)
                        .stream().map(this::toAttemptItem).toList(),
                historyRepository
                        .findByMissingCaseIdOrderByCreatedAtAscIdAsc(caseId)
                        .stream().map(this::toHistoryItem).toList(),
                noticeLogs(caseId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<MissingDtos.DisposalItem> disposals(String state,
                                                    String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return disposalRepository.findAllByOrderByRequestedAtDescIdDesc()
                .stream().map(this::toDisposalItem)
                .filter(item -> state == null || state.isBlank()
                        || item.state().equalsIgnoreCase(state.trim()))
                .filter(item -> q.isEmpty()
                        || item.equipmentCode().toLowerCase().contains(q)
                        || item.equipmentName().contains(query.trim())
                        || (item.requestedByName() != null
                                && item.requestedByName()
                                        .contains(query.trim())))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public MissingDtos.EquipmentMissing forEquipment(Long equipmentId) {
        Equipment equipment = findEquipment(equipmentId);
        List<MissingDtos.CaseItem> cases = caseRepository
                .findByEquipmentIdOrderByReportedAtDescIdDesc(equipmentId)
                .stream().map(this::toCaseItem).toList();
        return new MissingDtos.EquipmentMissing(equipment.getId(),
                equipment.getStatus().name(),
                cases.stream()
                        .filter(c -> "SEARCHING".equals(c.state())
                                || "UTL".equals(c.state()))
                        .findFirst().orElse(null),
                cases,
                disposalRepository
                        .findByEquipmentIdOrderByRequestedAtDescIdDesc(
                                equipmentId)
                        .stream().map(this::toDisposalItem).toList());
    }

    // ---------- گزارش پیدا نشدن و جستجو ----------

    @Override
    public MissingDtos.CaseItem reportMissing(
            MissingDtos.ReportMissing dto) {
        requireReport();
        Equipment equipment = findEquipment(dto.equipmentId());
        if (equipment.getStatus() == EquipmentStatus.SCRAPPED) {
            throw new ConflictException("دستگاه " + equipment.getCode()
                    + " اسقاط شده و از دارایی حذف شده است؛ پیدا نشد برایش "
                    + "ثبت نمی‌شود.");
        }
        if (equipment.getStatus() == EquipmentStatus.MISSING
                || equipment.getStatus()
                        == EquipmentStatus.UNABLE_TO_LOCATE
                || caseRepository.existsByEquipmentIdAndStateIn(
                        equipment.getId(), OPEN_STATES)) {
            throw new ConflictException("برای دستگاه "
                    + equipment.getCode()
                    + " از قبل پرونده پیدا نشد باز هست؛ همان پرونده را "
                    + "در صفحه «دستگاه پیدا نشد و UTL» پیگیری کنید.");
        }
        if (loanerAssignmentRepository
                .existsByLoanerEquipmentIdAndReturnedAtIsNull(
                        equipment.getId())) {
            throw new ConflictException("دستگاه جایگزین "
                    + equipment.getCode()
                    + " الان با تحویل باز در بخش است؛ اول برگشتش را از "
                    + "صفحه جایگزین‌ها پیگیری کنید، بعد اگر پیدا نشد "
                    + "گزارشش را ثبت کنید.");
        }
        LocalDate today = LocalDate.now();
        LocalDate lastSeen = dto.lastSeenDate() == null ? today
                : dto.lastSeenDate();
        if (lastSeen.isAfter(today)) {
            throw new IllegalArgumentException(
                    "تاریخ آخرین مشاهده نمی‌تواند در آینده باشد.");
        }
        LocalDate deadline = dto.searchDeadline() == null
                ? today.plusDays(DEFAULT_SEARCH_DAYS) : dto.searchDeadline();
        if (deadline.isBefore(today)) {
            throw new IllegalArgumentException(
                    "مهلت جستجو نمی‌تواند در گذشته باشد.");
        }
        Location lastKnown = dto.lastKnownLocationId() == null
                ? equipment.getLocation()
                : findLocation(dto.lastKnownLocationId());
        User searchResponsible = dto.searchResponsibleUserId() == null
                ? (equipment.getResponsibleUser() != null
                        ? equipment.getResponsibleUser() : currentUser())
                : findUser(dto.searchResponsibleUserId(),
                        "مسئول جستجو یافت نشد؛ دوباره انتخاب کنید");

        MissingCase missingCase = new MissingCase();
        missingCase.setEquipment(equipment);
        missingCase.setState(MissingCaseState.SEARCHING);
        missingCase.setPreviousStatus(equipment.getStatus());
        missingCase.setLastKnownLocation(lastKnown);
        missingCase.setLastSeenDate(lastSeen);
        missingCase.setReportedBy(currentUser());
        missingCase.setReportedAt(LocalDateTime.now());
        missingCase.setDescription(dto.description().trim());
        missingCase.setSearchResponsible(searchResponsible);
        missingCase.setSearchDeadline(deadline);
        missingCase = caseRepository.save(missingCase);

        equipment.setStatus(EquipmentStatus.MISSING);
        equipmentRepository.save(equipment);
        recordStatusHistory(equipment, "گزارش پیدا نشد: آخرین محل "
                + locationName(lastKnown) + "، آخرین مشاهده "
                + JalaliDate.format(lastSeen) + "، مهلت جستجو "
                + JalaliDate.format(deadline) + ".");
        addHistory(missingCase, "REPORTED", "گزارش پیدا نشد ثبت شد؛ "
                + "آخرین محل " + locationName(lastKnown)
                + "، آخرین مشاهده " + JalaliDate.format(lastSeen)
                + "، مسئول جستجو "
                + userName(searchResponsible) + " و مهلت جستجو "
                + JalaliDate.format(deadline) + ". "
                + missingCase.getDescription());

        notifyCaseUsers(missingCase,
                "دستگاه پیدا نشد: " + equipment.getCode(),
                equipment.getName() + " (" + equipment.getCode()
                        + ") پیدا نشده است؛ آخرین محل مشاهده "
                        + locationName(lastKnown) + " در "
                        + JalaliDate.format(lastSeen)
                        + " و مهلت جستجو "
                        + JalaliDate.format(deadline) + " است. "
                        + missingCase.getDescription(),
                null, true);
        return toCaseItem(missingCase);
    }

    @Override
    public MissingDtos.CaseItem addAttempt(Long caseId,
                                           MissingDtos.AddAttempt dto) {
        requireOperate();
        MissingCase missingCase = findCase(caseId);
        if (!missingCase.getState().isOpen()) {
            throw new ConflictException("این پرونده بسته شده است و تلاش "
                    + "جستجوی تازه نمی‌گیرد.");
        }
        SearchMethod method = parseEnum(SearchMethod.class, dto.method(),
                "روش جستجو");
        Location searched = dto.searchedLocationId() == null ? null
                : findLocation(dto.searchedLocationId());
        String place = blankToNull(dto.searchedPlace());
        if (searched == null && place == null) {
            throw new IllegalArgumentException(
                    "محل جستجو را انتخاب یا بنویسید؛ کجا را گشتید؟");
        }
        SearchAttempt attempt = new SearchAttempt();
        attempt.setMissingCase(missingCase);
        attempt.setAttemptedBy(currentUser());
        attempt.setAttemptedAt(LocalDateTime.now());
        attempt.setMethod(method);
        attempt.setSearchedLocation(searched);
        attempt.setSearchedPlace(place);
        attempt.setResultNote(dto.resultNote().trim());
        attemptRepository.save(attempt);
        addHistory(missingCase, "ATTEMPT", "تلاش جستجو ("
                + method.label() + ") در "
                + (searched != null ? searched.getName() : place)
                + ": " + attempt.getResultNote());
        return toCaseItem(missingCase);
    }

    @Override
    public MissingDtos.CaseItem extendDeadline(
            Long caseId, MissingDtos.ExtendDeadline dto) {
        requireOperate();
        MissingCase missingCase = findCase(caseId);
        if (missingCase.getState() != MissingCaseState.SEARCHING) {
            throw new ConflictException(
                    "تمدید مهلت فقط برای پرونده در حال جستجو است.");
        }
        if (dto.searchDeadline().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "مهلت تازه جستجو نمی‌تواند در گذشته باشد.");
        }
        LocalDate previous = missingCase.getSearchDeadline();
        missingCase.setSearchDeadline(dto.searchDeadline());
        caseRepository.save(missingCase);
        addHistory(missingCase, "DEADLINE_EXTENDED", "مهلت جستجو از "
                + JalaliDate.format(previous) + " به "
                + JalaliDate.format(dto.searchDeadline()) + " تمدید شد"
                + (blankToNull(dto.note()) == null ? "."
                        : "؛ " + dto.note().trim()));
        notifyCaseUsers(missingCase,
                "تمدید مهلت جستجوی دستگاه پیدا‌نشده: "
                        + missingCase.getEquipment().getCode(),
                "مهلت جستجوی " + missingCase.getEquipment().getName()
                        + " (" + missingCase.getEquipment().getCode()
                        + ") از " + JalaliDate.format(previous) + " به "
                        + JalaliDate.format(dto.searchDeadline())
                        + " تمدید شد.",
                null, true);
        return toCaseItem(missingCase);
    }

    // ---------- پیدا شدن، UTL و بازگشایی ----------

    @Override
    public MissingDtos.CaseItem markFound(Long caseId,
                                          MissingDtos.MarkFound dto) {
        requireOperate();
        MissingCase missingCase = findCase(caseId);
        if (!missingCase.getState().isOpen()) {
            throw new ConflictException("این پرونده بسته شده است و پیدا "
                    + "شدن دوباره ندارد.");
        }
        Location foundLocation = findLocation(dto.foundLocationId());
        FoundCondition condition = parseEnum(FoundCondition.class,
                dto.foundCondition(), "وضعیت سلامت هنگام پیدا شدن");
        Equipment equipment = missingCase.getEquipment();

        missingCase.setState(MissingCaseState.FOUND);
        missingCase.setFoundAt(LocalDateTime.now());
        missingCase.setFoundBy(currentUser());
        missingCase.setFoundLocation(foundLocation);
        missingCase.setFoundCondition(condition);
        missingCase.setFoundNote(blankToNull(dto.foundNote()));
        caseRepository.save(missingCase);

        equipment.setLocation(foundLocation);
        equipment.setStatus(switch (condition) {
            case HEALTHY -> equipment.isLoaner()
                    ? EquipmentStatus.RESERVED : EquipmentStatus.ACTIVE;
            case NEEDS_CHECK, DAMAGED, FAULTY, MISSING_ACCESSORY ->
                    EquipmentStatus.IN_REPAIR;
        });
        equipmentRepository.save(equipment);
        recordStatusHistory(equipment, "پیدا شد در "
                + foundLocation.getName() + " با وضعیت سلامت «"
                + condition.label() + "»"
                + (condition == FoundCondition.HEALTHY
                        ? " و به سرویس برگشت."
                        : "؛ خارج از سرویس ماند تا بررسی/تعمیر تمام شود."));
        addHistory(missingCase, "FOUND", "دستگاه در "
                + foundLocation.getName() + " پیدا شد؛ وضعیت سلامت «"
                + condition.label() + "»"
                + (missingCase.getFoundNote() == null ? "."
                        : "؛ " + missingCase.getFoundNote()));

        // درخواست اسقاط معلق همین پرونده با پیدا شدن دستگاه بی‌موضوع
        // می‌شود و خودکار رد می‌شود تا دستگاه پیدا‌شده اسقاط نشود.
        for (DisposalRecord disposal : disposalRepository
                .findByEquipmentIdOrderByRequestedAtDescIdDesc(
                        equipment.getId())) {
            if (disposal.getState() == DisposalState.PENDING
                    && disposal.getMissingCase() != null
                    && disposal.getMissingCase().getId()
                            .equals(missingCase.getId())) {
                disposal.setState(DisposalState.REJECTED);
                disposal.setDecidedBy(currentUser());
                disposal.setDecidedAt(LocalDateTime.now());
                disposal.setDecisionNote(
                        "دستگاه پیدا شد؛ درخواست اسقاط خودکار رد شد.");
                disposalRepository.save(disposal);
            }
        }

        notifyCaseUsers(missingCase,
                "دستگاه پیدا شد: " + equipment.getCode(),
                equipment.getName() + " (" + equipment.getCode()
                        + ") در " + foundLocation.getName()
                        + " پیدا شد؛ وضعیت سلامت «" + condition.label()
                        + "»"
                        + (condition == FoundCondition.HEALTHY
                                ? " و به سرویس برگشت."
                                : " و خارج از سرویس ماند."),
                null, true);
        return toCaseItem(missingCase);
    }

    @Override
    public MissingDtos.CaseItem markUtl(Long caseId,
                                        MissingDtos.MarkUtl dto) {
        requireManage();
        MissingCase missingCase = findCase(caseId);
        if (missingCase.getState() != MissingCaseState.SEARCHING) {
            throw new ConflictException(
                    "UTL فقط برای پرونده در حال جستجو ثبت می‌شود.");
        }
        if (!LocalDate.now().isAfter(missingCase.getSearchDeadline())) {
            throw new ConflictException("مهلت جستجو تا "
                    + JalaliDate.format(missingCase.getSearchDeadline())
                    + " است و هنوز تمام نشده؛ UTL فقط بعد از مهلت "
                    + "جستجو با تأیید سرپرست ثبت می‌شود.");
        }
        long attempts = attemptRepository.countByMissingCaseId(caseId);
        if (attempts == 0) {
            throw new ConflictException("برای این پرونده هیچ تلاش "
                    + "جستجویی ثبت نشده است؛ اول دست‌کم یک تلاش جستجو "
                    + "ثبت کنید، بعد UTL را تأیید کنید.");
        }
        Equipment equipment = missingCase.getEquipment();
        missingCase.setState(MissingCaseState.UTL);
        missingCase.setUtlAt(LocalDateTime.now());
        missingCase.setUtlApprovedBy(currentUser());
        missingCase.setUtlNote(dto.note().trim());
        caseRepository.save(missingCase);

        equipment.setStatus(EquipmentStatus.UNABLE_TO_LOCATE);
        equipmentRepository.save(equipment);
        recordStatusHistory(equipment, "UTL (Unable To Locate) با "
                + "تأیید سرپرست بعد از مهلت جستجو و " + attempts
                + " تلاش ثبت‌شده؛ " + missingCase.getUtlNote());
        addHistory(missingCase, "UTL", "UTL با تأیید سرپرست ثبت شد؛ "
                + attempts + " تلاش جستجو انجام شده بود. "
                + missingCase.getUtlNote());

        notifyCaseUsers(missingCase,
                "UTL — دستگاه پیدا نشد: " + equipment.getCode(),
                ReminderServiceImpl.utlMessage(missingCase) + " "
                        + missingCase.getUtlNote(),
                null, true);
        return toCaseItem(missingCase);
    }

    @Override
    public MissingDtos.CaseItem reopenSearch(
            Long caseId, MissingDtos.ReopenSearch dto) {
        requireManage();
        MissingCase missingCase = findCase(caseId);
        if (missingCase.getState() != MissingCaseState.UTL) {
            throw new ConflictException(
                    "بازگشایی جستجو فقط برای پرونده UTL است.");
        }
        if (dto.searchDeadline().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "مهلت تازه جستجو نمی‌تواند در گذشته باشد.");
        }
        Equipment equipment = missingCase.getEquipment();
        missingCase.setState(MissingCaseState.SEARCHING);
        missingCase.setSearchDeadline(dto.searchDeadline());
        caseRepository.save(missingCase);
        equipment.setStatus(EquipmentStatus.MISSING);
        equipmentRepository.save(equipment);
        recordStatusHistory(equipment, "جستجو از وضعیت UTL بازگشایی "
                + "شد؛ مهلت تازه "
                + JalaliDate.format(dto.searchDeadline()) + ".");
        addHistory(missingCase, "REOPENED", "جستجو از UTL بازگشایی شد؛ "
                + "مهلت تازه "
                + JalaliDate.format(dto.searchDeadline())
                + (blankToNull(dto.note()) == null ? "."
                        : "؛ " + dto.note().trim()));
        notifyCaseUsers(missingCase,
                "بازگشایی جستجوی دستگاه پیدا‌نشده: "
                        + equipment.getCode(),
                "جستجوی " + equipment.getName() + " ("
                        + equipment.getCode()
                        + ") از وضعیت UTL بازگشایی شد؛ مهلت تازه "
                        + JalaliDate.format(dto.searchDeadline())
                        + " است.",
                null, true);
        return toCaseItem(missingCase);
    }

    @Override
    public MissingDtos.NotifyResult notifyCase(Long caseId) {
        requireManage();
        MissingCase missingCase = findCase(caseId);
        if (!missingCase.getState().isOpen()) {
            throw new ConflictException("این پرونده بسته شده است و "
                    + "هشدار پیدا نشد/UTL ندارد.");
        }
        boolean utl = missingCase.getState() == MissingCaseState.UTL;
        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(),
                missingCase.getSearchDeadline());
        String triggerKey = "MISSING-MANUAL-" + LocalDate.now();
        String title = utl
                ? "هشدار UTL — دستگاه پیدا نشد: "
                        + missingCase.getEquipment().getCode()
                : "هشدار مهلت جستجوی دستگاه پیدا‌نشده: "
                        + missingCase.getEquipment().getCode();
        String message = utl
                ? ReminderServiceImpl.utlMessage(missingCase)
                : ReminderServiceImpl.missingSearchMessage(missingCase,
                        daysLeft);
        Map<Long, User> recipients = caseRecipients(missingCase);
        int inApp = inAppNotificationService.notifyMissing(
                recipients.keySet(), title, message, missingCase.getId(),
                triggerKey);
        List<ReminderDtos.LogResponse> logs = reminderService
                .sendMissingNotice(missingCase, recipients.values(),
                        "هشدار دستگاه پیدا‌نشده و UTL — نگهدار سلامت",
                        message, triggerKey);
        List<MissingDtos.NoticeLog> noticeLogs = logs.stream()
                .map(log -> new MissingDtos.NoticeLog(log.id(),
                        log.triggerKey(), log.recipientName(),
                        log.destination(), log.channel(), log.status(),
                        log.message(),
                        log.createdAt() == null ? null
                                : LocalDateTime.parse(log.createdAt())))
                .toList();
        return new MissingDtos.NotifyResult(toCaseItem(missingCase),
                new MissingDtos.NoticeSummary(inApp, noticeLogs.size(),
                        noticeLogs));
    }

    // ---------- اسقاط و حذف از دارایی ----------

    @Override
    public MissingDtos.DisposalItem requestDisposal(
            MissingDtos.RequestDisposal dto) {
        requireOperate();
        Equipment equipment = findEquipment(dto.equipmentId());
        if (equipment.getStatus() == EquipmentStatus.SCRAPPED) {
            throw new ConflictException("دستگاه " + equipment.getCode()
                    + " از قبل اسقاط شده و از دارایی حذف شده است.");
        }
        if (equipment.getStatus() == EquipmentStatus.MISSING) {
            throw new ConflictException("دستگاه " + equipment.getCode()
                    + " هنوز در حال جستجو است؛ اسقاط دستگاه پیدا‌نشده "
                    + "فقط بعد از UTL ممکن است.");
        }
        if (disposalRepository.existsByEquipmentIdAndState(
                equipment.getId(), DisposalState.PENDING)) {
            throw new ConflictException("برای دستگاه "
                    + equipment.getCode()
                    + " از قبل درخواست اسقاط در انتظار تأیید هست.");
        }
        if (loanerAssignmentRepository
                .existsByLoanerEquipmentIdAndReturnedAtIsNull(
                        equipment.getId())) {
            throw new ConflictException("دستگاه جایگزین "
                    + equipment.getCode()
                    + " الان با تحویل باز در بخش است؛ اول برگشتش را "
                    + "ثبت کنید، بعد درخواست اسقاط بدهید.");
        }
        DisposalReason reason = parseEnum(DisposalReason.class,
                dto.reason(), "دلیل اسقاط");
        MissingCase openCase = caseRepository
                .findFirstByEquipmentIdAndStateInOrderByReportedAtDescIdDesc(
                        equipment.getId(), OPEN_STATES)
                .orElse(null);
        if (reason == DisposalReason.LOST_UTL
                && (openCase == null
                        || openCase.getState() != MissingCaseState.UTL)) {
            throw new ConflictException("دلیل «پیدا نشد — UTL» فقط "
                    + "برای دستگاهی است که پرونده‌اش UTL شده باشد.");
        }

        DisposalRecord disposal = new DisposalRecord();
        disposal.setEquipment(equipment);
        disposal.setMissingCase(openCase);
        disposal.setState(DisposalState.PENDING);
        disposal.setReason(reason);
        disposal.setReasonNote(dto.reasonNote().trim());
        disposal.setRequestedBy(currentUser());
        disposal.setRequestedAt(LocalDateTime.now());
        disposal = disposalRepository.save(disposal);

        Set<Long> notifyIds = new LinkedHashSet<>();
        addSupervisorIds(notifyIds);
        if (equipment.getResponsibleUser() != null) {
            notifyIds.add(equipment.getResponsibleUser().getId());
        }
        User actor = currentUser();
        if (actor != null) {
            notifyIds.remove(actor.getId());
        }
        String title = "درخواست اسقاط دستگاه: " + equipment.getCode();
        String message = "برای " + equipment.getName() + " ("
                + equipment.getCode() + ") درخواست اسقاط با دلیل «"
                + reason.label() + "» ثبت شد و در انتظار تأیید سرپرست "
                + "است. " + disposal.getReasonNote();
        if (openCase != null) {
            inAppNotificationService.notifyMissing(notifyIds, title,
                    message, openCase.getId(), null);
        } else {
            inAppNotificationService.notifyWarranty(notifyIds, title,
                    message, equipment.getId(), null);
        }
        return toDisposalItem(disposal);
    }

    @Override
    public MissingDtos.DisposalItem approveDisposal(
            Long disposalId, MissingDtos.DecideDisposal dto) {
        requireManage();
        DisposalRecord disposal = findDisposal(disposalId);
        requirePending(disposal);
        requireDecider(disposal);
        Equipment equipment = disposal.getEquipment();
        if (loanerAssignmentRepository
                .existsByLoanerEquipmentIdAndReturnedAtIsNull(
                        equipment.getId())) {
            throw new ConflictException("دستگاه جایگزین "
                    + equipment.getCode()
                    + " الان با تحویل باز در بخش است؛ اول برگشتش را "
                    + "ثبت کنید، بعد اسقاط را تأیید کنید.");
        }

        disposal.setState(DisposalState.APPROVED);
        disposal.setDecidedBy(currentUser());
        disposal.setDecidedAt(LocalDateTime.now());
        disposal.setDecisionNote(blankToNull(dto.note()));
        disposalRepository.save(disposal);

        equipment.setStatus(EquipmentStatus.SCRAPPED);
        equipment.setLoaner(false);
        equipment.setLoanerHomeLocation(null);
        equipmentRepository.save(equipment);
        // برنامه‌های PM دستگاه اسقاط‌شده غیرفعال می‌شوند تا یادآوری
        // سررسید برای دستگاه حذف‌شده از دارایی نرود؛ سابقه‌شان می‌ماند.
        for (PmPlan plan : pmPlanRepository.findAll()) {
            if (plan.getEquipment() != null
                    && equipment.getId().equals(plan.getEquipment().getId())
                    && plan.isActive()) {
                plan.setActive(false);
                pmPlanRepository.save(plan);
            }
        }
        recordStatusHistory(equipment, "اسقاط و حذف از دارایی با دلیل «"
                + disposal.getReason().label() + "» و تأیید "
                + userName(currentUser()) + "؛ سابقه دستگاه نگه داشته شد.");
        MissingCase missingCase = disposal.getMissingCase();
        if (missingCase != null && missingCase.getState().isOpen()) {
            missingCase.setState(MissingCaseState.SCRAPPED);
            caseRepository.save(missingCase);
            addHistory(missingCase, "SCRAPPED",
                    "دستگاه با تأیید درخواست اسقاط از دارایی حذف شد؛ "
                            + "دلیل «" + disposal.getReason().label()
                            + "». سابقه پرونده و دستگاه نگه داشته شد.");
        }

        Set<Long> notifyIds = new LinkedHashSet<>();
        if (disposal.getRequestedBy() != null) {
            notifyIds.add(disposal.getRequestedBy().getId());
        }
        if (equipment.getResponsibleUser() != null) {
            notifyIds.add(equipment.getResponsibleUser().getId());
        }
        addSupervisorIds(notifyIds);
        User actor = currentUser();
        if (actor != null) {
            notifyIds.remove(actor.getId());
        }
        String title = "اسقاط دستگاه تأیید شد: " + equipment.getCode();
        String message = equipment.getName() + " (" + equipment.getCode()
                + ") با دلیل «" + disposal.getReason().label()
                + "» اسقاط و از دارایی حذف شد؛ سابقه دستگاه در پرونده "
                + "آن نگه داشته شده است.";
        if (missingCase != null) {
            inAppNotificationService.notifyMissing(notifyIds, title,
                    message, missingCase.getId(), null);
        } else {
            inAppNotificationService.notifyWarranty(notifyIds, title,
                    message, equipment.getId(), null);
        }
        return toDisposalItem(disposal);
    }

    @Override
    public MissingDtos.DisposalItem rejectDisposal(
            Long disposalId, MissingDtos.DecideDisposal dto) {
        requireManage();
        DisposalRecord disposal = findDisposal(disposalId);
        requirePending(disposal);
        requireDecider(disposal);
        if (blankToNull(dto.note()) == null) {
            throw new IllegalArgumentException(
                    "دلیل رد درخواست اسقاط الزامی است.");
        }
        disposal.setState(DisposalState.REJECTED);
        disposal.setDecidedBy(currentUser());
        disposal.setDecidedAt(LocalDateTime.now());
        disposal.setDecisionNote(dto.note().trim());
        disposalRepository.save(disposal);

        Equipment equipment = disposal.getEquipment();
        Set<Long> notifyIds = new LinkedHashSet<>();
        if (disposal.getRequestedBy() != null) {
            notifyIds.add(disposal.getRequestedBy().getId());
        }
        User actor = currentUser();
        if (actor != null) {
            notifyIds.remove(actor.getId());
        }
        String title = "درخواست اسقاط رد شد: " + equipment.getCode();
        String message = "درخواست اسقاط " + equipment.getName() + " ("
                + equipment.getCode() + ") رد شد: "
                + disposal.getDecisionNote();
        if (disposal.getMissingCase() != null) {
            inAppNotificationService.notifyMissing(notifyIds, title,
                    message, disposal.getMissingCase().getId(), null);
        } else {
            inAppNotificationService.notifyWarranty(notifyIds, title,
                    message, equipment.getId(), null);
        }
        return toDisposalItem(disposal);
    }

    // ---------- گزارش و اکسل ----------

    @Transactional(readOnly = true)
    @Override
    public MissingDtos.Report report() {
        List<MissingDtos.CaseItem> all = cases(null, null);
        List<MissingDtos.CaseItem> open = all.stream()
                .filter(c -> "SEARCHING".equals(c.state())
                        || "UTL".equals(c.state()))
                .toList();
        List<MissingDtos.CaseItem> alert = open.stream()
                .filter(c -> c.overdue() || "UTL".equals(c.state()))
                .toList();
        return new MissingDtos.Report(
                all.stream().filter(c -> "SEARCHING".equals(c.state()))
                        .count(),
                open.stream().filter(MissingDtos.CaseItem::overdue).count(),
                open.stream()
                        .filter(c -> c.daysLeft() != null
                                && c.daysLeft() >= 0 && c.daysLeft() <= 1)
                        .count(),
                all.stream().filter(c -> "UTL".equals(c.state())).count(),
                all.stream().filter(c -> "FOUND".equals(c.state()))
                        .count(),
                all.stream().filter(c -> "SCRAPPED".equals(c.state()))
                        .count(),
                disposalRepository.countByState(DisposalState.PENDING),
                disposalRepository.countByState(DisposalState.APPROVED),
                disposalRepository.countByState(DisposalState.REJECTED),
                all.size(), alert, open);
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] reportExcel() {
        MissingDtos.Report report = report();
        List<MissingDtos.CaseItem> all = cases(null, null);
        List<MissingDtos.DisposalItem> disposals = disposals(null, null);
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = workbook.createSheet("خلاصه");
            summary.setRightToLeft(true);
            writeRow(summary, 0, header, "شاخص", "مقدار");
            int r = 1;
            r = writeRow(summary, r, null, "در حال جستجو",
                    report.searching());
            r = writeRow(summary, r, null, "جستجوی معوق (مهلت گذشته)",
                    report.overdueSearches());
            r = writeRow(summary, r, null, "مهلت جستجو امروز یا فردا",
                    report.dueInOneDay());
            r = writeRow(summary, r, null, "UTL — پیدا نشد",
                    report.utl());
            r = writeRow(summary, r, null, "پیدا‌شده", report.found());
            r = writeRow(summary, r, null, "اسقاط‌شده از مسیر پیدا نشد",
                    report.scrappedFromMissing());
            r = writeRow(summary, r, null, "درخواست اسقاط در انتظار تأیید",
                    report.pendingDisposals());
            r = writeRow(summary, r, null, "اسقاط تأییدشده",
                    report.approvedDisposals());
            r = writeRow(summary, r, null, "درخواست اسقاط ردشده",
                    report.rejectedDisposals());
            r = writeRow(summary, r, null, "کل پرونده‌های پیدا نشد",
                    report.totalCases());
            autoSize(summary, 2);

            Sheet alertSheet = workbook.createSheet("هشدارها");
            alertSheet.setRightToLeft(true);
            writeCaseHeader(alertSheet, header);
            r = 1;
            for (MissingDtos.CaseItem item : report.alertList()) {
                r = writeCaseRow(alertSheet, r, item);
            }
            autoSize(alertSheet, 13);

            Sheet openSheet = workbook.createSheet("پرونده‌های باز");
            openSheet.setRightToLeft(true);
            writeCaseHeader(openSheet, header);
            r = 1;
            for (MissingDtos.CaseItem item : report.openList()) {
                r = writeCaseRow(openSheet, r, item);
            }
            autoSize(openSheet, 13);

            Sheet allSheet = workbook.createSheet("همه پرونده‌ها");
            allSheet.setRightToLeft(true);
            writeCaseHeader(allSheet, header);
            r = 1;
            for (MissingDtos.CaseItem item : all) {
                r = writeCaseRow(allSheet, r, item);
            }
            autoSize(allSheet, 13);

            Sheet disposalSheet = workbook.createSheet("اسقاط‌ها");
            disposalSheet.setRightToLeft(true);
            writeRow(disposalSheet, 0, header, "کد دستگاه", "نام دستگاه",
                    "مدل", "سریال", "وضعیت درخواست", "دلیل اسقاط",
                    "شرح دلیل", "درخواست‌دهنده", "تاریخ درخواست",
                    "تصمیم‌گیرنده", "تاریخ تصمیم", "توضیح تصمیم");
            r = 1;
            for (MissingDtos.DisposalItem item : disposals) {
                r = writeRow(disposalSheet, r, null, item.equipmentCode(),
                        item.equipmentName(), nullToEmpty(item.model()),
                        nullToEmpty(item.serialNo()), item.stateLabel(),
                        item.reasonLabel(), nullToEmpty(item.reasonNote()),
                        nullToEmpty(item.requestedByName()),
                        JalaliDate.format(
                                item.requestedAt().toLocalDate()),
                        nullToEmpty(item.decidedByName()),
                        item.decidedAt() == null ? ""
                                : JalaliDate.format(
                                        item.decidedAt().toLocalDate()),
                        nullToEmpty(item.decisionNote()));
            }
            autoSize(disposalSheet, 12);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "ساخت فایل اکسل گزارش پیدا نشد و UTL ممکن نشد", ex);
        }
    }

    private void writeCaseHeader(Sheet sheet, CellStyle header) {
        writeRow(sheet, 0, header, "کد دستگاه", "نام دستگاه", "مدل",
                "سریال", "وضعیت پرونده", "آخرین محل مشاهده",
                "تاریخ آخرین مشاهده", "گزارش‌دهنده", "تاریخ گزارش",
                "مسئول جستجو", "مهلت جستجو", "روز مانده/معوق",
                "تلاش جستجو", "روز از گزارش", "محل پیدا شدن",
                "وضعیت سلامت پیدا شدن", "تأییدکننده UTL");
    }

    private int writeCaseRow(Sheet sheet, int rowIndex,
                             MissingDtos.CaseItem item) {
        return writeRow(sheet, rowIndex, null, item.equipmentCode(),
                item.equipmentName(), nullToEmpty(item.model()),
                nullToEmpty(item.serialNo()), item.stateLabel(),
                nullToEmpty(item.lastKnownLocationName()),
                item.lastSeenDate() == null ? ""
                        : JalaliDate.format(item.lastSeenDate()),
                nullToEmpty(item.reportedByName()),
                JalaliDate.format(item.reportedAt().toLocalDate()),
                nullToEmpty(item.searchResponsibleName()),
                JalaliDate.format(item.searchDeadline()),
                item.daysLeft() == null ? "" : item.daysLeft(),
                item.attemptCount(), item.daysMissing(),
                nullToEmpty(item.foundLocationName()),
                nullToEmpty(item.foundConditionLabel()),
                nullToEmpty(item.utlApprovedByName()));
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

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    // ---------- نگاشت و کمکی ----------

    private MissingDtos.CaseItem toCaseItem(MissingCase c) {
        Equipment e = c.getEquipment();
        boolean open = c.getState().isOpen();
        Long daysLeft = c.getState() == MissingCaseState.SEARCHING
                ? ChronoUnit.DAYS.between(LocalDate.now(),
                        c.getSearchDeadline())
                : null;
        long daysMissing = ChronoUnit.DAYS.between(
                c.getReportedAt().toLocalDate(),
                c.getFoundAt() != null ? c.getFoundAt().toLocalDate()
                        : LocalDate.now());
        return new MissingDtos.CaseItem(c.getId(), e.getId(), e.getCode(),
                e.getName(), e.getModel(), e.getSerialNo(),
                e.getCategory() == null ? null : e.getCategory().getName(),
                e.getStatus().name(), c.getState().name(),
                c.getState().label(),
                c.getPreviousStatus() == null ? null
                        : c.getPreviousStatus().name(),
                c.getLastKnownLocation() == null ? null
                        : c.getLastKnownLocation().getId(),
                locationName(c.getLastKnownLocation()), c.getLastSeenDate(),
                c.getReportedBy() == null ? null : c.getReportedBy().getId(),
                userName(c.getReportedBy()), c.getReportedAt(),
                c.getDescription(),
                c.getSearchResponsible() == null ? null
                        : c.getSearchResponsible().getId(),
                userName(c.getSearchResponsible()), c.getSearchDeadline(),
                daysLeft, daysLeft != null && daysLeft < 0,
                Math.max(0, daysMissing),
                attemptRepository.countByMissingCaseId(c.getId()),
                c.getFoundAt(), userName(c.getFoundBy()),
                locationName(c.getFoundLocation()),
                c.getFoundCondition() == null ? null
                        : c.getFoundCondition().name(),
                c.getFoundCondition() == null ? null
                        : c.getFoundCondition().label(),
                c.getFoundNote(), c.getUtlAt(),
                userName(c.getUtlApprovedBy()), c.getUtlNote(),
                e.getResponsibleUser() == null ? null
                        : e.getResponsibleUser().getFullName());
    }

    private MissingDtos.AttemptItem toAttemptItem(SearchAttempt a) {
        return new MissingDtos.AttemptItem(a.getId(),
                a.getMissingCase().getId(), userName(a.getAttemptedBy()),
                a.getAttemptedAt(), a.getMethod().name(),
                a.getMethod().label(),
                locationName(a.getSearchedLocation()),
                a.getSearchedPlace(), a.getResultNote());
    }

    private MissingDtos.HistoryItem toHistoryItem(MissingCaseHistory h) {
        String label = switch (h.getEventType()) {
            case "REPORTED" -> "گزارش پیدا نشد";
            case "ATTEMPT" -> "تلاش جستجو";
            case "DEADLINE_EXTENDED" -> "تمدید مهلت جستجو";
            case "FOUND" -> "پیدا شد";
            case "UTL" -> "UTL با تأیید سرپرست";
            case "REOPENED" -> "بازگشایی جستجو";
            case "SCRAPPED" -> "اسقاط و حذف از دارایی";
            default -> h.getEventType();
        };
        return new MissingDtos.HistoryItem(h.getId(), h.getEventType(),
                label, userName(h.getActor()), h.getNote(),
                h.getCreatedAt());
    }

    private MissingDtos.DisposalItem toDisposalItem(DisposalRecord d) {
        Equipment e = d.getEquipment();
        return new MissingDtos.DisposalItem(d.getId(), e.getId(),
                e.getCode(), e.getName(), e.getModel(), e.getSerialNo(),
                d.getMissingCase() == null ? null : d.getMissingCase().getId(),
                d.getState().name(), d.getState().label(),
                d.getReason().name(), d.getReason().label(),
                d.getReasonNote(),
                d.getRequestedBy() == null ? null
                        : d.getRequestedBy().getId(),
                userName(d.getRequestedBy()), d.getRequestedAt(),
                userName(d.getDecidedBy()), d.getDecidedAt(),
                d.getDecisionNote());
    }

    private List<MissingDtos.NoticeLog> noticeLogs(Long caseId) {
        return notificationLogRepository
                .findTop50ByMissingCaseIdOrderByCreatedAtDescIdDesc(caseId)
                .stream().map(this::toNoticeLog).toList();
    }

    private MissingDtos.NoticeLog toNoticeLog(NotificationLog log) {
        return new MissingDtos.NoticeLog(log.getId(), log.getTriggerKey(),
                log.getRecipientName(), log.getDestination(),
                log.getChannel().name(), log.getStatus().name(),
                log.getMessage(), log.getCreatedAt());
    }

    private Map<Long, User> caseRecipients(MissingCase missingCase) {
        Map<Long, User> recipients = new LinkedHashMap<>();
        if (missingCase.getSearchResponsible() != null
                && missingCase.getSearchResponsible().isActive()) {
            recipients.put(missingCase.getSearchResponsible().getId(),
                    missingCase.getSearchResponsible());
        }
        User responsible = missingCase.getEquipment().getResponsibleUser();
        if (responsible != null && responsible.isActive()) {
            recipients.putIfAbsent(responsible.getId(), responsible);
        }
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            recipients.putIfAbsent(supervisor.getId(), supervisor);
        }
        return recipients;
    }

    private void notifyCaseUsers(MissingCase missingCase, String title,
                                 String message, String triggerKey,
                                 boolean excludeActor) {
        Set<Long> ids = new LinkedHashSet<>(
                caseRecipients(missingCase).keySet());
        if (missingCase.getReportedBy() != null) {
            ids.add(missingCase.getReportedBy().getId());
        }
        if (excludeActor) {
            User actor = currentUser();
            if (actor != null) {
                ids.remove(actor.getId());
            }
        }
        inAppNotificationService.notifyMissing(ids, title, message,
                missingCase.getId(), triggerKey);
    }

    private void addHistory(MissingCase missingCase, String eventType,
                            String note) {
        MissingCaseHistory history = new MissingCaseHistory();
        history.setMissingCase(missingCase);
        history.setEventType(eventType);
        history.setActor(currentUser());
        history.setNote(note);
        history.setCreatedAt(LocalDateTime.now());
        historyRepository.save(history);
    }

    private void recordStatusHistory(Equipment equipment, String note) {
        EquipmentStatusHistory history = new EquipmentStatusHistory();
        history.setEquipment(equipment);
        history.setStatus(equipment.getStatus());
        history.setChangedBy(currentUser());
        history.setChangedAt(LocalDateTime.now());
        history.setNote(note);
        statusHistoryRepository.save(history);
    }

    private Equipment findEquipment(Long equipmentId) {
        return equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه یافت نشد: " + equipmentId));
    }

    private Location findLocation(Long locationId) {
        return locationRepository.findById(locationId)
                .orElseThrow(() -> new NotFoundException(
                        "مکان انتخاب‌شده یافت نشد؛ دوباره انتخاب کنید"));
    }

    private User findUser(Long userId, String message) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(message));
    }

    private MissingCase findCase(Long caseId) {
        return caseRepository.findById(caseId)
                .orElseThrow(() -> new NotFoundException(
                        "پرونده پیدا نشد یافت نشد: " + caseId));
    }

    private DisposalRecord findDisposal(Long disposalId) {
        return disposalRepository.findById(disposalId)
                .orElseThrow(() -> new NotFoundException(
                        "درخواست اسقاط یافت نشد: " + disposalId));
    }

    private void requirePending(DisposalRecord disposal) {
        if (disposal.getState() != DisposalState.PENDING) {
            throw new ConflictException("این درخواست اسقاط از قبل "
                    + "تعیین تکلیف شده است ("
                    + disposal.getState().label() + ").");
        }
    }

    /** تأیید/رد اسقاط با سرپرست است و درخواست خودش را تأیید نمی‌کند. */
    private void requireDecider(DisposalRecord disposal) {
        User actor = currentUser();
        if (actor != null && disposal.getRequestedBy() != null
                && actor.getId().equals(disposal.getRequestedBy().getId())
                && !hasAnyAuthority(Set.of(SecurityAuthorities.ADMIN))) {
            throw new ForbiddenException("درخواست اسقاط خودتان را "
                    + "نمی‌توانید تأیید یا رد کنید؛ سرپرست نت یا مدیر "
                    + "سیستم دیگری باید تصمیم بگیرد.");
        }
    }

    private static String locationName(Location location) {
        return location == null ? null : location.getName();
    }

    private static String userName(User user) {
        return user == null ? null : user.getFullName();
    }

    private void addSupervisorIds(Set<Long> ids) {
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            ids.add(supervisor.getId());
        }
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type,
                                                   String value,
                                                   String label) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    label + " نامعتبر است: " + value);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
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
            throw new ForbiddenException("تأیید UTL و اسقاط فقط برای "
                    + "سرپرست نت و مدیر سیستم است.");
        }
    }

    private void requireOperate() {
        if (!hasAnyAuthority(OPERATE_AUTHORITIES)) {
            throw new ForbiddenException("ثبت تلاش جستجو، پیدا شدن و "
                    + "درخواست اسقاط فقط برای سرپرست نت، مدیر سیستم و "
                    + "تکنسین است.");
        }
    }

    private void requireReport() {
        if (!hasAnyAuthority(REPORT_AUTHORITIES)) {
            throw new ForbiddenException("گزارش پیدا نشدن دستگاه برای "
                    + "سرپرست نت، مدیر سیستم، تکنسین و درخواست‌کننده "
                    + "بخش است.");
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
