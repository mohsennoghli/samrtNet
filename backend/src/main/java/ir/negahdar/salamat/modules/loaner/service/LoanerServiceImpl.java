package ir.negahdar.salamat.modules.loaner.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.Location;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.LocationRepository;
import ir.negahdar.salamat.modules.equipment.service.EquipmentServiceImpl;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.loaner.model.EquipmentTransfer;
import ir.negahdar.salamat.modules.loaner.model.LoanerAssignment;
import ir.negahdar.salamat.modules.loaner.model.LoanerReturnCondition;
import ir.negahdar.salamat.modules.loaner.model.TransferReason;
import ir.negahdar.salamat.modules.loaner.repository.EquipmentTransferRepository;
import ir.negahdar.salamat.modules.loaner.repository.LoanerAssignmentRepository;
import ir.negahdar.salamat.modules.loaner.web.LoanerDtos;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.service.ReminderServiceImpl;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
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
 * دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها با سابقه (گام ۱۱).
 *
 * دستگاه استخر روی خود دستگاه علامت می‌خورد و محل استقرار اصلی‌اش
 * (واحد مهندسی پزشکی) نگه داشته می‌شود؛ وضعیت موجود/در استفاده/
 * خارج از سرویس از تحویل باز و وضعیت دستگاه خوانده می‌شود. تحویل به
 * بخش هنگام تعمیر دستگاه اصلی با تاریخ برگشت مورد انتظار،
 * تحویل‌گیرنده و امضای دستی ثبت می‌شود، محل دستگاه جایگزین بخش
 * می‌شود و سطر جابه‌جایی خودکار ساخته می‌شود؛ برگشت با وضعیت سلامت
 * و امضا بسته می‌شود و دستگاه سالم به استخر و آسیب‌دیده/خراب به
 * تعمیر می‌رود. جابه‌جایی دستی هر دستگاه مبدأ، مقصد، دلیل و مسئول
 * دارد و در پرونده دستگاه می‌ماند. هشدار برگشت‌نشده و معوق در
 * اجرای روزانه یادآوری موجود می‌رود (ReminderServiceImpl) و از
 * اینجا هم دستی فرستاده می‌شود؛ اعلان داخل برنامه و ایمیل/پیامک.
 * ثبت و حذف استخر فقط سرپرست نت و مدیر سیستم است؛ تحویل، برگشت و
 * جابه‌جایی را تکنسین هم انجام می‌دهد.
 */
