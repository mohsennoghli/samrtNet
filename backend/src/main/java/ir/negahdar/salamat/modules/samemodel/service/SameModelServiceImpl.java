package ir.negahdar.salamat.modules.samemodel.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import ir.negahdar.salamat.modules.planned.model.PmIntervalType;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.samemodel.model.SameModelActionType;
import ir.negahdar.salamat.modules.samemodel.model.SameModelGroupAction;
import ir.negahdar.salamat.modules.samemodel.repository.SameModelGroupActionRepository;
import ir.negahdar.salamat.modules.samemodel.web.SameModelDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPart;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPriority;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderPartRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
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
 * اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳).
 *
 * گروه از روی سازنده و مدل (نرمال‌شده: فاصله‌های اضافه و بزرگی/کوچکی
 * حروف لاتین مهم نیست) و دسته دستگاه ساخته می‌شود. برای هر گروه
 * تعداد دستگاه، بخش‌ها، وضعیت‌ها، PM معوق و نزدیک و بدون برنامه،
 * خرابی‌های اخیر و هزینه قطعات دیده می‌شود. اقدام‌های گروهی با
 * پیش‌نمایش قبل از ثبت انجام می‌شوند: برنامه PM گروهی (ساخت یا
 * تنظیم فاصله و سررسید برنامه موجود)، دستور کار PM گروهی با
 * جلوگیری از تکراری برای دستگاه دارای دستور کار PM باز، و هشدار
 * گروهی با متن قابل ویرایش به مسئولان دستگاه‌ها (و سرپرست نت) با
 * اعلان داخل برنامه و ایمیل/پیامک از مسیر یادآوری موجود و لاگ
 * ارسال. دستگاه اسقاط‌شده، پیدا‌نشده و UTL در اقدام PM رد می‌شود و
 * دلیلش در پیش‌نمایش می‌آید. هر اقدام یک سطر سابقه می‌گیرد.
 */