@Service
@Transactional
public class LoanerServiceImpl implements LoanerService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");
    private static final Set<String> OPERATE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage",
            "work_order:execute");
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";
    private static final int MAX_SIGNATURE_BYTES = 512 * 1024;

    private final LoanerAssignmentRepository assignmentRepository;
    private final EquipmentTransferRepository transferRepository;
    private final EquipmentRepository equipmentRepository;
    private final LocationRepository locationRepository;
    private final UserRepository userRepository;
    private final WorkOrderRepository workOrderRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final InAppNotificationService inAppNotificationService;
    private final ReminderService reminderService;

    public LoanerServiceImpl(
            LoanerAssignmentRepository assignmentRepository,
            EquipmentTransferRepository transferRepository,
            EquipmentRepository equipmentRepository,
            LocationRepository locationRepository,
            UserRepository userRepository,
            WorkOrderRepository workOrderRepository,
            NotificationLogRepository notificationLogRepository,
            InAppNotificationService inAppNotificationService,
            ReminderService reminderService) {
        this.assignmentRepository = assignmentRepository;
        this.transferRepository = transferRepository;
        this.equipmentRepository = equipmentRepository;
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
        this.workOrderRepository = workOrderRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.reminderService = reminderService;
    }

    // ---------- خواندن ----------

    @Transactional(readOnly = true)
    @Override
    public LoanerDtos.Options options() {
        Map<Long, LoanerAssignment> openByLoaner = openByLoaner();
        List<LoanerDtos.EquipmentOption> equipment = equipmentRepository
                .findAll().stream()
                .sorted(Comparator.comparing(Equipment::getCode))
                .map(e -> new LoanerDtos.EquipmentOption(e.getId(),
                        e.getCode(), e.getName(), e.getModel(),
                        e.getSerialNo(), e.getStatus().name(),
                        e.getLocation() == null ? null
                                : e.getLocation().getName(),
                        e.isLoaner(),
                        EquipmentServiceImpl.loanerStateOf(e,
                                openByLoaner.get(e.getId()))))
                .toList();
        List<LoanerDtos.LocationOption> locations = locationRepository
                .findAll().stream()
                .sorted(Comparator.comparing(Location::getId))
                .map(l -> new LoanerDtos.LocationOption(l.getId(), l.getName(),
                        l.getParent() == null ? null : l.getParent().getId(),
                        l.getType().name()))
                .toList();
        List<LoanerDtos.UserOption> users = userRepository.findAll().stream()
                .filter(User::isActive)
                .sorted(Comparator.comparing(User::getFullName))
                .map(u -> new LoanerDtos.UserOption(u.getId(), u.getFullName(),
                        u.getRole() == null ? null : u.getRole().getName()))
                .toList();
        List<LoanerDtos.WorkOrderOption> workOrders = workOrderRepository
                .findAll().stream()
                .filter(w -> w.getStatus() != WorkOrderStatus.CLOSED)
                .sorted(Comparator.comparing(WorkOrder::getId).reversed())
                .map(w -> new LoanerDtos.WorkOrderOption(w.getId(),
                        w.getWoNo(), w.getEquipment().getId(),
                        w.getEquipment().getCode(),
                        w.getEquipment().getName(), w.getStatus().name()))
                .toList();
        return new LoanerDtos.Options(equipment, locations, users, workOrders);
    }

    @Transactional(readOnly = true)
    @Override
    public List<LoanerDtos.PoolItem> pool(String state, String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return poolItems().stream()
                .filter(item -> state == null || state.isBlank()
                        || item.state().equalsIgnoreCase(state.trim()))
                .filter(item -> q.isEmpty()
                        || item.equipmentCode().toLowerCase().contains(q)
                        || item.equipmentName().toLowerCase().contains(q)
                        || (item.model() != null
                                && item.model().toLowerCase().contains(q))
                        || (item.departmentName() != null
                                && item.departmentName().contains(query.trim())))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public List<LoanerDtos.AssignmentItem> assignments(String state,
                                                       String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return assignmentRepository.findAllByOrderByAssignedAtDescIdDesc()
                .stream().map(this::toAssignmentItem)
                .filter(item -> state == null || state.isBlank()
                        || item.state().equalsIgnoreCase(state.trim())
                        || ("OPEN".equalsIgnoreCase(state.trim())
                                && !"RETURNED".equals(item.state())))
                .filter(item -> q.isEmpty()
                        || item.loanerEquipmentCode().toLowerCase().contains(q)
                        || item.brokenEquipmentCode().toLowerCase().contains(q)
                        || item.loanerEquipmentName().contains(query.trim())
                        || item.brokenEquipmentName().contains(query.trim())
                        || (item.departmentName() != null
                                && item.departmentName().contains(query.trim()))
                        || (item.receiverName() != null
                                && item.receiverName().contains(query.trim())))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public LoanerDtos.AssignmentDetail assignment(Long assignmentId) {
        LoanerAssignment assignment = findAssignment(assignmentId);
        return new LoanerDtos.AssignmentDetail(toAssignmentItem(assignment),
                noticeLogs(assignmentId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<LoanerDtos.TransferItem> transfers(String reason,
                                                   String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return transferRepository.findAllByOrderByTransferredAtDescIdDesc()
                .stream().map(this::toTransferItem)
                .filter(item -> reason == null || reason.isBlank()
                        || item.reason().equalsIgnoreCase(reason.trim()))
                .filter(item -> q.isEmpty()
                        || item.equipmentCode().toLowerCase().contains(q)
                        || item.equipmentName().contains(query.trim())
                        || (item.fromLocationName() != null
                                && item.fromLocationName().contains(query.trim()))
                        || item.toLocationName().contains(query.trim())
                        || (item.responsibleUserName() != null
                                && item.responsibleUserName()
                                        .contains(query.trim())))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public LoanerDtos.EquipmentLoaner forEquipment(Long equipmentId) {
        Equipment equipment = findEquipment(equipmentId);
        List<LoanerDtos.AssignmentItem> asLoaner = assignmentRepository
                .findByLoanerEquipmentIdOrderByAssignedAtDescIdDesc(equipmentId)
                .stream().map(this::toAssignmentItem).toList();
        List<LoanerDtos.AssignmentItem> asBroken = assignmentRepository
                .findByBrokenEquipmentIdOrderByAssignedAtDescIdDesc(equipmentId)
                .stream().map(this::toAssignmentItem).toList();
        LoanerAssignment open = assignmentRepository
                .findFirstByLoanerEquipmentIdAndReturnedAtIsNullOrderByAssignedAtDescIdDesc(
                        equipmentId)
                .orElse(null);
        String state = EquipmentServiceImpl.loanerStateOf(equipment, open);
        return new LoanerDtos.EquipmentLoaner(equipment.getId(),
                equipment.isLoaner(), state,
                EquipmentServiceImpl.loanerStateLabel(state),
                equipment.getLoanerHomeLocation() == null ? null
                        : equipment.getLoanerHomeLocation().getName(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getName(),
                asLoaner.stream()
                        .filter(a -> !"RETURNED".equals(a.state()))
                        .findFirst().orElse(null),
                asBroken.stream()
                        .filter(a -> !"RETURNED".equals(a.state()))
                        .findFirst().orElse(null),
                asLoaner, asBroken,
                transferRepository
                        .findByEquipmentIdOrderByTransferredAtDescIdDesc(
                                equipmentId)
                        .stream().map(this::toTransferItem).toList());
    }

    // ---------- استخر جایگزین ----------

    @Override
    public LoanerDtos.PoolItem registerLoaner(LoanerDtos.RegisterLoaner dto) {
        requireManage();
        Equipment equipment = findEquipment(dto.equipmentId());
        Location home = findLocation(dto.homeLocationId());
        if (equipment.isLoaner()) {
            throw new ConflictException("دستگاه " + equipment.getCode()
                    + " از قبل در استخر جایگزین ثبت شده است.");
        }
        if (equipment.getStatus() == EquipmentStatus.SCRAPPED
                || equipment.getStatus() == EquipmentStatus.MISSING
                || equipment.getStatus()
                        == EquipmentStatus.UNABLE_TO_LOCATE) {
            throw new ConflictException("دستگاه «"
                    + equipment.getStatus().label()
                    + "» نمی‌تواند دستگاه جایگزین باشد.");
        }
        Location from = equipment.getLocation();
        equipment.setLoaner(true);
        equipment.setLoanerHomeLocation(home);
        equipment.setLocation(home);
        if (equipment.getStatus() == EquipmentStatus.ACTIVE) {
            equipment.setStatus(EquipmentStatus.RESERVED);
        }
        equipmentRepository.save(equipment);
        if (from == null || !from.getId().equals(home.getId())) {
            addTransfer(equipment, from, home, TransferReason.RELOCATION,
                    "ثبت در استخر دستگاه جایگزین؛ محل استقرار اصلی "
                            + home.getName() + " شد.",
                    currentUser(), null, null);
        }
        return poolItem(equipment);
    }

    @Override
    public LoanerDtos.PoolItem removeFromPool(Long equipmentId) {
        requireManage();
        Equipment equipment = findEquipment(equipmentId);
        if (!equipment.isLoaner()) {
            throw new ConflictException("دستگاه " + equipment.getCode()
                    + " در استخر جایگزین نیست.");
        }
        if (assignmentRepository
                .existsByLoanerEquipmentIdAndReturnedAtIsNull(equipmentId)) {
            throw new ConflictException("دستگاه جایگزین "
                    + equipment.getCode() + " الان در بخش است و تحویلش باز "
                    + "است؛ اول برگشتش را ثبت کنید، بعد از استخر خارجش کنید.");
        }
        equipment.setLoaner(false);
        equipment.setLoanerHomeLocation(null);
        if (equipment.getStatus() == EquipmentStatus.RESERVED) {
            equipment.setStatus(EquipmentStatus.ACTIVE);
        }
        equipmentRepository.save(equipment);
        return poolItem(equipment);
    }

    // ---------- تحویل و برگشت جایگزین ----------

    @Override
    public LoanerDtos.AssignmentItem deliver(LoanerDtos.Deliver dto) {
        requireOperate();
        Equipment broken = findEquipment(dto.brokenEquipmentId());
        Equipment loaner = findEquipment(dto.loanerEquipmentId());
        Location department = findLocation(dto.departmentLocationId());
        if (broken.getId().equals(loaner.getId())) {
            throw new IllegalArgumentException(
                    "دستگاه اصلی و دستگاه جایگزین نمی‌توانند یکی باشند.");
        }
        if (!loaner.isLoaner()) {
            throw new ConflictException("دستگاه " + loaner.getCode()
                    + " در استخر جایگزین ثبت نشده است؛ اول در همین صفحه "
                    + "به‌عنوان دستگاه جایگزین ثبتش کنید.");
        }
        LoanerAssignment openLoaner = assignmentRepository
                .findFirstByLoanerEquipmentIdAndReturnedAtIsNullOrderByAssignedAtDescIdDesc(
                        loaner.getId())
                .orElse(null);
        if (openLoaner != null) {
            throw new ConflictException("دستگاه جایگزین " + loaner.getCode()
                    + " الان در "
                    + locationName(openLoaner.getDepartmentLocation())
                    + " در استفاده است و برگشتش ثبت نشده؛ جایگزین موجود "
                    + "دیگری انتخاب کنید.");
        }
        if (loaner.getStatus() == EquipmentStatus.IN_REPAIR
                || loaner.getStatus() == EquipmentStatus.STOPPED
                || loaner.getStatus() == EquipmentStatus.SCRAPPED
                || loaner.getStatus() == EquipmentStatus.MISSING
                || loaner.getStatus()
                        == EquipmentStatus.UNABLE_TO_LOCATE) {
            throw new ConflictException("دستگاه جایگزین " + loaner.getCode()
                    + " خارج از سرویس است و قابل تحویل به بخش نیست.");
        }
        if (broken.getStatus() == EquipmentStatus.SCRAPPED) {
            throw new ConflictException("دستگاه اصلی " + broken.getCode()
                    + " اسقاط شده است و جایگزین نمی‌گیرد.");
        }
        if (broken.getStatus() == EquipmentStatus.MISSING
                || broken.getStatus()
                        == EquipmentStatus.UNABLE_TO_LOCATE) {
            throw new ConflictException("دستگاه اصلی " + broken.getCode()
                    + " پیدا نشده است؛ جایگزین برای دستگاه پیدا‌نشده "
                    + "تحویل نمی‌شود.");
        }
        LoanerAssignment openBroken = assignmentRepository
                .findFirstByBrokenEquipmentIdAndReturnedAtIsNullOrderByAssignedAtDescIdDesc(
                        broken.getId())
                .orElse(null);
        if (openBroken != null) {
            throw new ConflictException("برای دستگاه " + broken.getCode()
                    + " از قبل جایگزین "
                    + openBroken.getLoanerEquipment().getCode()
                    + " در بخش است؛ اول برگشت آن را ثبت کنید.");
        }
        if (dto.expectedReturnDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "تاریخ برگشت مورد انتظار نمی‌تواند در گذشته باشد.");
        }
        WorkOrder workOrder = null;
        if (dto.workOrderId() != null) {
            workOrder = workOrderRepository.findById(dto.workOrderId())
                    .orElseThrow(() -> new NotFoundException(
                            "دستور کار انتخاب‌شده یافت نشد؛ دوباره انتخاب کنید"));
            if (!workOrder.getEquipment().getId().equals(broken.getId())) {
                throw new IllegalArgumentException("دستور کار "
                        + workOrder.getWoNo() + " برای دستگاه "
                        + workOrder.getEquipment().getCode()
                        + " است، نه دستگاه اصلی انتخاب‌شده.");
            }
        }
        User receiverUser = dto.receiverUserId() == null ? null
                : userRepository.findById(dto.receiverUserId())
                        .orElseThrow(() -> new NotFoundException(
                                "کاربر تحویل‌گیرنده یافت نشد؛ دوباره انتخاب کنید"));
        String signature = validateSignature(dto.receiverSignature(),
                "امضای دستی تحویل‌گیرنده بخش الزامی است؛ روی کادر امضا "
                        + "با انگشت یا ماوس امضا کنید");

        LoanerAssignment assignment = new LoanerAssignment();
        assignment.setBrokenEquipment(broken);
        assignment.setLoanerEquipment(loaner);
        assignment.setWorkOrder(workOrder);
        assignment.setAssignedAt(LocalDateTime.now());
        assignment.setDepartmentLocation(department);
        assignment.setExpectedReturnDate(dto.expectedReturnDate());
        assignment.setDeliveredBy(currentUser());
        assignment.setReceiverUser(receiverUser);
        assignment.setReceiverName(dto.receiverName().trim());
        assignment.setReceiverSignature(signature);
        assignment.setHandoverNote(blankToNull(dto.handoverNote()));
        assignment = assignmentRepository.save(assignment);

        Location from = loaner.getLocation();
        loaner.setLocation(department);
        loaner.setStatus(EquipmentStatus.ACTIVE);
        equipmentRepository.save(loaner);
        addTransfer(loaner, from, department,
                TransferReason.LOANER_DELIVERY,
                "تحویل جایگزین به " + department.getName()
                        + " هنگام تعمیر " + broken.getName() + " ("
                        + broken.getCode() + ")"
                        + (workOrder == null ? "."
                                : "، دستور کار " + workOrder.getWoNo() + "."),
                currentUser(), assignment.getReceiverName(), assignment);

        Set<Long> notifyIds = new LinkedHashSet<>();
        if (receiverUser != null) {
            notifyIds.add(receiverUser.getId());
        }
        if (broken.getResponsibleUser() != null) {
            notifyIds.add(broken.getResponsibleUser().getId());
        }
        addSupervisorIds(notifyIds);
        User actor = currentUser();
        if (actor != null) {
            notifyIds.remove(actor.getId());
        }
        inAppNotificationService.notifyLoaner(notifyIds,
                "دستگاه جایگزین تحویل بخش شد: " + loaner.getCode(),
                loaner.getName() + " (" + loaner.getCode() + ") جایگزین "
                        + broken.getName() + " (" + broken.getCode()
                        + ") به " + department.getName() + " تحویل شد؛ "
                        + "تحویل‌گیرنده " + assignment.getReceiverName()
                        + " و برگشت مورد انتظار "
                        + JalaliDate.format(dto.expectedReturnDate()) + " است.",
                assignment.getId(), null);
        return toAssignmentItem(assignment);
    }

    @Override
    public LoanerDtos.AssignmentItem returnLoaner(Long assignmentId,
                                                  LoanerDtos.ReturnLoaner dto) {
        requireOperate();
        LoanerAssignment assignment = findAssignment(assignmentId);
        if (!assignment.isOpen()) {
            throw new ConflictException("برگشت این دستگاه جایگزین از قبل "
                    + "ثبت شده است.");
        }
        LoanerReturnCondition condition = parseReturnCondition(
                dto.returnCondition());
        String signature = validateSignature(dto.returnSignature(),
                "امضای دستی تحویل‌گیرنده برگشت الزامی است؛ روی کادر امضا "
                        + "با انگشت یا ماوس امضا کنید");
        assignment.setReturnedAt(LocalDateTime.now());
        assignment.setReturnedBy(currentUser());
        assignment.setReturnReceiverName(dto.returnReceiverName().trim());
        assignment.setReturnSignature(signature);
        assignment.setReturnCondition(condition);
        assignment.setReturnNote(blankToNull(dto.returnNote()));
        assignmentRepository.save(assignment);

        Equipment loaner = assignment.getLoanerEquipment();
        Location from = loaner.getLocation();
        Location home = loaner.getLoanerHomeLocation();
        if (home != null) {
            loaner.setLocation(home);
        }
        loaner.setStatus(switch (condition) {
            case HEALTHY, NEEDS_CLEANING, MISSING_ACCESSORY ->
                    EquipmentStatus.RESERVED;
            case DAMAGED, FAULTY -> EquipmentStatus.IN_REPAIR;
        });
        equipmentRepository.save(loaner);
        addTransfer(loaner, from, home == null ? from : home,
                TransferReason.LOANER_RETURN,
                "برگشت جایگزین از "
                        + locationName(assignment.getDepartmentLocation())
                        + " با وضعیت «" + condition.label() + "»"
                        + (assignment.getReturnNote() == null ? "."
                                : "؛ " + assignment.getReturnNote()),
                currentUser(), assignment.getReturnReceiverName(),
                assignment);

        Set<Long> notifyIds = new LinkedHashSet<>();
        if (assignment.getReceiverUser() != null) {
            notifyIds.add(assignment.getReceiverUser().getId());
        }
        addSupervisorIds(notifyIds);
        User actor = currentUser();
        if (actor != null) {
            notifyIds.remove(actor.getId());
        }
        inAppNotificationService.notifyLoaner(notifyIds,
                "دستگاه جایگزین برگشت: " + loaner.getCode(),
                loaner.getName() + " (" + loaner.getCode() + ") از "
                        + locationName(assignment.getDepartmentLocation())
                        + " برگشت و وضعیت سلامت آن «" + condition.label()
                        + "» ثبت شد.",
                assignment.getId(), null);
        return toAssignmentItem(assignment);
    }

    @Override
    public LoanerDtos.AssignmentItem extendReturn(Long assignmentId,
                                                  LoanerDtos.ExtendReturn dto) {
        requireOperate();
        LoanerAssignment assignment = findAssignment(assignmentId);
        if (!assignment.isOpen()) {
            throw new ConflictException("این تحویل جایگزین برگشته است و "
                    + "تمدید برگشت ندارد.");
        }
        if (dto.expectedReturnDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "تاریخ برگشت تازه نمی‌تواند در گذشته باشد.");
        }
        LocalDate previous = assignment.getExpectedReturnDate();
        assignment.setExpectedReturnDate(dto.expectedReturnDate());
        String note = blankToNull(dto.note());
        if (note != null) {
            assignment.setHandoverNote(assignment.getHandoverNote() == null
                    ? note : assignment.getHandoverNote() + " | تمدید برگشت: "
                            + note);
        }
        assignmentRepository.save(assignment);

        Set<Long> notifyIds = new LinkedHashSet<>();
        if (assignment.getReceiverUser() != null) {
            notifyIds.add(assignment.getReceiverUser().getId());
        }
        addSupervisorIds(notifyIds);
        User actor = currentUser();
        if (actor != null) {
            notifyIds.remove(actor.getId());
        }
        inAppNotificationService.notifyLoaner(notifyIds,
                "تمدید برگشت دستگاه جایگزین: "
                        + assignment.getLoanerEquipment().getCode(),
                "برگشت مورد انتظار "
                        + assignment.getLoanerEquipment().getName() + " ("
                        + assignment.getLoanerEquipment().getCode() + ") از "
                        + (previous == null ? "—"
                                : JalaliDate.format(previous))
                        + " به " + JalaliDate.format(dto.expectedReturnDate())
                        + " تمدید شد.",
                assignment.getId(), null);
        return toAssignmentItem(assignment);
    }

    @Override
    public LoanerDtos.NotifyResult notifyReturn(Long assignmentId) {
        requireManage();
        LoanerAssignment assignment = findAssignment(assignmentId);
        if (!assignment.isOpen()) {
            throw new ConflictException("این دستگاه جایگزین برگشته است و "
                    + "هشدار برگشت ندارد.");
        }
        if (assignment.getExpectedReturnDate() == null) {
            throw new ConflictException("برای این تحویل تاریخ برگشت مورد "
                    + "انتظار ثبت نشده است؛ اول تمدید برگشت بزنید و تاریخ "
                    + "برگشت را مشخص کنید.");
        }
        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(),
                assignment.getExpectedReturnDate());
        String triggerKey = "LOANER-MANUAL-" + LocalDate.now();
        Map<Long, User> recipients = new LinkedHashMap<>();
        if (assignment.getReceiverUser() != null
                && assignment.getReceiverUser().isActive()) {
            recipients.put(assignment.getReceiverUser().getId(),
                    assignment.getReceiverUser());
        }
        User brokenResponsible = assignment.getBrokenEquipment()
                .getResponsibleUser();
        if (brokenResponsible != null && brokenResponsible.isActive()) {
            recipients.putIfAbsent(brokenResponsible.getId(),
                    brokenResponsible);
        }
        User loanerResponsible = assignment.getLoanerEquipment()
                .getResponsibleUser();
        if (loanerResponsible != null && loanerResponsible.isActive()) {
            recipients.putIfAbsent(loanerResponsible.getId(),
                    loanerResponsible);
        }
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            recipients.putIfAbsent(supervisor.getId(), supervisor);
        }
        String title = "هشدار برگشت دستگاه جایگزین: "
                + assignment.getLoanerEquipment().getCode();
        String message = ReminderServiceImpl.loanerReturnMessage(
                assignment, daysLeft);
        int inApp = inAppNotificationService.notifyLoaner(recipients.keySet(),
                title, message, assignment.getId(), triggerKey);
        List<ReminderDtos.LogResponse> logs = reminderService
                .sendLoanerNotice(assignment, recipients.values(),
                        "هشدار برگشت دستگاه جایگزین — نگهدار سلامت",
                        message, triggerKey);
        List<LoanerDtos.NoticeLog> noticeLogs = logs.stream()
                .map(log -> new LoanerDtos.NoticeLog(log.id(),
                        log.triggerKey(), log.recipientName(),
                        log.destination(), log.channel(), log.status(),
                        log.message(),
                        log.createdAt() == null ? null
                                : LocalDateTime.parse(log.createdAt())))
                .toList();
        return new LoanerDtos.NotifyResult(toAssignmentItem(assignment),
                new LoanerDtos.NoticeSummary(inApp, noticeLogs.size(),
                        noticeLogs));
    }

    // ---------- جابه‌جایی بین بخش‌ها ----------

    @Override
    public LoanerDtos.TransferItem transfer(LoanerDtos.TransferCreate dto) {
        requireOperate();
        Equipment equipment = findEquipment(dto.equipmentId());
        Location to = findLocation(dto.toLocationId());
        TransferReason reason = parseTransferReason(dto.reason());
        if (reason == TransferReason.LOANER_DELIVERY
                || reason == TransferReason.LOANER_RETURN) {
            throw new IllegalArgumentException("جابه‌جایی تحویل و برگشت "
                    + "دستگاه جایگزین خودکار با ثبت تحویل و برگشت ساخته "
                    + "می‌شود؛ دلیل دیگری انتخاب کنید.");
        }
        Location from = equipment.getLocation();
        if (from != null && from.getId().equals(to.getId())) {
            throw new ConflictException("دستگاه " + equipment.getCode()
                    + " همین حالا در " + to.getName() + " مستقر است.");
        }
        if (equipment.isLoaner() && assignmentRepository
                .existsByLoanerEquipmentIdAndReturnedAtIsNull(
                        equipment.getId())) {
            throw new ConflictException("دستگاه جایگزین "
                    + equipment.getCode() + " الان در بخش در استفاده است؛ "
                    + "جابه‌جایی آن با برگشت جایگزین ثبت می‌شود.");
        }
        if (equipment.getStatus() == EquipmentStatus.MISSING
                || equipment.getStatus()
                        == EquipmentStatus.UNABLE_TO_LOCATE
                || equipment.getStatus() == EquipmentStatus.SCRAPPED) {
            throw new ConflictException("دستگاه " + equipment.getCode()
                    + " در وضعیت «" + equipment.getStatus().label()
                    + "» است و جابه‌جا نمی‌شود؛ پیدا شدن یا اسقاطش را "
                    + "در صفحه «دستگاه پیدا نشد و UTL» ثبت کنید.");
        }
        User responsible = dto.responsibleUserId() == null ? currentUser()
                : userRepository.findById(dto.responsibleUserId())
                        .orElseThrow(() -> new NotFoundException(
                                "مسئول جابه‌جایی یافت نشد؛ دوباره انتخاب کنید"));
        EquipmentTransfer transfer = addTransfer(equipment, from, to, reason,
                blankToNull(dto.reasonNote()), responsible,
                blankToNull(dto.receiverName()), null);
        equipment.setLocation(to);
        if (equipment.isLoaner() && reason == TransferReason.RELOCATION) {
            equipment.setLoanerHomeLocation(to);
        }
        equipmentRepository.save(equipment);
        return toTransferItem(transfer);
    }

    // ---------- گزارش و اکسل ----------

    @Transactional(readOnly = true)
    @Override
    public LoanerDtos.Report report() {
        List<LoanerDtos.PoolItem> pool = poolItems();
        List<LoanerDtos.AssignmentItem> all = assignmentRepository
                .findAllByOrderByAssignedAtDescIdDesc().stream()
                .map(this::toAssignmentItem).toList();
        List<LoanerDtos.AssignmentItem> open = all.stream()
                .filter(a -> !"RETURNED".equals(a.state())).toList();
        List<LoanerDtos.AssignmentItem> overdue = open.stream()
                .filter(LoanerDtos.AssignmentItem::overdue).toList();
        return new LoanerDtos.Report(
                pool.size(),
                pool.stream().filter(p -> "AVAILABLE".equals(p.state()))
                        .count(),
                pool.stream().filter(p -> "IN_USE".equals(p.state())).count(),
                pool.stream()
                        .filter(p -> "OUT_OF_SERVICE".equals(p.state()))
                        .count(),
                open.size(), overdue.size(),
                open.stream()
                        .filter(a -> a.daysLeft() != null
                                && a.daysLeft() >= 0 && a.daysLeft() <= 1)
                        .count(),
                all.stream().filter(a -> "RETURNED".equals(a.state()))
                        .count(),
                all.stream()
                        .filter(a -> "DAMAGED".equals(a.returnCondition())
                                || "FAULTY".equals(a.returnCondition()))
                        .count(),
                transferRepository.count(),
                overdue, open);
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] reportExcel() {
        LoanerDtos.Report report = report();
        List<LoanerDtos.PoolItem> pool = poolItems();
        List<LoanerDtos.AssignmentItem> all = assignments(null, null);
        List<LoanerDtos.TransferItem> transfers = transfers(null, null);
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = workbook.createSheet("خلاصه");
            summary.setRightToLeft(true);
            writeRow(summary, 0, header, "شاخص", "مقدار");
            int r = 1;
            r = writeRow(summary, r, null, "کل دستگاه‌های استخر جایگزین",
                    report.poolTotal());
            r = writeRow(summary, r, null, "جایگزین موجود",
                    report.available());
            r = writeRow(summary, r, null, "جایگزین در استفاده",
                    report.inUse());
            r = writeRow(summary, r, null, "جایگزین خارج از سرویس",
                    report.outOfService());
            r = writeRow(summary, r, null, "تحویل باز (برگشت‌نشده)",
                    report.openAssignments());
            r = writeRow(summary, r, null, "تحویل معوق",
                    report.overdueAssignments());
            r = writeRow(summary, r, null, "برگشت امروز یا فردا",
                    report.dueInOneDay());
            r = writeRow(summary, r, null, "تحویل برگشته",
                    report.returnedAssignments());
            r = writeRow(summary, r, null, "برگشت آسیب‌دیده یا خراب",
                    report.damagedReturns());
            r = writeRow(summary, r, null, "کل جابه‌جایی‌های ثبت‌شده",
                    report.transfersTotal());
            autoSize(summary, 2);

            Sheet poolSheet = workbook.createSheet("استخر جایگزین");
            poolSheet.setRightToLeft(true);
            writeRow(poolSheet, 0, header, "کد دستگاه جایگزین", "نام",
                    "مدل", "سریال", "دسته", "وضعیت استخر", "محل جاری",
                    "محل استقرار اصلی", "مسئول دستگاه",
                    "جایگزین دستگاه اصلی", "بخش تحویل‌گیرنده",
                    "تحویل‌گیرنده", "تاریخ تحویل", "برگشت مورد انتظار",
                    "روز مانده", "کل تحویل‌ها");
            r = 1;
            for (LoanerDtos.PoolItem item : pool) {
                r = writeRow(poolSheet, r, null, item.equipmentCode(),
                        item.equipmentName(), nullToEmpty(item.model()),
                        nullToEmpty(item.serialNo()),
                        nullToEmpty(item.categoryName()), item.stateLabel(),
                        nullToEmpty(item.currentLocationName()),
                        nullToEmpty(item.homeLocationName()),
                        nullToEmpty(item.responsibleUserName()),
                        item.loanerForEquipmentCode() == null ? ""
                                : item.loanerForEquipmentCode() + " — "
                                        + item.loanerForEquipmentName(),
                        nullToEmpty(item.departmentName()),
                        nullToEmpty(item.receiverName()),
                        item.assignedAt() == null ? ""
                                : JalaliDate.format(
                                        item.assignedAt().toLocalDate()),
                        item.expectedReturnDate() == null ? ""
                                : JalaliDate.format(
                                        item.expectedReturnDate()),
                        item.daysLeft() == null ? "" : item.daysLeft(),
                        item.totalAssignments());
            }
            autoSize(poolSheet, 16);

            Sheet openSheet = workbook.createSheet("تحویل‌های باز و معوق");
            openSheet.setRightToLeft(true);
            writeAssignmentHeader(openSheet, header);
            r = 1;
            for (LoanerDtos.AssignmentItem item : report.openList()) {
                r = writeAssignmentRow(openSheet, r, item);
            }
            autoSize(openSheet, 14);

            Sheet allSheet = workbook.createSheet("همه تحویل‌ها");
            allSheet.setRightToLeft(true);
            writeAssignmentHeader(allSheet, header);
            r = 1;
            for (LoanerDtos.AssignmentItem item : all) {
                r = writeAssignmentRow(allSheet, r, item);
            }
            autoSize(allSheet, 14);

            Sheet transferSheet = workbook.createSheet("جابه‌جایی‌ها");
            transferSheet.setRightToLeft(true);
            writeRow(transferSheet, 0, header, "تاریخ جابه‌جایی",
                    "کد دستگاه", "نام دستگاه", "مبدأ", "مقصد", "دلیل",
                    "توضیح دلیل", "مسئول جابه‌جایی", "تحویل‌گیرنده");
            r = 1;
            for (LoanerDtos.TransferItem item : transfers) {
                r = writeRow(transferSheet, r, null,
                        JalaliDate.format(item.transferredAt().toLocalDate()),
                        item.equipmentCode(), item.equipmentName(),
                        nullToEmpty(item.fromLocationName()),
                        item.toLocationName(), item.reasonLabel(),
                        nullToEmpty(item.reasonNote()),
                        nullToEmpty(item.responsibleUserName()),
                        nullToEmpty(item.receiverName()));
            }
            autoSize(transferSheet, 9);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "ساخت فایل اکسل گزارش جایگزین و جابه‌جایی ممکن نشد", ex);
        }
    }

    private void writeAssignmentHeader(Sheet sheet, CellStyle header) {
        writeRow(sheet, 0, header, "دستگاه جایگزین", "دستگاه اصلی",
                "دستور کار", "بخش تحویل‌گیرنده", "تاریخ تحویل",
                "برگشت مورد انتظار", "روز مانده", "وضعیت",
                "تحویل‌دهنده", "تحویل‌گیرنده بخش", "تاریخ برگشت",
                "وضعیت سلامت برگشت", "تحویل‌گیرنده برگشت", "مدت تحویل (روز)");
    }

    private int writeAssignmentRow(Sheet sheet, int rowIndex,
                                   LoanerDtos.AssignmentItem item) {
        return writeRow(sheet, rowIndex, null,
                item.loanerEquipmentCode() + " — "
                        + item.loanerEquipmentName(),
                item.brokenEquipmentCode() + " — "
                        + item.brokenEquipmentName(),
                nullToEmpty(item.workOrderNo()),
                nullToEmpty(item.departmentName()),
                JalaliDate.format(item.assignedAt().toLocalDate()),
                item.expectedReturnDate() == null ? ""
                        : JalaliDate.format(item.expectedReturnDate()),
                item.daysLeft() == null ? "" : item.daysLeft(),
                item.stateLabel(),
                nullToEmpty(item.deliveredByName()),
                nullToEmpty(item.receiverName()),
                item.returnedAt() == null ? ""
                        : JalaliDate.format(item.returnedAt().toLocalDate()),
                nullToEmpty(item.returnConditionLabel()),
                nullToEmpty(item.returnReceiverName()),
                item.durationDays() == null ? "" : item.durationDays());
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

    private List<LoanerDtos.PoolItem> poolItems() {
        Map<Long, LoanerAssignment> open = openByLoaner();
        Map<Long, Long> totals = new LinkedHashMap<>();
        for (LoanerAssignment assignment : assignmentRepository.findAll()) {
            totals.merge(assignment.getLoanerEquipment().getId(), 1L,
                    Long::sum);
        }
        return equipmentRepository.findAll().stream()
                .filter(Equipment::isLoaner)
                .sorted(Comparator.comparing(Equipment::getCode))
                .map(e -> toPoolItem(e, open.get(e.getId()),
                        totals.getOrDefault(e.getId(), 0L)))
                .toList();
    }

    private LoanerDtos.PoolItem poolItem(Equipment equipment) {
        LoanerAssignment open = assignmentRepository
                .findFirstByLoanerEquipmentIdAndReturnedAtIsNullOrderByAssignedAtDescIdDesc(
                        equipment.getId())
                .orElse(null);
        long total = assignmentRepository
                .findByLoanerEquipmentIdOrderByAssignedAtDescIdDesc(
                        equipment.getId())
                .size();
        return toPoolItem(equipment, open, total);
    }

    private LoanerDtos.PoolItem toPoolItem(Equipment e,
                                           LoanerAssignment open,
                                           long totalAssignments) {
        String state = EquipmentServiceImpl.loanerStateOf(e, open);
        Long daysLeft = open == null
                || open.getExpectedReturnDate() == null ? null
                : ChronoUnit.DAYS.between(LocalDate.now(),
                        open.getExpectedReturnDate());
        return new LoanerDtos.PoolItem(e.getId(), e.getCode(), e.getName(),
                e.getModel(), e.getSerialNo(),
                e.getCategory() == null ? null : e.getCategory().getName(),
                e.getStatus().name(), state,
                EquipmentServiceImpl.loanerStateLabel(state),
                e.getLocation() == null ? null : e.getLocation().getName(),
                e.getLoanerHomeLocation() == null ? null
                        : e.getLoanerHomeLocation().getName(),
                e.getResponsibleUser() == null ? null
                        : e.getResponsibleUser().getFullName(),
                open == null ? null : open.getId(),
                open == null ? null : open.getBrokenEquipment().getCode(),
                open == null ? null : open.getBrokenEquipment().getName(),
                open == null ? null
                        : locationName(open.getDepartmentLocation()),
                open == null ? null : open.getReceiverName(),
                open == null ? null : open.getAssignedAt(),
                open == null ? null : open.getExpectedReturnDate(),
                daysLeft, daysLeft != null && daysLeft < 0,
                totalAssignments);
    }

    private Map<Long, LoanerAssignment> openByLoaner() {
        Map<Long, LoanerAssignment> open = new LinkedHashMap<>();
        for (LoanerAssignment assignment : assignmentRepository
                .findAllByOrderByAssignedAtDescIdDesc()) {
            if (assignment.isOpen()) {
                open.putIfAbsent(assignment.getLoanerEquipment().getId(),
                        assignment);
            }
        }
        return open;
    }

    private LoanerDtos.AssignmentItem toAssignmentItem(
            LoanerAssignment a) {
        Long daysLeft = a.isOpen() && a.getExpectedReturnDate() != null
                ? ChronoUnit.DAYS.between(LocalDate.now(),
                        a.getExpectedReturnDate())
                : null;
        boolean overdue = daysLeft != null && daysLeft < 0;
        String state = !a.isOpen() ? "RETURNED"
                : overdue ? "OVERDUE" : "IN_USE";
        String stateLabel = switch (state) {
            case "RETURNED" -> "برگشته";
            case "OVERDUE" -> "معوق — برگشت‌نشده";
            default -> "در استفاده";
        };
        Long duration = ChronoUnit.DAYS.between(
                a.getAssignedAt().toLocalDate(),
                a.isOpen() ? LocalDate.now()
                        : a.getReturnedAt().toLocalDate());
        return new LoanerDtos.AssignmentItem(a.getId(),
                a.getBrokenEquipment().getId(),
                a.getBrokenEquipment().getCode(),
                a.getBrokenEquipment().getName(),
                a.getLoanerEquipment().getId(),
                a.getLoanerEquipment().getCode(),
                a.getLoanerEquipment().getName(),
                a.getWorkOrder() == null ? null : a.getWorkOrder().getId(),
                a.getWorkOrder() == null ? null : a.getWorkOrder().getWoNo(),
                a.getDepartmentLocation() == null ? null
                        : a.getDepartmentLocation().getId(),
                locationName(a.getDepartmentLocation()),
                a.getAssignedAt(), a.getExpectedReturnDate(), daysLeft,
                overdue, state, stateLabel,
                a.getDeliveredBy() == null ? null
                        : a.getDeliveredBy().getFullName(),
                a.getReceiverUser() == null ? null
                        : a.getReceiverUser().getId(),
                a.getReceiverName(), a.getReceiverSignature(),
                a.getHandoverNote(), a.getReturnedAt(),
                a.getReturnedBy() == null ? null
                        : a.getReturnedBy().getFullName(),
                a.getReturnReceiverName(), a.getReturnSignature(),
                a.getReturnCondition() == null ? null
                        : a.getReturnCondition().name(),
                a.getReturnCondition() == null ? null
                        : a.getReturnCondition().label(),
                a.getReturnNote(), duration);
    }

    private LoanerDtos.TransferItem toTransferItem(EquipmentTransfer t) {
        return new LoanerDtos.TransferItem(t.getId(),
                t.getEquipment().getId(), t.getEquipment().getCode(),
                t.getEquipment().getName(),
                t.getFromLocation() == null ? null
                        : t.getFromLocation().getId(),
                locationName(t.getFromLocation()),
                t.getToLocation().getId(), t.getToLocation().getName(),
                t.getReason().name(), t.getReason().label(),
                t.getReasonNote(),
                t.getResponsibleUser() == null ? null
                        : t.getResponsibleUser().getId(),
                t.getResponsibleUser() == null ? null
                        : t.getResponsibleUser().getFullName(),
                t.getReceiverName(),
                t.getLoanerAssignment() == null ? null
                        : t.getLoanerAssignment().getId(),
                t.getTransferredAt());
    }

    private List<LoanerDtos.NoticeLog> noticeLogs(Long assignmentId) {
        return notificationLogRepository
                .findTop50ByLoanerAssignmentIdOrderByCreatedAtDescIdDesc(
                        assignmentId)
                .stream().map(this::toNoticeLog).toList();
    }

    private LoanerDtos.NoticeLog toNoticeLog(NotificationLog log) {
        return new LoanerDtos.NoticeLog(log.getId(), log.getTriggerKey(),
                log.getRecipientName(), log.getDestination(),
                log.getChannel().name(), log.getStatus().name(),
                log.getMessage(), log.getCreatedAt());
    }

    private EquipmentTransfer addTransfer(Equipment equipment, Location from,
                                          Location to, TransferReason reason,
                                          String reasonNote,
                                          User responsible,
                                          String receiverName,
                                          LoanerAssignment assignment) {
        EquipmentTransfer transfer = new EquipmentTransfer();
        transfer.setEquipment(equipment);
        transfer.setFromLocation(from);
        transfer.setToLocation(to);
        transfer.setReason(reason);
        transfer.setReasonNote(reasonNote);
        transfer.setResponsibleUser(responsible);
        transfer.setReceiverName(receiverName);
        transfer.setLoanerAssignment(assignment);
        transfer.setTransferredAt(LocalDateTime.now());
        transfer.setCreatedBy(currentUser());
        return transferRepository.save(transfer);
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

    private LoanerAssignment findAssignment(Long assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new NotFoundException(
                        "تحویل دستگاه جایگزین یافت نشد: " + assignmentId));
    }

    private static String locationName(Location location) {
        return location == null ? null : location.getName();
    }

    private void addSupervisorIds(Set<Long> ids) {
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            ids.add(supervisor.getId());
        }
    }

    private static LoanerReturnCondition parseReturnCondition(String value) {
        try {
            return LoanerReturnCondition.valueOf(
                    value.trim().toUpperCase());
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "وضعیت سلامت برگشت نامعتبر است: " + value);
        }
    }

    private static TransferReason parseTransferReason(String value) {
        try {
            return TransferReason.valueOf(value.trim().toUpperCase());
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "دلیل جابه‌جایی نامعتبر است: " + value);
        }
    }

    /** امضای دستی باید PNG واقعیِ canvas باشد و در تحویل و برگشت الزامی است. */
    private String validateSignature(String signatureImage,
                                     String requiredMessage) {
        if (signatureImage == null || signatureImage.isBlank()) {
            throw new IllegalArgumentException(requiredMessage);
        }
        String prefix = "data:image/png;base64,";
        String value = signatureImage.trim();
        if (!value.startsWith(prefix)) {
            throw new IllegalArgumentException(
                    "تصویر امضا معتبر نیست؛ دوباره روی کادر امضا امضا کنید");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(value.substring(prefix.length()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "تصویر امضا معتبر نیست؛ دوباره روی کادر امضا امضا کنید");
        }
        if (bytes.length < 8 || bytes.length > MAX_SIGNATURE_BYTES
                || (bytes[0] & 0xFF) != 0x89 || bytes[1] != 'P'
                || bytes[2] != 'N' || bytes[3] != 'G') {
            throw new IllegalArgumentException(
                    "تصویر امضا معتبر یا بیش از حد بزرگ است؛ دوباره روی کادر "
                            + "امضا امضا کنید");
        }
        return value;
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
            throw new ForbiddenException("ثبت و مدیریت استخر دستگاه "
                    + "جایگزین فقط برای سرپرست نت و مدیر سیستم است.");
        }
    }

    private void requireOperate() {
        if (!hasAnyAuthority(OPERATE_AUTHORITIES)) {
            throw new ForbiddenException("تحویل و برگشت دستگاه جایگزین و "
                    + "جابه‌جایی دستگاه فقط برای سرپرست نت، مدیر سیستم و "
                    + "تکنسین است.");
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