@Service
@Transactional
public class SameModelServiceImpl implements SameModelService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";
    private static final String TECHNICIAN_ROLE_NAME = "تکنسین";
    private static final int DUE_SOON_DAYS = 30;
    private static final List<WorkOrderStatus> OPEN_STATUSES = List.of(
            WorkOrderStatus.NEW, WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.WAITING_PART,
            WorkOrderStatus.WAITING_DECISION, WorkOrderStatus.RETURNED);

    private final EquipmentRepository equipmentRepository;
    private final PmPlanRepository pmPlanRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final UserRepository userRepository;
    private final SameModelGroupActionRepository actionRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final InAppNotificationService inAppNotificationService;
    private final ReminderService reminderService;
    private final EntityManager entityManager;

    public SameModelServiceImpl(
            EquipmentRepository equipmentRepository,
            PmPlanRepository pmPlanRepository,
            WorkOrderRepository workOrderRepository,
            WorkOrderPartRepository workOrderPartRepository,
            UserRepository userRepository,
            SameModelGroupActionRepository actionRepository,
            NotificationLogRepository notificationLogRepository,
            InAppNotificationService inAppNotificationService,
            ReminderService reminderService,
            EntityManager entityManager) {
        this.equipmentRepository = equipmentRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.workOrderRepository = workOrderRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.userRepository = userRepository;
        this.actionRepository = actionRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.reminderService = reminderService;
        this.entityManager = entityManager;
    }

    // ---------- گروه‌بندی و فهرست ----------

    /** کلید داخلی گروه: سازنده + مدل نرمال‌شده + دسته. */
    private record Key(Long manufacturerId, String normalizedModel,
                       Long categoryId) {
    }

    /** داده خام یک گروه برای ساخت خلاصه و اعضا. */
    private record GroupData(Key key, List<Equipment> members,
                             Map<Long, PmPlan> activePlanByEquipment,
                             Map<Long, WorkOrder> openPmByEquipment,
                             Map<Long, List<WorkOrder>> repairsByEquipment,
                             Map<Long, BigDecimal> partsCostByEquipment) {
    }

    @Override
    @Transactional(readOnly = true)
    public SameModelDtos.Options options() {
        List<SameModelDtos.UserOption> technicians = userRepository
                .findByRoleNameAndActiveTrue(TECHNICIAN_ROLE_NAME).stream()
                .map(u -> new SameModelDtos.UserOption(u.getId(),
                        u.getFullName(),
                        u.getRole() == null ? null : u.getRole().getName()))
                .toList();
        return new SameModelDtos.Options(technicians);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SameModelDtos.GroupSummary> groups(boolean multiOnly,
                                                   String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return allGroups().stream()
                .filter(g -> !multiOnly || g.members().size() >= 2)
                .map(this::toSummary)
                .filter(s -> needle.isEmpty()
                        || contains(s.manufacturerName(), needle)
                        || contains(s.model(), needle)
                        || contains(s.categoryName(), needle)
                        || s.locationNames().stream()
                                .anyMatch(name -> contains(name, needle)))
                .sorted(Comparator
                        .comparingInt(SameModelDtos.GroupSummary::pmOverdue)
                        .reversed()
                        .thenComparing(Comparator
                                .comparingInt(
                                        SameModelDtos.GroupSummary::equipmentCount)
                                .reversed())
                        .thenComparing(SameModelDtos.GroupSummary::model))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SameModelDtos.GroupDetail detail(Long manufacturerId, String model,
                                            Long categoryId) {
        GroupData group = findGroup(manufacturerId, model, categoryId);
        SameModelDtos.GroupSummary summary = toSummary(group);
        List<SameModelDtos.ActionItem> actions = groupActions(group).stream()
                .map(this::toActionItem).toList();
        List<SameModelDtos.NoticeLog> logs = new ArrayList<>();
        for (SameModelGroupAction action : groupActions(group)) {
            if (action.getActionType() == SameModelActionType.ALERT) {
                notificationLogRepository
                        .findTop50ByGroupActionIdOrderByCreatedAtDescIdDesc(
                                action.getId())
                        .forEach(log -> logs.add(toNoticeLog(log)));
            }
        }
        logs.sort(Comparator.comparing(SameModelDtos.NoticeLog::createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return new SameModelDtos.GroupDetail(summary,
                group.members().stream().map(e -> toMember(group, e)).toList(),
                recentFailures(group, 20), actions,
                logs.stream().limit(50).toList(),
                defaultAlertTitle(summary), defaultAlertMessage(summary));
    }

    @Override
    @Transactional(readOnly = true)
    public SameModelDtos.EquipmentGroup forEquipment(Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه یافت نشد: " + equipmentId));
        if (equipment.getModel() == null || equipment.getModel().isBlank()) {
            return new SameModelDtos.EquipmentGroup(false, null, List.of());
        }
        GroupData group = findGroup(
                equipment.getManufacturer() == null ? null
                        : equipment.getManufacturer().getId(),
                equipment.getModel(),
                equipment.getCategory() == null ? null
                        : equipment.getCategory().getId());
        List<SameModelDtos.Member> peers = group.members().stream()
                .filter(e -> !e.getId().equals(equipmentId))
                .map(e -> toMember(group, e)).toList();
        return new SameModelDtos.EquipmentGroup(!peers.isEmpty(),
                toSummary(group), peers);
    }

    // ---------- برنامه PM گروهی ----------

    @Override
    @Transactional(readOnly = true)
    public SameModelDtos.Preview previewPmPlan(
            SameModelDtos.PmPlanRequest dto) {
        requireManage();
        GroupData group = findGroup(dto.group());
        List<SameModelDtos.PreviewRow> rows = pmPlanRows(group, dto);
        return preview(group, rows);
    }

    @Override
    public SameModelDtos.ActionResult applyPmPlan(
            SameModelDtos.PmPlanRequest dto) {
        requireManage();
        GroupData group = findGroup(dto.group());
        List<SameModelDtos.PreviewRow> rows = pmPlanRows(group, dto);
        int applied = 0;
        List<String> codes = new ArrayList<>();
        for (SameModelDtos.PreviewRow row : rows) {
            if ("SKIP".equals(row.action())) {
                continue;
            }
            Equipment equipment = memberById(group, row.equipmentId());
            PmPlan plan = existingPlan(equipment.getId());
            if (plan == null) {
                plan = new PmPlan();
                plan.setEquipment(equipment);
                plan.setCategory(equipment.getCategory());
            }
            plan.setIntervalType(PmIntervalType.TIME);
            plan.setIntervalValue(dto.intervalDays());
            plan.setNextDueDate(dto.firstDueDate());
            plan.setActive(true);
            pmPlanRepository.save(plan);
            applied++;
            codes.add(equipment.getCode());
        }
        if (applied == 0) {
            throw new ConflictException("برای هیچ دستگاهی از این گروه "
                    + "برنامه PM ساخته یا تنظیم نمی‌شود؛ پیش‌نمایش و "
                    + "دلیل رد هر دستگاه را ببینید.");
        }
        String summary = "برنامه PM گروهی هر " + dto.intervalDays()
                + " روز با سررسید بعدی "
                + JalaliDate.format(dto.firstDueDate()) + " برای "
                + applied + " دستگاه هم‌مدل ثبت شد"
                + (rows.size() - applied > 0
                        ? " و " + (rows.size() - applied) + " دستگاه رد شد."
                        : ".");
        SameModelGroupAction action = recordAction(group,
                SameModelActionType.PM_PLAN, null, null, summary, codes);
        return new SameModelDtos.ActionResult(toActionItem(action), rows,
                applied, rows.size() - applied, List.of());
    }

    private List<SameModelDtos.PreviewRow> pmPlanRows(
            GroupData group, SameModelDtos.PmPlanRequest dto) {
        List<SameModelDtos.PreviewRow> rows = new ArrayList<>();
        for (Equipment equipment : selectedMembers(group,
                dto.equipmentIds())) {
            String blocked = pmBlockedReason(equipment);
            if (blocked != null) {
                rows.add(row(equipment, "SKIP", "رد می‌شود", blocked));
                continue;
            }
            PmPlan plan = existingPlan(equipment.getId());
            if (plan != null && plan.isActive() && dto.onlyWithoutPlan()) {
                rows.add(row(equipment, "SKIP", "رد می‌شود",
                        "برنامه PM فعال دارد (سررسید "
                                + JalaliDate.format(plan.getNextDueDate())
                                + ") و گزینه «فقط بدون برنامه» روشن است."));
            } else if (plan == null) {
                rows.add(row(equipment, "CREATE", "برنامه ساخته می‌شود",
                        "برنامه PM ندارد؛ برنامه تازه هر "
                                + dto.intervalDays() + " روز با سررسید "
                                + JalaliDate.format(dto.firstDueDate())
                                + " ساخته می‌شود."));
            } else if (!plan.isActive()) {
                rows.add(row(equipment, "UPDATE", "برنامه فعال می‌شود",
                        "برنامه PM غیرفعال دارد؛ فعال و فاصله و سررسیدش "
                                + "تنظیم می‌شود."));
            } else {
                rows.add(row(equipment, "UPDATE", "برنامه تنظیم می‌شود",
                        "فاصله از " + plan.getIntervalValue() + " به "
                                + dto.intervalDays() + " روز و سررسید از "
                                + JalaliDate.format(plan.getNextDueDate())
                                + " به "
                                + JalaliDate.format(dto.firstDueDate())
                                + " تغییر می‌کند."));
            }
        }
        return rows;
    }

    // ---------- دستور کار PM گروهی ----------

    @Override
    @Transactional(readOnly = true)
    public SameModelDtos.Preview previewPmWorkOrders(
            SameModelDtos.PmWorkOrdersRequest dto) {
        requireManage();
        GroupData group = findGroup(dto.group());
        return preview(group, pmWorkOrderRows(group, dto));
    }

    @Override
    public SameModelDtos.ActionResult createPmWorkOrders(
            SameModelDtos.PmWorkOrdersRequest dto) {
        requireManage();
        GroupData group = findGroup(dto.group());
        List<SameModelDtos.PreviewRow> rows = pmWorkOrderRows(group, dto);
        User assignee = dto.assignedToId() == null ? null
                : userRepository.findById(dto.assignedToId())
                        .filter(User::isActive)
                        .orElseThrow(() -> new NotFoundException(
                                "تکنسین انتخاب‌شده یافت نشد یا فعال نیست"));
        WorkOrderPriority priority = parsePriority(dto.priority());
        List<String> createdNos = new ArrayList<>();
        List<String> codes = new ArrayList<>();
        for (SameModelDtos.PreviewRow row : rows) {
            if ("SKIP".equals(row.action())) {
                continue;
            }
            Equipment equipment = memberById(group, row.equipmentId());
            long seq = ((Number) entityManager
                    .createNativeQuery("SELECT nextval('work_order_seq')")
                    .getSingleResult()).longValue();
            WorkOrder workOrder = new WorkOrder();
            workOrder.setWoNo("WO-" + String.format("%04d", seq));
            workOrder.setEquipment(equipment);
            workOrder.setPmPlan(
                    group.activePlanByEquipment().get(equipment.getId()));
            workOrder.setType(WorkOrderType.PM);
            workOrder.setAssignedTo(assignee);
            workOrder.setSupervisor(currentUser());
            workOrder.setPriority(priority);
            workOrder.setStatus(assignee == null
                    ? WorkOrderStatus.NEW : WorkOrderStatus.ASSIGNED);
            workOrder.setOpenedAt(LocalDateTime.now());
            workOrder = workOrderRepository.save(workOrder);
            createdNos.add(workOrder.getWoNo());
            codes.add(equipment.getCode());
            if (assignee != null) {
                User actor = currentUser();
                inAppNotificationService.notifyUsers(
                        List.of(assignee.getId()),
                        actor == null ? null : actor.getId(),
                        "دستور کار PM گروهی هم‌مدل‌ها: "
                                + workOrder.getWoNo(),
                        "سرویس دوره‌ای " + equipment.getName() + " ("
                                + equipment.getCode() + ") از اقدام گروهی "
                                + "دستگاه‌های هم‌مدل "
                                + groupLabel(group) + " به شما ارجاع شد."
                                + (dto.note() == null
                                        || dto.note().isBlank() ? ""
                                        : " توضیح: " + dto.note().trim()),
                        workOrder.getId());
            }
        }
        if (createdNos.isEmpty()) {
            throw new ConflictException("برای هیچ دستگاهی از این گروه "
                    + "دستور کار PM ساخته نمی‌شود؛ پیش‌نمایش و دلیل رد "
                    + "هر دستگاه را ببینید.");
        }
        String summary = createdNos.size()
                + " دستور کار PM برای دستگاه‌های هم‌مدل ساخته شد ("
                + String.join("، ", createdNos) + ")"
                + (assignee == null ? " بدون ارجاع به تکنسین."
                        : " و به " + assignee.getFullName() + " ارجاع شد.")
                + (rows.size() - createdNos.size() > 0
                        ? " " + (rows.size() - createdNos.size())
                                + " دستگاه رد شد."
                        : "");
        SameModelGroupAction action = recordAction(group,
                SameModelActionType.PM_WORK_ORDERS, null,
                blankToNull(dto.note()), summary, codes);
        return new SameModelDtos.ActionResult(toActionItem(action), rows,
                createdNos.size(), rows.size() - createdNos.size(),
                createdNos);
    }

    private List<SameModelDtos.PreviewRow> pmWorkOrderRows(
            GroupData group, SameModelDtos.PmWorkOrdersRequest dto) {
        List<SameModelDtos.PreviewRow> rows = new ArrayList<>();
        for (Equipment equipment : selectedMembers(group,
                dto.equipmentIds())) {
            String blocked = pmBlockedReason(equipment);
            if (blocked != null) {
                rows.add(row(equipment, "SKIP", "رد می‌شود", blocked));
                continue;
            }
            WorkOrder open = group.openPmByEquipment()
                    .get(equipment.getId());
            if (open != null) {
                rows.add(row(equipment, "SKIP", "رد می‌شود",
                        "دستور کار PM باز دارد (" + open.getWoNo()
                                + ")؛ تکراری ساخته نمی‌شود."));
            } else {
                PmPlan plan = group.activePlanByEquipment()
                        .get(equipment.getId());
                rows.add(row(equipment, "CREATE",
                        "دستور کار PM ساخته می‌شود",
                        plan == null
                                ? "برنامه PM فعال ندارد؛ دستور کار PM "
                                        + "بدون برنامه ساخته می‌شود."
                                : "سررسید برنامه PM: "
                                        + JalaliDate.format(
                                                plan.getNextDueDate())
                                        + "."));
            }
        }
        return rows;
    }

    // ---------- هشدار گروهی ----------

    @Override
    @Transactional(readOnly = true)
    public SameModelDtos.AlertPreview previewAlert(
            SameModelDtos.AlertRequest dto) {
        requireManage();
        GroupData group = findGroup(dto.group());
        List<Equipment> selected = selectedMembers(group,
                dto.equipmentIds());
        List<SameModelDtos.PreviewRow> rows = alertRows(selected);
        Map<Long, User> recipients = alertRecipients(selected,
                dto.includeSupervisors());
        return new SameModelDtos.AlertPreview(toSummary(group), rows,
                recipientItems(selected, recipients,
                        dto.includeSupervisors()),
                (int) rows.stream()
                        .filter(r -> !"SKIP".equals(r.action())).count(),
                (int) rows.stream()
                        .filter(r -> "SKIP".equals(r.action())).count());
    }

    @Override
    public SameModelDtos.AlertResult sendAlert(
            SameModelDtos.AlertRequest dto) {
        requireManage();
        GroupData group = findGroup(dto.group());
        List<Equipment> selected = selectedMembers(group,
                dto.equipmentIds());
        List<SameModelDtos.PreviewRow> rows = alertRows(selected);
        List<Equipment> targets = selected.stream()
                .filter(e -> e.getStatus() != EquipmentStatus.SCRAPPED)
                .toList();
        if (targets.isEmpty()) {
            throw new ConflictException("دستگاه فعالی در این گروه برای "
                    + "هشدار نیست؛ همه انتخاب‌شده‌ها اسقاط شده‌اند.");
        }
        Map<Long, User> recipients = alertRecipients(targets,
                dto.includeSupervisors());
        if (recipients.isEmpty()) {
            throw new ConflictException("برای دستگاه‌های این گروه مسئول "
                    + "فعالی ثبت نشده است و سرپرست نت هم در گیرنده‌ها "
                    + "نیست؛ اول مسئول دستگاه‌ها را ثبت کنید یا گزینه "
                    + "سرپرست نت را روشن کنید.");
        }
        List<String> codes = targets.stream().map(Equipment::getCode)
                .toList();
        SameModelGroupAction action = recordAction(group,
                SameModelActionType.ALERT, dto.title().trim(),
                dto.message().trim(),
                "هشدار گروهی به مسئولان " + targets.size()
                        + " دستگاه هم‌مدل فرستاده شد.",
                codes);
        String triggerKey = "GROUP-ALERT-" + action.getId();
        int inApp = inAppNotificationService.notifySameModel(
                recipients.keySet(), dto.title().trim(),
                dto.message().trim(), action.getId());
        List<ReminderDtos.LogResponse> logs = reminderService
                .sendGroupAlertNotice(action, recipients.values(),
                        dto.title().trim() + " — نگهدار سلامت",
                        dto.message().trim(), triggerKey);
        action.setInAppCount(inApp);
        action.setNoticeCount(logs.size());
        action.setSummary("هشدار گروهی برای " + targets.size()
                + " دستگاه هم‌مدل به " + recipients.size()
                + " گیرنده فرستاده شد: " + inApp + " اعلان داخل برنامه و "
                + logs.size() + " لاگ ایمیل/پیامک از مسیر یادآوری "
                + "(حالت تست تنظیمات یادآوری رعایت می‌شود).");
        action = actionRepository.save(action);
        List<SameModelDtos.NoticeLog> noticeLogs = logs.stream()
                .map(log -> new SameModelDtos.NoticeLog(log.id(),
                        log.triggerKey(), log.recipientName(),
                        log.destination(), log.channel(), log.status(),
                        log.message(),
                        log.createdAt() == null ? null
                                : LocalDateTime.parse(log.createdAt())))
                .toList();
        return new SameModelDtos.AlertResult(toActionItem(action), rows,
                inApp, noticeLogs);
    }

    private List<SameModelDtos.PreviewRow> alertRows(
            List<Equipment> selected) {
        List<SameModelDtos.PreviewRow> rows = new ArrayList<>();
        for (Equipment equipment : selected) {
            if (equipment.getStatus() == EquipmentStatus.SCRAPPED) {
                rows.add(row(equipment, "SKIP", "رد می‌شود",
                        "دستگاه اسقاط شده و از دارایی حذف شده است."));
            } else if (equipment.getResponsibleUser() == null
                    || !equipment.getResponsibleUser().isActive()) {
                rows.add(row(equipment, "ALERT", "در هشدار هست",
                        "مسئول فعال ندارد؛ فقط سرپرست نت (اگر انتخاب "
                                + "شده باشد) هشدار این دستگاه را می‌گیرد."));
            } else {
                rows.add(row(equipment, "ALERT", "در هشدار هست",
                        "مسئول: "
                                + equipment.getResponsibleUser().getFullName()
                                + " اعلان و ایمیل/پیامک می‌گیرد."));
            }
        }
        return rows;
    }

    private Map<Long, User> alertRecipients(List<Equipment> targets,
                                            boolean includeSupervisors) {
        Map<Long, User> recipients = new LinkedHashMap<>();
        for (Equipment equipment : targets) {
            User responsible = equipment.getResponsibleUser();
            if (responsible != null && responsible.isActive()) {
                recipients.putIfAbsent(responsible.getId(), responsible);
            }
        }
        if (includeSupervisors) {
            for (User supervisor : userRepository
                    .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
                recipients.putIfAbsent(supervisor.getId(), supervisor);
            }
        }
        return recipients;
    }

    private List<SameModelDtos.Recipient> recipientItems(
            List<Equipment> selected, Map<Long, User> recipients,
            boolean includeSupervisors) {
        return recipients.values().stream().map(user -> {
            List<String> codes = selected.stream()
                    .filter(e -> e.getResponsibleUser() != null
                            && user.getId().equals(
                                    e.getResponsibleUser().getId()))
                    .map(Equipment::getCode).toList();
            return new SameModelDtos.Recipient(user.getId(),
                    user.getFullName(),
                    user.getRole() == null ? null : user.getRole().getName()
                            + (codes.isEmpty() && includeSupervisors
                                    ? " (سرپرست)" : ""),
                    user.getMobile() != null && !user.getMobile().isBlank(),
                    user.getEmail() != null && !user.getEmail().isBlank(),
                    codes);
        }).toList();
    }

    // ---------- گزارش و اکسل ----------

    @Override
    @Transactional(readOnly = true)
    public SameModelDtos.Report report() {
        List<GroupData> all = allGroups();
        List<SameModelDtos.GroupSummary> summaries = all.stream()
                .filter(g -> g.members().size() >= 2)
                .map(this::toSummary)
                .sorted(Comparator
                        .comparingInt(SameModelDtos.GroupSummary::pmOverdue)
                        .reversed()
                        .thenComparing(Comparator.comparingInt(
                                SameModelDtos.GroupSummary::equipmentCount)
                                .reversed()))
                .toList();
        return new SameModelDtos.Report(all.size(), summaries.size(),
                summaries.stream()
                        .mapToInt(SameModelDtos.GroupSummary::equipmentCount)
                        .sum(),
                summaries.stream()
                        .mapToInt(SameModelDtos.GroupSummary::pmOverdue).sum(),
                summaries.stream()
                        .mapToInt(SameModelDtos.GroupSummary::pmDueSoon).sum(),
                summaries.stream()
                        .mapToInt(SameModelDtos.GroupSummary::pmWithoutPlan)
                        .sum(),
                summaries.stream().mapToInt(
                        SameModelDtos.GroupSummary::recentFailures90d).sum(),
                summaries.stream()
                        .map(SameModelDtos.GroupSummary::partsCostTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add),
                summaries,
                actionRepository
                        .findTop100ByOrderByCreatedAtDescIdDesc().stream()
                        .limit(20).map(this::toActionItem).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] reportExcel(Long manufacturerId, String model,
                              Long categoryId) {
        List<GroupData> scoped;
        if (model != null && !model.isBlank()) {
            scoped = List.of(findGroup(manufacturerId, model, categoryId));
        } else {
            scoped = allGroups().stream()
                    .filter(g -> g.members().size() >= 2).toList();
        }
        SameModelDtos.Report report = report();
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = workbook.createSheet("خلاصه");
            summary.setRightToLeft(true);
            writeRow(summary, 0, header, "شاخص", "مقدار");
            int r = 1;
            if (scoped.size() == 1 && model != null && !model.isBlank()) {
                SameModelDtos.GroupSummary s = toSummary(scoped.get(0));
                r = writeRow(summary, r, null, "گروه هم‌مدل",
                        groupLabel(scoped.get(0)));
                r = writeRow(summary, r, null, "تعداد دستگاه",
                        s.equipmentCount());
                r = writeRow(summary, r, null, "بخش‌ها",
                        String.join("، ", s.locationNames()));
                r = writeRow(summary, r, null, "PM معوق", s.pmOverdue());
                r = writeRow(summary, r, null,
                        "PM نزدیک (تا ۳۰ روز)", s.pmDueSoon());
                r = writeRow(summary, r, null, "بدون برنامه PM",
                        s.pmWithoutPlan());
                r = writeRow(summary, r, null, "خرابی ۹۰ روز اخیر",
                        s.recentFailures90d());
                r = writeRow(summary, r, null, "هزینه قطعات (تومان)",
                        s.partsCostTotal());
            } else {
                r = writeRow(summary, r, null, "گروه‌های هم‌مدل (۲+ دستگاه)",
                        report.multiGroupCount());
                r = writeRow(summary, r, null, "دستگاه‌های عضو گروه‌ها",
                        report.equipmentInGroups());
                r = writeRow(summary, r, null, "PM معوق گروه‌ها",
                        report.pmOverdue());
                r = writeRow(summary, r, null,
                        "PM نزدیک گروه‌ها (تا ۳۰ روز)", report.pmDueSoon());
                r = writeRow(summary, r, null, "بدون برنامه PM",
                        report.pmWithoutPlan());
                r = writeRow(summary, r, null, "خرابی ۹۰ روز اخیر",
                        report.recentFailures90d());
                r = writeRow(summary, r, null, "هزینه قطعات گروه‌ها (تومان)",
                        report.partsCostTotal());
            }
            autoSize(summary, 2);

            Sheet groupsSheet = workbook.createSheet("گروه‌های هم‌مدل");
            groupsSheet.setRightToLeft(true);
            writeRow(groupsSheet, 0, header, "سازنده", "مدل", "دسته",
                    "تعداد دستگاه", "بخش‌ها", "وضعیت‌ها", "PM معوق",
                    "PM نزدیک", "بدون برنامه PM", "دستور کار PM باز",
                    "خرابی ۹۰ روز اخیر", "کل خرابی‌ها",
                    "هزینه قطعات (تومان)", "آخرین خرابی");
            r = 1;
            for (GroupData group : scoped) {
                SameModelDtos.GroupSummary s = toSummary(group);
                r = writeRow(groupsSheet, r, null,
                        nullToEmpty(s.manufacturerName()), s.model(),
                        nullToEmpty(s.categoryName()), s.equipmentCount(),
                        String.join("، ", s.locationNames()),
                        s.statusCounts().stream()
                                .map(c -> c.statusLabel() + ": " + c.count())
                                .collect(Collectors.joining("، ")),
                        s.pmOverdue(), s.pmDueSoon(), s.pmWithoutPlan(),
                        s.openPmWorkOrders(), s.recentFailures90d(),
                        s.totalFailures(), s.partsCostTotal(),
                        s.lastFailureAt() == null ? ""
                                : JalaliDate.format(
                                        s.lastFailureAt().toLocalDate()));
            }
            autoSize(groupsSheet, 14);

            Sheet membersSheet = workbook.createSheet("دستگاه‌های گروه‌ها");
            membersSheet.setRightToLeft(true);
            writeRow(membersSheet, 0, header, "گروه هم‌مدل", "کد دستگاه",
                    "نام دستگاه", "سریال", "وضعیت", "بخش", "مسئول",
                    "فاصله PM (روز)", "سررسید PM", "روز مانده/معوق",
                    "وضعیت PM", "دستور کار PM باز", "خرابی ۱۲ ماه اخیر",
                    "آخرین خرابی", "هزینه قطعات (تومان)");
            r = 1;
            for (GroupData group : scoped) {
                for (Equipment equipment : group.members()) {
                    SameModelDtos.Member m = toMember(group, equipment);
                    r = writeRow(membersSheet, r, null, groupLabel(group),
                            m.code(), m.name(), nullToEmpty(m.serialNo()),
                            m.statusLabel(), nullToEmpty(m.locationName()),
                            nullToEmpty(m.responsibleName()),
                            m.pmIntervalDays() == null ? ""
                                    : m.pmIntervalDays(),
                            m.pmNextDueDate() == null ? ""
                                    : JalaliDate.format(m.pmNextDueDate()),
                            m.pmDaysLeft() == null ? "" : m.pmDaysLeft(),
                            m.pmStateLabel(),
                            nullToEmpty(m.openPmWorkOrderNo()),
                            m.failures12m(),
                            m.lastFailureAt() == null ? ""
                                    : JalaliDate.format(
                                            m.lastFailureAt().toLocalDate()),
                            m.partsCost());
                }
            }
            autoSize(membersSheet, 15);

            Sheet failuresSheet = workbook.createSheet("خرابی‌های اخیر");
            failuresSheet.setRightToLeft(true);
            writeRow(failuresSheet, 0, header, "گروه هم‌مدل", "شماره دستور کار",
                    "کد دستگاه", "نام دستگاه", "حالت خرابی", "علت خرابی",
                    "وضعیت دستور کار", "تاریخ خرابی",
                    "هزینه قطعات (تومان)");
            r = 1;
            for (GroupData group : scoped) {
                for (SameModelDtos.RecentFailure f
                        : recentFailures(group, 100)) {
                    r = writeRow(failuresSheet, r, null, groupLabel(group),
                            f.woNo(), f.equipmentCode(), f.equipmentName(),
                            nullToEmpty(f.failureModeName()),
                            nullToEmpty(f.failureCauseName()), f.status(),
                            JalaliDate.format(f.openedAt().toLocalDate()),
                            f.partsCost());
                }
            }
            autoSize(failuresSheet, 9);

            Sheet actionsSheet = workbook.createSheet("اقدام‌های گروهی");
            actionsSheet.setRightToLeft(true);
            writeRow(actionsSheet, 0, header, "تاریخ", "نوع اقدام",
                    "گروه هم‌مدل", "عنوان", "خلاصه", "دستگاه‌ها",
                    "اعلان داخل برنامه", "لاگ ایمیل/پیامک", "انجام‌دهنده");
            r = 1;
            List<SameModelGroupAction> actions = scoped.size() == 1
                    && model != null && !model.isBlank()
                    ? groupActions(scoped.get(0))
                    : actionRepository
                            .findTop100ByOrderByCreatedAtDescIdDesc();
            for (SameModelGroupAction action : actions) {
                SameModelDtos.ActionItem item = toActionItem(action);
                r = writeRow(actionsSheet, r, null,
                        JalaliDate.format(item.createdAt().toLocalDate()),
                        item.actionTypeLabel(),
                        (item.manufacturerName() == null ? ""
                                : item.manufacturerName() + " ")
                                + item.model(),
                        nullToEmpty(item.title()),
                        nullToEmpty(item.summary()),
                        nullToEmpty(item.equipmentCodes()),
                        item.inAppCount(), item.noticeCount(),
                        nullToEmpty(item.actorName()));
            }
            autoSize(actionsSheet, 9);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "ساخت فایل اکسل گزارش هم‌مدل‌ها ممکن نشد", ex);
        }
    }

    // ---------- ساخت گروه‌ها ----------

    private List<GroupData> allGroups() {
        List<Equipment> all = equipmentRepository.findAll().stream()
                .filter(e -> e.getModel() != null
                        && !e.getModel().isBlank())
                .sorted(Comparator.comparing(Equipment::getCode))
                .toList();
        Map<Key, List<Equipment>> byKey = new LinkedHashMap<>();
        for (Equipment equipment : all) {
            byKey.computeIfAbsent(keyOf(equipment),
                    k -> new ArrayList<>()).add(equipment);
        }
        Map<Long, PmPlan> activePlans = new LinkedHashMap<>();
        for (PmPlan plan : pmPlanRepository.findAll()) {
            if (plan.isActive()) {
                activePlans.putIfAbsent(plan.getEquipment().getId(), plan);
            }
        }
        Map<Long, WorkOrder> openPm = new LinkedHashMap<>();
        Map<Long, List<WorkOrder>> repairs = new LinkedHashMap<>();
        Map<Long, BigDecimal> woCost = workOrderCosts();
        Map<Long, BigDecimal> equipmentCost = new LinkedHashMap<>();
        for (WorkOrder workOrder : workOrderRepository.findAll()) {
            Long equipmentId = workOrder.getEquipment().getId();
            if (workOrder.getType() == WorkOrderType.PM
                    && OPEN_STATUSES.contains(workOrder.getStatus())) {
                openPm.putIfAbsent(equipmentId, workOrder);
            }
            if (workOrder.getType() == WorkOrderType.REPAIR) {
                repairs.computeIfAbsent(equipmentId,
                        k -> new ArrayList<>()).add(workOrder);
            }
            BigDecimal cost = woCost.getOrDefault(workOrder.getId(),
                    BigDecimal.ZERO);
            equipmentCost.merge(equipmentId, cost, BigDecimal::add);
        }
        return byKey.entrySet().stream()
                .map(entry -> new GroupData(entry.getKey(), entry.getValue(),
                        activePlans, openPm, repairs, equipmentCost))
                .toList();
    }

    private Map<Long, BigDecimal> workOrderCosts() {
        Map<Long, BigDecimal> costs = new LinkedHashMap<>();
        for (WorkOrderPart part : workOrderPartRepository.findAll()) {
            if (part.getUnitPrice() == null) {
                continue;
            }
            // هزینه خالص: برگشت قطعه مصرف‌نشده هزینه ندارد (گام ۱۴).
            BigDecimal cost = part.netCost();
            costs.merge(part.getWorkOrder().getId(), cost, BigDecimal::add);
        }
        return costs;
    }

    private GroupData findGroup(SameModelDtos.GroupKey key) {
        return findGroup(key.manufacturerId(), key.model(),
                key.categoryId());
    }

    private GroupData findGroup(Long manufacturerId, String model,
                                Long categoryId) {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException(
                    "مدل دستگاه برای گروه هم‌مدل لازم است.");
        }
        Key key = new Key(manufacturerId, normalizeModel(model),
                categoryId);
        return allGroups().stream()
                .filter(g -> g.key().equals(key))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "گروه هم‌مدلی با مدل «" + model.trim()
                                + "» پیدا نشد؛ فهرست گروه‌ها را تازه کنید."));
    }

    private static Key keyOf(Equipment equipment) {
        return new Key(
                equipment.getManufacturer() == null ? null
                        : equipment.getManufacturer().getId(),
                normalizeModel(equipment.getModel()),
                equipment.getCategory() == null ? null
                        : equipment.getCategory().getId());
    }

    private static String normalizeModel(String model) {
        return model == null ? ""
                : model.trim().replaceAll("\\s+", " ")
                        .toLowerCase(Locale.ROOT);
    }

    private List<Equipment> selectedMembers(GroupData group,
                                            List<Long> equipmentIds) {
        if (equipmentIds == null || equipmentIds.isEmpty()) {
            return group.members();
        }
        Set<Long> wanted = new LinkedHashSet<>(equipmentIds);
        List<Equipment> selected = group.members().stream()
                .filter(e -> wanted.contains(e.getId())).toList();
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("هیچ‌کدام از دستگاه‌های "
                    + "انتخاب‌شده عضو این گروه هم‌مدل نیستند.");
        }
        return selected;
    }

    private Equipment memberById(GroupData group, Long equipmentId) {
        return group.members().stream()
                .filter(e -> e.getId().equals(equipmentId)).findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه عضو گروه یافت نشد: " + equipmentId));
    }

    private PmPlan existingPlan(Long equipmentId) {
        List<PmPlan> plans = pmPlanRepository
                .findByEquipmentIdOrderByIdAsc(equipmentId);
        return plans.stream().filter(PmPlan::isActive).findFirst()
                .orElse(plans.isEmpty() ? null : plans.get(0));
    }

    /** دلیل رد اقدام PM برای دستگاه‌هایی که در سرویس نیستند. */
    private static String pmBlockedReason(Equipment equipment) {
        return switch (equipment.getStatus()) {
            case SCRAPPED -> "دستگاه اسقاط شده و از دارایی حذف شده است.";
            case MISSING -> "دستگاه پیدا نشده و در حال جستجو است؛ "
                    + "PM گروهی برای آن ساخته نمی‌شود.";
            case UNABLE_TO_LOCATE -> "دستگاه UTL است (پیدا نشد)؛ "
                    + "PM گروهی برای آن ساخته نمی‌شود.";
            default -> null;
        };
    }

    // ---------- نگاشت ----------

    private SameModelDtos.GroupSummary toSummary(GroupData group) {
        Equipment first = group.members().get(0);
        LocalDate today = LocalDate.now();
        int overdue = 0;
        int dueSoon = 0;
        int withoutPlan = 0;
        int openPm = 0;
        for (Equipment equipment : group.members()) {
            if (equipment.getStatus() == EquipmentStatus.SCRAPPED) {
                continue;
            }
            PmPlan plan = group.activePlanByEquipment()
                    .get(equipment.getId());
            if (plan == null || plan.getNextDueDate() == null) {
                withoutPlan++;
            } else if (plan.getNextDueDate().isBefore(today)) {
                overdue++;
            } else if (!plan.getNextDueDate()
                    .isAfter(today.plusDays(DUE_SOON_DAYS))) {
                dueSoon++;
            }
            if (group.openPmByEquipment().containsKey(equipment.getId())) {
                openPm++;
            }
        }
        List<WorkOrder> repairs = group.members().stream()
                .flatMap(e -> group.repairsByEquipment()
                        .getOrDefault(e.getId(), List.of()).stream())
                .toList();
        LocalDateTime since90 = LocalDateTime.now().minusDays(90);
        return new SameModelDtos.GroupSummary(
                group.key().manufacturerId(),
                first.getManufacturer() == null ? null
                        : first.getManufacturer().getName(),
                first.getModel().trim(),
                group.key().categoryId(),
                first.getCategory() == null ? null
                        : first.getCategory().getName(),
                group.members().size(),
                group.members().stream()
                        .map(e -> e.getLocation() == null ? null
                                : e.getLocation().getName())
                        .filter(Objects::nonNull).distinct().sorted()
                        .toList(),
                statusCounts(group),
                overdue, dueSoon, withoutPlan, openPm,
                (int) repairs.stream()
                        .filter(w -> !w.getOpenedAt().isBefore(since90))
                        .count(),
                repairs.size(),
                group.members().stream()
                        .map(e -> group.partsCostByEquipment()
                                .getOrDefault(e.getId(), BigDecimal.ZERO))
                        .reduce(BigDecimal.ZERO, BigDecimal::add),
                repairs.stream().map(WorkOrder::getOpenedAt)
                        .max(Comparator.naturalOrder()).orElse(null));
    }

    private List<SameModelDtos.StatusCount> statusCounts(GroupData group) {
        Map<EquipmentStatus, Long> counts = group.members().stream()
                .collect(Collectors.groupingBy(Equipment::getStatus,
                        LinkedHashMap::new, Collectors.counting()));
        return counts.entrySet().stream()
                .map(entry -> new SameModelDtos.StatusCount(
                        entry.getKey().name(), entry.getKey().label(),
                        entry.getValue()))
                .toList();
    }

    private SameModelDtos.Member toMember(GroupData group,
                                          Equipment equipment) {
        PmPlan plan = group.activePlanByEquipment().get(equipment.getId());
        Long daysLeft = plan == null || plan.getNextDueDate() == null
                ? null
                : ChronoUnit.DAYS.between(LocalDate.now(),
                        plan.getNextDueDate());
        String pmState;
        String pmStateLabel;
        if (equipment.getStatus() == EquipmentStatus.SCRAPPED) {
            pmState = "SCRAPPED";
            pmStateLabel = "اسقاط‌شده";
        } else if (plan == null || plan.getNextDueDate() == null) {
            pmState = "NO_PLAN";
            pmStateLabel = "بدون برنامه PM";
        } else if (daysLeft < 0) {
            pmState = "OVERDUE";
            pmStateLabel = "PM معوق";
        } else if (daysLeft <= DUE_SOON_DAYS) {
            pmState = "DUE_SOON";
            pmStateLabel = "سررسید نزدیک";
        } else {
            pmState = "OK";
            pmStateLabel = "برنامه دارد";
        }
        List<WorkOrder> repairs = group.repairsByEquipment()
                .getOrDefault(equipment.getId(), List.of());
        LocalDateTime since12m = LocalDateTime.now().minusMonths(12);
        WorkOrder open = group.openPmByEquipment().get(equipment.getId());
        return new SameModelDtos.Member(equipment.getId(),
                equipment.getCode(), equipment.getName(),
                equipment.getSerialNo(), equipment.getStatus().name(),
                equipment.getStatus().label(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getName(),
                equipment.getResponsibleUser() == null ? null
                        : equipment.getResponsibleUser().getId(),
                equipment.getResponsibleUser() == null ? null
                        : equipment.getResponsibleUser().getFullName(),
                plan == null ? null : plan.getId(),
                plan == null ? null : plan.getIntervalValue(),
                plan == null ? null : plan.getNextDueDate(), daysLeft,
                pmState, pmStateLabel,
                open == null ? null : open.getWoNo(),
                (int) repairs.stream()
                        .filter(w -> !w.getOpenedAt().isBefore(since12m))
                        .count(),
                repairs.stream().map(WorkOrder::getOpenedAt)
                        .max(Comparator.naturalOrder()).orElse(null),
                group.partsCostByEquipment().getOrDefault(
                        equipment.getId(), BigDecimal.ZERO));
    }

    private List<SameModelDtos.RecentFailure> recentFailures(
            GroupData group, int limit) {
        Map<Long, BigDecimal> woCost = workOrderCosts();
        return group.members().stream()
                .flatMap(e -> group.repairsByEquipment()
                        .getOrDefault(e.getId(), List.of()).stream())
                .sorted(Comparator.comparing(WorkOrder::getOpenedAt)
                        .reversed())
                .limit(limit)
                .map(w -> new SameModelDtos.RecentFailure(w.getId(),
                        w.getWoNo(), w.getEquipment().getCode(),
                        w.getEquipment().getName(),
                        w.getFailureMode() == null ? null
                                : w.getFailureMode().getName(),
                        w.getFailureCause() == null ? null
                                : w.getFailureCause().getName(),
                        w.getStatus().name(), w.getOpenedAt(),
                        woCost.getOrDefault(w.getId(), BigDecimal.ZERO)))
                .toList();
    }

    private List<SameModelGroupAction> groupActions(GroupData group) {
        return actionRepository.findTop100ByOrderByCreatedAtDescIdDesc()
                .stream()
                .filter(a -> Objects.equals(
                        a.getManufacturer() == null ? null
                                : a.getManufacturer().getId(),
                        group.key().manufacturerId())
                        && normalizeModel(a.getModel())
                                .equals(group.key().normalizedModel())
                        && Objects.equals(
                                a.getCategory() == null ? null
                                        : a.getCategory().getId(),
                                group.key().categoryId()))
                .toList();
    }

    private SameModelGroupAction recordAction(GroupData group,
                                              SameModelActionType type,
                                              String title, String message,
                                              String summary,
                                              List<String> codes) {
        Equipment first = group.members().get(0);
        SameModelGroupAction action = new SameModelGroupAction();
        action.setActionType(type);
        action.setManufacturer(first.getManufacturer());
        action.setManufacturerName(first.getManufacturer() == null ? null
                : first.getManufacturer().getName());
        action.setModel(first.getModel().trim());
        action.setCategory(first.getCategory());
        action.setCategoryName(first.getCategory() == null ? null
                : first.getCategory().getName());
        action.setTitle(title);
        action.setMessage(message);
        action.setSummary(summary);
        action.setEquipmentCodes(String.join("، ", codes));
        action.setActor(currentUser());
        action.setCreatedAt(LocalDateTime.now());
        return actionRepository.save(action);
    }

    private SameModelDtos.ActionItem toActionItem(
            SameModelGroupAction action) {
        return new SameModelDtos.ActionItem(action.getId(),
                action.getActionType().name(),
                action.getActionType().label(),
                action.getManufacturer() == null ? null
                        : action.getManufacturer().getId(),
                action.getManufacturerName(), action.getModel(),
                action.getCategory() == null ? null
                        : action.getCategory().getId(),
                action.getCategoryName(), action.getTitle(),
                action.getMessage(), action.getSummary(),
                action.getEquipmentCodes(), action.getInAppCount(),
                action.getNoticeCount(),
                action.getActor() == null ? null
                        : action.getActor().getFullName(),
                action.getCreatedAt());
    }

    private SameModelDtos.NoticeLog toNoticeLog(NotificationLog log) {
        return new SameModelDtos.NoticeLog(log.getId(), log.getTriggerKey(),
                log.getRecipientName(), log.getDestination(),
                log.getChannel().name(), log.getStatus().name(),
                log.getMessage(), log.getCreatedAt());
    }

    private SameModelDtos.Preview preview(
            GroupData group, List<SameModelDtos.PreviewRow> rows) {
        int skip = (int) rows.stream()
                .filter(r -> "SKIP".equals(r.action())).count();
        return new SameModelDtos.Preview(toSummary(group), rows,
                rows.size() - skip, skip);
    }

    private static SameModelDtos.PreviewRow row(Equipment equipment,
                                                String action,
                                                String actionLabel,
                                                String reason) {
        return new SameModelDtos.PreviewRow(equipment.getId(),
                equipment.getCode(), equipment.getName(),
                equipment.getStatus().name(), equipment.getStatus().label(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getName(),
                action, actionLabel, reason);
    }

    private String groupLabel(GroupData group) {
        Equipment first = group.members().get(0);
        return (first.getManufacturer() == null ? ""
                : first.getManufacturer().getName() + " ")
                + first.getModel().trim()
                + (first.getCategory() == null ? ""
                        : " (" + first.getCategory().getName() + ")");
    }

    private String defaultAlertTitle(SameModelDtos.GroupSummary summary) {
        return "هشدار گروهی دستگاه‌های هم‌مدل "
                + (summary.manufacturerName() == null ? ""
                        : summary.manufacturerName() + " ")
                + summary.model();
    }

    private String defaultAlertMessage(SameModelDtos.GroupSummary summary) {
        return "برای " + summary.equipmentCount()
                + " دستگاه هم‌مدل «"
                + (summary.manufacturerName() == null ? ""
                        : summary.manufacturerName() + " ")
                + summary.model() + "» در بخش‌های "
                + String.join("، ", summary.locationNames())
                + " بررسی گروهی لازم است"
                + (summary.pmOverdue() > 0
                        ? "؛ PM " + summary.pmOverdue()
                                + " دستگاه معوق است"
                        : "")
                + (summary.recentFailures90d() > 0
                        ? " و در ۹۰ روز اخیر "
                                + summary.recentFailures90d()
                                + " خرابی ثبت شده است"
                        : "")
                + ". لطفاً دستگاه تحت مسئولیت خود را بررسی و نتیجه را "
                + "به سرپرست نت اعلام کنید. سامانه نگهدار سلامت";
    }

    // ---------- اکسل و کمکی ----------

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

    private static boolean contains(String value, String needle) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static WorkOrderPriority parsePriority(String value) {
        if (value == null || value.isBlank()) {
            return WorkOrderPriority.MEDIUM;
        }
        try {
            return WorkOrderPriority.valueOf(
                    value.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "اولویت دستور کار نامعتبر است: " + value);
        }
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
            throw new ForbiddenException("اقدام گروهی روی دستگاه‌های "
                    + "هم‌مدل فقط برای سرپرست نت و مدیر سیستم است.");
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
