package ir.negahdar.salamat.modules.contract.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.contract.model.Recall;
import ir.negahdar.salamat.modules.contract.model.RecallActionStatus;
import ir.negahdar.salamat.modules.contract.model.RecallEquipment;
import ir.negahdar.salamat.modules.contract.model.RecallEquipmentHistory;
import ir.negahdar.salamat.modules.contract.model.RecallSeverity;
import ir.negahdar.salamat.modules.contract.model.RecallSourceType;
import ir.negahdar.salamat.modules.contract.model.RecallStatus;
import ir.negahdar.salamat.modules.contract.repository.RecallEquipmentHistoryRepository;
import ir.negahdar.salamat.modules.contract.repository.RecallEquipmentRepository;
import ir.negahdar.salamat.modules.contract.repository.RecallRepository;
import ir.negahdar.salamat.modules.contract.web.RecallDtos;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatusHistory;
import ir.negahdar.salamat.modules.equipment.model.Manufacturer;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentStatusHistoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.ManufacturerRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.inventory.model.Part;
import ir.negahdar.salamat.modules.inventory.repository.PartEquipmentRepository;
import ir.negahdar.salamat.modules.inventory.repository.PartRepository;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderPartRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
 * فراخوان (Recall) دستگاه و قطعه (گام ۹).
 *
 * ثبت فراخوان فقط برای سرپرست نت و مدیر سیستم است؛ دستگاه‌های مشمول با
 * معیار اطلاعیه (سازنده، مدل، سریال یا بازه سریال، قطعه مصرف‌شده روی
 * دستور کار، یا افزودن دستی) خودکار تطبیق داده می‌شوند و مسئولان
 * دستگاه‌ها و سرپرست نت هم اعلان داخل برنامه می‌گیرند و هم از مسیر
 * یادآوری موجود (کانال و حالت تست تنظیمات یادآوری) ایمیل/پیامک.
 * وضعیت اقدام هر دستگاه را مسئول همان دستگاه یا سرپرست عوض می‌کند؛
 * «خارج از سرویس» دستگاه را متوقف و «برگشت به سرویس» آن را فعال
 * می‌کند. فراخوان وقتی بسته می‌شود که اقدام همه دستگاه‌ها تمام شده
 * باشد و تا آن وقت هشدار روی کارت و پرونده دستگاه می‌ماند.
 */
@Service
@Transactional
public class RecallServiceImpl implements RecallService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";

    private final RecallRepository recallRepository;
    private final RecallEquipmentRepository itemRepository;
    private final RecallEquipmentHistoryRepository historyRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentStatusHistoryRepository statusHistoryRepository;
    private final ManufacturerRepository manufacturerRepository;
    private final PartRepository partRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final PartEquipmentRepository partEquipmentRepository;
    private final UserRepository userRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final InAppNotificationService inAppNotificationService;
    private final ReminderService reminderService;

    public RecallServiceImpl(RecallRepository recallRepository,
                             RecallEquipmentRepository itemRepository,
                             RecallEquipmentHistoryRepository historyRepository,
                             EquipmentRepository equipmentRepository,
                             EquipmentStatusHistoryRepository statusHistoryRepository,
                             ManufacturerRepository manufacturerRepository,
                             PartRepository partRepository,
                             WorkOrderPartRepository workOrderPartRepository,
                             PartEquipmentRepository partEquipmentRepository,
                             UserRepository userRepository,
                             NotificationLogRepository notificationLogRepository,
                             InAppNotificationService inAppNotificationService,
                             ReminderService reminderService) {
        this.recallRepository = recallRepository;
        this.itemRepository = itemRepository;
        this.historyRepository = historyRepository;
        this.equipmentRepository = equipmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.manufacturerRepository = manufacturerRepository;
        this.partRepository = partRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.partEquipmentRepository = partEquipmentRepository;
        this.userRepository = userRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.reminderService = reminderService;
    }

    // ---------- خواندن ----------

    @Transactional(readOnly = true)
    @Override
    public List<RecallDtos.Summary> list(String status, String severity,
                                         String sourceType, String query) {
        Map<Long, List<RecallEquipment>> itemsByRecall = itemsByRecall();
        String q = query == null ? "" : query.trim().toLowerCase();
        return recallRepository.findAllByOrderByIssuedAtDescIdDesc().stream()
                .filter(r -> status == null || status.isBlank()
                        || r.getStatus().name().equalsIgnoreCase(status.trim()))
                .filter(r -> severity == null || severity.isBlank()
                        || r.getSeverity().name().equalsIgnoreCase(severity.trim()))
                .filter(r -> sourceType == null || sourceType.isBlank()
                        || r.getSourceType().name().equalsIgnoreCase(sourceType.trim()))
                .filter(r -> q.isEmpty()
                        || r.getReferenceNo().toLowerCase().contains(q)
                        || r.getTitle().toLowerCase().contains(q)
                        || (r.getModel() != null
                                && r.getModel().toLowerCase().contains(q)))
                .map(r -> toSummary(r, itemsByRecall.getOrDefault(r.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public RecallDtos.Detail get(Long recallId) {
        return toDetail(findRecall(recallId));
    }

    @Transactional(readOnly = true)
    @Override
    public RecallDtos.Options options() {
        return new RecallDtos.Options(
                manufacturerRepository.findAll().stream()
                        .map(m -> new RecallDtos.ManufacturerOption(
                                m.getId(), m.getName(), m.getCountry()))
                        .toList(),
                partRepository.findAll().stream()
                        .map(p -> new RecallDtos.PartOption(
                                p.getId(), p.getCode(), p.getName(),
                                p.getCurrentStock()))
                        .toList(),
                userRepository.findAll().stream()
                        .filter(User::isActive)
                        .map(u -> new RecallDtos.UserOption(u.getId(),
                                u.getFullName(),
                                u.getRole() == null ? null : u.getRole().getName()))
                        .toList(),
                equipmentRepository.findAll().stream()
                        .sorted(Comparator.comparing(Equipment::getCode))
                        .map(e -> new RecallDtos.EquipmentOption(e.getId(),
                                e.getCode(), e.getName(), e.getModel(),
                                e.getSerialNo(), e.getStatus().name()))
                        .toList());
    }

    @Transactional(readOnly = true)
    @Override
    public RecallDtos.EquipmentRecalls forEquipment(Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه یافت نشد: " + equipmentId));
        List<RecallEquipment> items =
                itemRepository.findByEquipmentIdOrderByIdDesc(equipment.getId());
        int open = 0;
        int openPending = 0;
        RecallSeverity highest = null;
        List<RecallDtos.EquipmentRecallItem> rows = new ArrayList<>();
        for (RecallEquipment item : items) {
            Recall recall = item.getRecall();
            boolean isOpen = recall.getStatus() == RecallStatus.OPEN;
            if (isOpen) {
                open++;
                if (!item.getActionStatus().isDone()) {
                    openPending++;
                }
                if (highest == null
                        || recall.getSeverity().rank() > highest.rank()) {
                    highest = recall.getSeverity();
                }
            }
            rows.add(new RecallDtos.EquipmentRecallItem(
                    recall.getId(), item.getId(), recall.getReferenceNo(),
                    recall.getTitle(), recall.getSeverity().name(),
                    recall.getSeverity().label(),
                    recall.getSourceType().label(), recall.getDeadline(),
                    isOverdue(recall), recall.getStatus().name(),
                    item.getActionStatus().name(),
                    item.getActionStatus().label(),
                    recall.getRequiredAction(),
                    responsibleName(item), item.getStatusChangedAt()));
        }
        return new RecallDtos.EquipmentRecalls(equipmentId, open, openPending,
                highest == null ? null : highest.name(), rows);
    }

    // ---------- تطبیق خودکار ----------

    @Transactional(readOnly = true)
    @Override
    public RecallDtos.Preview preview(RecallDtos.Criteria criteria) {
        List<Match> matches = match(criteria);
        List<RecallDtos.MatchItem> rows = matches.stream()
                .map(m -> new RecallDtos.MatchItem(
                        m.equipment().getId(), m.equipment().getCode(),
                        m.equipment().getName(), m.equipment().getModel(),
                        m.equipment().getSerialNo(),
                        m.equipment().getLocation() == null ? null
                                : m.equipment().getLocation().getName(),
                        m.equipment().getResponsibleUser() == null ? null
                                : m.equipment().getResponsibleUser().getFullName(),
                        m.equipment().getStatus().name(), m.reason()))
                .toList();
        return new RecallDtos.Preview(rows, matches.isEmpty()
                ? "هیچ دستگاه موجودی با این معیار مشمول نشد؛ معیار را بررسی کنید "
                        + "یا دستگاه را دستی اضافه کنید."
                : matches.size() + " دستگاه با این معیار مشمول فراخوان می‌شود.");
    }

    private record Match(Equipment equipment, String reason) {
    }

    /**
     * تطبیق معیار اطلاعیه با دستگاه‌های موجود (به‌جز اسقاط‌شده‌ها):
     * سازنده و مدل و سریال و قطعه با هم «و» می‌شوند، سریال مشخص و بازه
     * سریال با هم «یا» و دستگاه دستی به نتیجه اضافه می‌شود. دلیل مشمول
     * شدن هر دستگاه فارسی ثبت می‌شود تا در فهرست مشمول‌ها دیده شود.
     */
    private List<Match> match(RecallDtos.Criteria criteria) {
        if (criteria == null) {
            throw new IllegalArgumentException(
                    "معیار دستگاه یا قطعه مشمول الزامی است");
        }
        List<String> serialList = parseSerialList(criteria.serialNos());
        boolean hasSerialRange = notBlank(criteria.serialFrom())
                || notBlank(criteria.serialTo());
        if (hasSerialRange && !(notBlank(criteria.serialFrom())
                && notBlank(criteria.serialTo()))) {
            throw new IllegalArgumentException(
                    "بازه سریال باید هر دو سرش پر باشد (از سریال تا سریال)");
        }
        if (hasSerialRange && compareSerial(criteria.serialFrom(),
                criteria.serialTo()) > 0) {
            throw new IllegalArgumentException(
                    "سریال شروع بازه از سریال پایان بزرگ‌تر است");
        }
        boolean hasCriterion = criteria.manufacturerId() != null
                || notBlank(criteria.model())
                || !serialList.isEmpty() || hasSerialRange
                || criteria.partId() != null
                || (criteria.equipmentIds() != null
                        && !criteria.equipmentIds().isEmpty());
        if (!hasCriterion) {
            throw new IllegalArgumentException(
                    "دست‌کم یک معیار مشمول مشخص کنید: سازنده، مدل، سریال، "
                            + "بازه سریال، قطعه یا دستگاه دستی");
        }
        // قطعه مشمول: هم دستگاه‌هایی که قطعه روی دستور کارشان مصرف
        // شده و هم دستگاه‌های مرتبط قطعه در انبار (گام ۱۴).
        Set<Long> partEquipmentIds = null;
        Set<Long> consumedEquipmentIds = Set.of();
        if (criteria.partId() != null) {
            consumedEquipmentIds = new LinkedHashSet<>(
                    workOrderPartRepository.findEquipmentIdsByPartId(
                            criteria.partId()));
            partEquipmentIds = new LinkedHashSet<>(consumedEquipmentIds);
            partEquipmentIds.addAll(partEquipmentRepository
                    .findEquipmentIdsByPartId(criteria.partId()));
        }
        boolean hasAutoCriterion = criteria.manufacturerId() != null
                || notBlank(criteria.model()) || !serialList.isEmpty()
                || hasSerialRange || criteria.partId() != null;

        Map<Long, Match> result = new LinkedHashMap<>();
        if (hasAutoCriterion) {
            for (Equipment equipment : equipmentRepository.findAll()) {
                if (equipment.getStatus() == EquipmentStatus.SCRAPPED) {
                    continue;
                }
                List<String> reasons = new ArrayList<>();
                if (criteria.manufacturerId() != null) {
                    if (equipment.getManufacturer() == null
                            || !criteria.manufacturerId().equals(
                                    equipment.getManufacturer().getId())) {
                        continue;
                    }
                    reasons.add("سازنده " + equipment.getManufacturer().getName());
                }
                if (notBlank(criteria.model())) {
                    if (equipment.getModel() == null
                            || !normalize(equipment.getModel())
                                    .contains(normalize(criteria.model()))) {
                        continue;
                    }
                    reasons.add("مدل " + equipment.getModel());
                }
                if (!serialList.isEmpty() || hasSerialRange) {
                    String serial = equipment.getSerialNo();
                    if (serial == null || serial.isBlank()) {
                        continue;
                    }
                    boolean inList = serialList.stream().anyMatch(
                            s -> normalizeSerial(s).equals(normalizeSerial(serial)));
                    boolean inRange = hasSerialRange
                            && compareSerial(serial, criteria.serialFrom()) >= 0
                            && compareSerial(serial, criteria.serialTo()) <= 0;
                    if (!inList && !inRange) {
                        continue;
                    }
                    reasons.add(inList ? "سریال مشخص " + serial
                            : "سریال " + serial + " در بازه "
                                    + criteria.serialFrom().trim() + " تا "
                                    + criteria.serialTo().trim());
                }
                if (partEquipmentIds != null) {
                    if (!partEquipmentIds.contains(equipment.getId())) {
                        continue;
                    }
                    reasons.add(consumedEquipmentIds.contains(
                            equipment.getId())
                            ? "قطعه مشمول روی دستور کار این دستگاه مصرف شده است"
                            : "این دستگاه از دستگاه‌های مرتبط قطعه مشمول در انبار است");
                }
                result.put(equipment.getId(),
                        new Match(equipment, String.join("؛ ", reasons)));
            }
        }
        if (criteria.equipmentIds() != null) {
            for (Long equipmentId : criteria.equipmentIds()) {
                if (equipmentId == null || result.containsKey(equipmentId)) {
                    continue;
                }
                Equipment equipment = equipmentRepository.findById(equipmentId)
                        .orElseThrow(() -> new NotFoundException(
                                "دستگاه دستی یافت نشد: " + equipmentId));
                result.put(equipmentId,
                        new Match(equipment, "افزوده‌شده دستی"));
            }
        }
        return result.values().stream()
                .sorted(Comparator.comparing(m -> m.equipment().getCode()))
                .toList();
    }

    private static List<String> parseSerialList(String serialNos) {
        if (serialNos == null || serialNos.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(serialNos.split("[,،;\\n\\r]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase()
                .replaceAll("\\s+", " ");
    }

    /** نرمال‌سازی سریال برای مقایسه: ارقام فارسی/عربی به لاتین، حذف فاصله و خط تیره. */
    static String normalizeSerial(String serial) {
        if (serial == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (char c : serial.trim().toCharArray()) {
            if (c >= '۰' && c <= '۹') {
                out.append((char) ('0' + (c - '۰')));
            } else if (c >= '٠' && c <= '٩') {
                out.append((char) ('0' + (c - '٠')));
            } else if (Character.isLetterOrDigit(c)) {
                out.append(Character.toUpperCase(c));
            }
        }
        return out.toString();
    }

    /** مقایسه طبیعی سریال: بخش‌های عددی عددی مقایسه می‌شوند (HM-99 < HM-100). */
    static int compareSerial(String a, String b) {
        String x = normalizeSerial(a);
        String y = normalizeSerial(b);
        int i = 0;
        int j = 0;
        while (i < x.length() && j < y.length()) {
            char cx = x.charAt(i);
            char cy = y.charAt(j);
            if (Character.isDigit(cx) && Character.isDigit(cy)) {
                int startX = i;
                while (i < x.length() && Character.isDigit(x.charAt(i))) {
                    i++;
                }
                int startY = j;
                while (j < y.length() && Character.isDigit(y.charAt(j))) {
                    j++;
                }
                String numX = x.substring(startX, i).replaceFirst("^0+(?!$)", "");
                String numY = y.substring(startY, j).replaceFirst("^0+(?!$)", "");
                if (numX.length() != numY.length()) {
                    return Integer.compare(numX.length(), numY.length());
                }
                int cmp = numX.compareTo(numY);
                if (cmp != 0) {
                    return cmp;
                }
            } else {
                if (cx != cy) {
                    return Character.compare(cx, cy);
                }
                i++;
                j++;
            }
        }
        return Integer.compare(x.length() - i, y.length() - j);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankToNull(String value) {
        return notBlank(value) ? value.trim() : null;
    }

    // ---------- ثبت و ویرایش ----------

    @Override
    public RecallDtos.CreateResult create(RecallDtos.Create dto) {
        requireManage();
        if (recallRepository.existsByReferenceNoIgnoreCase(
                dto.referenceNo().trim())) {
            throw new ConflictException("فراخوانی با شماره اطلاعیه «"
                    + dto.referenceNo().trim() + "» قبلاً ثبت شده است");
        }
        List<Match> matches = match(dto.criteria());
        Recall recall = new Recall();
        recall.setReferenceNo(dto.referenceNo().trim());
        recall.setSourceType(parseEnum(RecallSourceType.class,
                dto.sourceType(), "منبع فراخوان"));
        recall.setSource(blankToNull(dto.source()));
        recall.setTitle(dto.title().trim());
        recall.setDescription(blankToNull(dto.description()));
        recall.setSeverity(parseEnum(RecallSeverity.class,
                dto.severity(), "شدت خطر"));
        recall.setRequiredAction(dto.requiredAction().trim());
        recall.setIssuedAt(dto.issuedDate() == null
                ? LocalDateTime.now() : dto.issuedDate().atStartOfDay());
        recall.setDeadline(dto.deadline());
        applyCriteria(recall, dto.criteria());
        recall.setStatus(RecallStatus.OPEN);
        recall.setCreatedBy(currentUser());
        recall.setCreatedAt(LocalDateTime.now());
        recall = recallRepository.save(recall);

        List<RecallEquipment> items = new ArrayList<>();
        for (Match match : matches) {
            items.add(addItem(recall, match.equipment(), match.reason()));
        }
        RecallDtos.NoticeSummary notice = notifyRecall(recall, items,
                "RECALL-NOTICE", false);
        return new RecallDtos.CreateResult(toDetail(recall), notice);
    }

    private void applyCriteria(Recall recall, RecallDtos.Criteria criteria) {
        recall.setManufacturer(criteria.manufacturerId() == null ? null
                : manufacturerRepository.findById(criteria.manufacturerId())
                        .orElseThrow(() -> new NotFoundException(
                                "سازنده یافت نشد: " + criteria.manufacturerId())));
        recall.setModel(blankToNull(criteria.model()));
        recall.setSerialNos(blankToNull(criteria.serialNos()));
        recall.setSerialFrom(blankToNull(criteria.serialFrom()));
        recall.setSerialTo(blankToNull(criteria.serialTo()));
        recall.setPart(criteria.partId() == null ? null
                : partRepository.findById(criteria.partId())
                        .orElseThrow(() -> new NotFoundException(
                                "قطعه یافت نشد: " + criteria.partId())));
        recall.setAffectedPartName(blankToNull(criteria.affectedPartName()));
    }

    private RecallDtos.Criteria criteriaOf(Recall recall) {
        return new RecallDtos.Criteria(
                recall.getManufacturer() == null ? null
                        : recall.getManufacturer().getId(),
                recall.getModel(), recall.getSerialNos(),
                recall.getSerialFrom(), recall.getSerialTo(),
                recall.getPart() == null ? null : recall.getPart().getId(),
                recall.getAffectedPartName(), List.of());
    }

    private RecallEquipment addItem(Recall recall, Equipment equipment,
                                    String reason) {
        RecallEquipment item = new RecallEquipment();
        item.setRecall(recall);
        item.setEquipment(equipment);
        item.setActionStatus(RecallActionStatus.IDENTIFIED);
        item.setResponsibleUser(equipment.getResponsibleUser());
        item.setMatchReason(reason);
        item.setIdentifiedAt(LocalDateTime.now());
        item.setStatusChangedAt(LocalDateTime.now());
        item.setStatusChangedBy(currentUser());
        item = itemRepository.save(item);
        addHistory(item, RecallActionStatus.IDENTIFIED,
                "دستگاه مشمول فراخوان شناسایی شد: " + reason);
        return item;
    }

    @Override
    public RecallDtos.Detail update(Long recallId, RecallDtos.Update dto) {
        requireManage();
        Recall recall = findRecall(recallId);
        if (recallRepository.existsByReferenceNoIgnoreCaseAndIdNot(
                dto.referenceNo().trim(), recallId)) {
            throw new ConflictException("فراخوانی با شماره اطلاعیه «"
                    + dto.referenceNo().trim() + "» قبلاً ثبت شده است");
        }
        recall.setReferenceNo(dto.referenceNo().trim());
        recall.setSourceType(parseEnum(RecallSourceType.class,
                dto.sourceType(), "منبع فراخوان"));
        recall.setSource(blankToNull(dto.source()));
        recall.setTitle(dto.title().trim());
        recall.setDescription(blankToNull(dto.description()));
        recall.setSeverity(parseEnum(RecallSeverity.class,
                dto.severity(), "شدت خطر"));
        recall.setRequiredAction(dto.requiredAction().trim());
        if (dto.issuedDate() != null) {
            recall.setIssuedAt(dto.issuedDate().atStartOfDay());
        }
        recall.setDeadline(dto.deadline());
        return toDetail(recallRepository.save(recall));
    }

    @Override
    public RecallDtos.CreateResult rematch(Long recallId) {
        requireManage();
        Recall recall = findRecall(recallId);
        requireOpen(recall, "تطبیق دوباره");
        Set<Long> existing = itemRepository.findByRecallIdOrderByIdAsc(recallId)
                .stream().map(i -> i.getEquipment().getId())
                .collect(Collectors.toSet());
        List<RecallEquipment> added = new ArrayList<>();
        for (Match match : match(criteriaOf(recall))) {
            if (!existing.contains(match.equipment().getId())) {
                added.add(addItem(recall, match.equipment(), match.reason()));
            }
        }
        RecallDtos.NoticeSummary notice = added.isEmpty()
                ? new RecallDtos.NoticeSummary(0, 0, Map.of(),
                        "دستگاه تازه‌ای مشمول نشد؛ اطلاع‌رسانی تازه‌ای انجام نشد.")
                : notifyRecall(recall, added,
                        "RECALL-REMATCH-" + System.currentTimeMillis(), false);
        return new RecallDtos.CreateResult(toDetail(recall), notice);
    }

    @Override
    public RecallDtos.Detail addEquipment(Long recallId,
                                          RecallDtos.AddEquipment dto) {
        requireManage();
        Recall recall = findRecall(recallId);
        requireOpen(recall, "افزودن دستگاه");
        Equipment equipment = equipmentRepository.findById(dto.equipmentId())
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه یافت نشد: " + dto.equipmentId()));
        if (itemRepository.findByRecallIdAndEquipmentId(
                recallId, equipment.getId()).isPresent()) {
            throw new ConflictException("دستگاه «" + equipment.getCode()
                    + "» از قبل در فهرست مشمول‌های این فراخوان است");
        }
        RecallEquipment item = addItem(recall, equipment, "افزوده‌شده دستی");
        if (dto.responsibleUserId() != null) {
            item.setResponsibleUser(findUser(dto.responsibleUserId()));
            itemRepository.save(item);
        }
        notifyRecall(recall, List.of(item),
                "RECALL-ADD-" + item.getId(), false);
        return toDetail(recall);
    }

    @Override
    public RecallDtos.Detail removeEquipment(Long recallId, Long itemId) {
        requireManage();
        Recall recall = findRecall(recallId);
        requireOpen(recall, "حذف دستگاه از فراخوان");
        RecallEquipment item = findItem(recallId, itemId);
        if (item.getActionStatus().isDone()) {
            throw new ConflictException("اقدام روی دستگاه «"
                    + item.getEquipment().getCode()
                    + "» تمام شده است و از فراخوان حذف نمی‌شود؛ "
                    + "سابقه‌اش باید بماند");
        }
        historyRepository.deleteByRecallEquipmentId(item.getId());
        itemRepository.delete(item);
        return toDetail(recall);
    }

    // ---------- وضعیت اقدام هر دستگاه ----------

    @Override
    public RecallDtos.Detail updateAction(Long recallId, Long itemId,
                                          RecallDtos.ActionUpdate dto) {
        Recall recall = findRecall(recallId);
        requireOpen(recall, "تغییر وضعیت اقدام");
        RecallEquipment item = findItem(recallId, itemId);
        User actor = currentUser();
        boolean manage = canManage();
        boolean responsible = actor != null
                && ((item.getResponsibleUser() != null
                        && actor.getId().equals(item.getResponsibleUser().getId()))
                || (item.getEquipment().getResponsibleUser() != null
                        && actor.getId().equals(item.getEquipment()
                                .getResponsibleUser().getId())));
        if (!manage && !responsible) {
            throw new ForbiddenException(
                    "تغییر وضعیت اقدام فراخوان فقط برای مسئول همان دستگاه "
                            + "و سرپرست نت است.");
        }
        RecallActionStatus next = parseEnum(RecallActionStatus.class,
                dto.actionStatus(), "وضعیت اقدام");
        RecallActionStatus current = item.getActionStatus();
        if (next != current) {
            validateTransition(current, next, manage, item);
        }
        if (dto.responsibleUserId() != null) {
            if (!manage) {
                throw new ForbiddenException(
                        "تغییر مسئول پیگیری فراخوان فقط برای سرپرست نت است.");
            }
            item.setResponsibleUser(findUser(dto.responsibleUserId()));
        }
        item.setActionStatus(next);
        item.setStatusChangedAt(LocalDateTime.now());
        item.setStatusChangedBy(actor);
        if (notBlank(dto.note())) {
            item.setNote(dto.note().trim());
        }
        itemRepository.save(item);
        if (next != current) {
            addHistory(item, next, blankToNull(dto.note()));
            applyEquipmentStatus(item, next, actor);
            notifyStatusChange(recall, item, actor);
        }
        return toDetail(recall);
    }

    private void validateTransition(RecallActionStatus current,
                                    RecallActionStatus next, boolean manage,
                                    RecallEquipment item) {
        boolean allowed = switch (current) {
            case IDENTIFIED -> next == RecallActionStatus.OUT_OF_SERVICE
                    || next == RecallActionStatus.CORRECTED;
            case OUT_OF_SERVICE -> next == RecallActionStatus.CORRECTED
                    || next == RecallActionStatus.IDENTIFIED;
            case CORRECTED -> next == RecallActionStatus.RETURNED_TO_SERVICE
                    || next == RecallActionStatus.OUT_OF_SERVICE;
            case RETURNED_TO_SERVICE -> next == RecallActionStatus.IDENTIFIED;
        };
        if (!allowed) {
            throw new ConflictException("دستگاه «"
                    + item.getEquipment().getCode() + "» از وضعیت «"
                    + current.label() + "» مستقیم به «" + next.label()
                    + "» نمی‌رود"
                    + (next == RecallActionStatus.RETURNED_TO_SERVICE
                            ? "؛ اول باید اصلاح‌شده ثبت شود" : ""));
        }
        if (current == RecallActionStatus.RETURNED_TO_SERVICE && !manage) {
            throw new ForbiddenException(
                    "برگرداندن دستگاه برگشت‌به‌سرویس به وضعیت شناسایی‌شده "
                            + "فقط برای سرپرست نت است.");
        }
    }

    /** خروج از سرویس دستگاه را متوقف و برگشت به سرویس آن را فعال می‌کند. */
    private void applyEquipmentStatus(RecallEquipment item,
                                      RecallActionStatus next, User actor) {
        Equipment equipment = item.getEquipment();
        EquipmentStatus target = null;
        String note = null;
        if (next == RecallActionStatus.OUT_OF_SERVICE
                && equipment.getStatus() != EquipmentStatus.SCRAPPED
                && equipment.getStatus() != EquipmentStatus.STOPPED) {
            target = EquipmentStatus.STOPPED;
            note = "خارج از سرویس به دلیل فراخوان "
                    + item.getRecall().getReferenceNo();
        } else if (next == RecallActionStatus.RETURNED_TO_SERVICE
                && equipment.getStatus() == EquipmentStatus.STOPPED) {
            target = EquipmentStatus.ACTIVE;
            note = "برگشت به سرویس پس از اصلاح فراخوان "
                    + item.getRecall().getReferenceNo();
        }
        if (target == null) {
            return;
        }
        equipment.setStatus(target);
        equipmentRepository.save(equipment);
        EquipmentStatusHistory history = new EquipmentStatusHistory();
        history.setEquipment(equipment);
        history.setStatus(target);
        history.setChangedBy(actor);
        history.setChangedAt(LocalDateTime.now());
        history.setNote(note);
        statusHistoryRepository.save(history);
    }

    private void addHistory(RecallEquipment item, RecallActionStatus status,
                            String note) {
        RecallEquipmentHistory history = new RecallEquipmentHistory();
        history.setRecallEquipment(item);
        history.setActionStatus(status);
        history.setChangedBy(currentUser());
        history.setChangedAt(LocalDateTime.now());
        history.setNote(note);
        historyRepository.save(history);
    }

    // ---------- بستن و باز کردن ----------

    @Override
    public RecallDtos.Detail close(Long recallId, RecallDtos.CloseRequest dto) {
        requireManage();
        Recall recall = findRecall(recallId);
        if (recall.getStatus() == RecallStatus.CLOSED) {
            throw new ConflictException("این فراخوان قبلاً بسته شده است");
        }
        List<RecallEquipment> pending = itemRepository
                .findByRecallIdOrderByIdAsc(recallId).stream()
                .filter(i -> !i.getActionStatus().isDone())
                .toList();
        if (!pending.isEmpty()) {
            String codes = pending.stream()
                    .map(i -> i.getEquipment().getCode() + " ("
                            + i.getActionStatus().label() + ")")
                    .collect(Collectors.joining("، "));
            throw new ConflictException(
                    "فراخوان بسته نمی‌شود؛ اقدام روی این دستگاه‌ها تمام نشده "
                            + "است: " + codes);
        }
        recall.setStatus(RecallStatus.CLOSED);
        recall.setClosedBy(currentUser());
        recall.setClosedAt(LocalDateTime.now());
        recall.setCloseNote(dto == null ? null : blankToNull(dto.note()));
        recallRepository.save(recall);
        List<RecallEquipment> items =
                itemRepository.findByRecallIdOrderByIdAsc(recallId);
        Set<Long> targets = recipientIds(items);
        inAppNotificationService.notifyRecall(targets,
                "فراخوان بسته شد: " + recall.getTitle(),
                "فراخوان اطلاعیه " + recall.getReferenceNo()
                        + " بسته شد و هشدار دستگاه‌های مشمول برداشته شد.",
                recall.getId());
        return toDetail(recall);
    }

    @Override
    public RecallDtos.Detail reopen(Long recallId) {
        requireManage();
        Recall recall = findRecall(recallId);
        if (recall.getStatus() == RecallStatus.OPEN) {
            throw new ConflictException("این فراخوان از قبل باز است");
        }
        recall.setStatus(RecallStatus.OPEN);
        recall.setClosedBy(null);
        recall.setClosedAt(null);
        recall.setCloseNote(null);
        return toDetail(recallRepository.save(recall));
    }

    @Override
    public RecallDtos.CreateResult notifyAgain(Long recallId) {
        requireManage();
        Recall recall = findRecall(recallId);
        requireOpen(recall, "اطلاع‌رسانی دوباره");
        List<RecallEquipment> pending = itemRepository
                .findByRecallIdOrderByIdAsc(recallId).stream()
                .filter(i -> i.getActionStatus()
                        != RecallActionStatus.RETURNED_TO_SERVICE)
                .toList();
        RecallDtos.NoticeSummary notice = notifyRecall(recall, pending,
                "RECALL-RESEND-" + System.currentTimeMillis(), true);
        return new RecallDtos.CreateResult(toDetail(recall), notice);
    }

    // ---------- اطلاع‌رسانی ----------

    /** مسئولان دستگاه‌های داده‌شده + سرپرست‌های نت. */
    private Set<Long> recipientIds(List<RecallEquipment> items) {
        Set<Long> ids = new LinkedHashSet<>();
        for (RecallEquipment item : items) {
            User responsible = item.getResponsibleUser() != null
                    ? item.getResponsibleUser()
                    : item.getEquipment().getResponsibleUser();
            if (responsible != null) {
                ids.add(responsible.getId());
            }
        }
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            ids.add(supervisor.getId());
        }
        return ids;
    }

    /**
     * اطلاع فراخوان به مسئولان دستگاه‌ها و سرپرست نت: اعلان داخل برنامه
     * همیشه، و ایمیل/پیامک از مسیر یادآوری موجود با کانال و حالت تست
     * تنظیمات یادآوری سررسید. نتیجه در پاسخ ثبت فراخوان گزارش می‌شود.
     */
    private RecallDtos.NoticeSummary notifyRecall(Recall recall,
                                                  List<RecallEquipment> items,
                                                  String triggerKey,
                                                  boolean resend) {
        Set<Long> targetIds = recipientIds(items);
        String codes = items.stream()
                .map(i -> i.getEquipment().getCode())
                .collect(Collectors.joining("، "));
        String deadlineText = recall.getDeadline() == null ? "بدون مهلت"
                : JalaliDate.format(recall.getDeadline());
        String title = (resend ? "یادآوری فراخوان: " : "فراخوان دستگاه: ")
                + recall.getTitle();
        String message = "فراخوان " + recall.getSourceType().label()
                + " (اطلاعیه " + recall.getReferenceNo() + "، شدت خطر "
                + recall.getSeverity().label() + "): " + recall.getTitle()
                + ". دستگاه‌های مشمول: "
                + (codes.isEmpty() ? "—" : codes)
                + ". اقدام لازم: " + recall.getRequiredAction()
                + ". مهلت اقدام: " + deadlineText + ".";
        int inApp = inAppNotificationService.notifyRecall(
                targetIds, title, message, recall.getId());
        List<User> recipients = targetIds.stream()
                .map(id -> userRepository.findById(id).orElse(null))
                .filter(u -> u != null && u.isActive())
                .toList();
        List<ReminderDtos.LogResponse> logs = reminderService.sendRecallNotice(
                recall, recipients,
                "فراخوان دستگاه — نگهدار سلامت", message, triggerKey);
        Map<String, Long> byStatus = logs.stream().collect(
                Collectors.groupingBy(ReminderDtos.LogResponse::status,
                        LinkedHashMap::new, Collectors.counting()));
        String summary = "اعلان داخل برنامه برای " + inApp + " نفر ساخته شد؛ "
                + logs.size() + " لاگ ایمیل/پیامک از مسیر یادآوری ثبت شد"
                + (byStatus.isEmpty() ? "."
                        : " (" + byStatus.entrySet().stream()
                                .map(e -> e.getKey() + ": " + e.getValue())
                                .collect(Collectors.joining("، ")) + ").");
        return new RecallDtos.NoticeSummary(inApp, logs.size(), byStatus,
                summary);
    }

    /** اعلان داخل برنامه تغییر وضعیت اقدام به سرپرست و مسئول دستگاه. */
    private void notifyStatusChange(Recall recall, RecallEquipment item,
                                    User actor) {
        Set<Long> targets = recipientIds(List.of(item));
        if (actor != null) {
            targets.remove(actor.getId());
        }
        if (targets.isEmpty()) {
            return;
        }
        inAppNotificationService.notifyRecall(targets,
                "وضعیت فراخوان «" + item.getEquipment().getCode() + "»: "
                        + item.getActionStatus().label(),
                "دستگاه " + item.getEquipment().getName() + " ("
                        + item.getEquipment().getCode() + ") در فراخوان "
                        + recall.getReferenceNo() + " به وضعیت «"
                        + item.getActionStatus().label() + "» رفت"
                        + (actor == null ? "."
                                : " (ثبت‌کننده: " + actor.getFullName() + ")."),
                recall.getId());
    }

    // ---------- گزارش و اکسل ----------

    @Transactional(readOnly = true)
    @Override
    public RecallDtos.Report report() {
        Map<Long, List<RecallEquipment>> itemsByRecall = itemsByRecall();
        List<Recall> recalls = recallRepository
                .findAllByOrderByIssuedAtDescIdDesc();
        List<RecallDtos.Summary> openList = new ArrayList<>();
        List<RecallDtos.Summary> overdueList = new ArrayList<>();
        Map<String, Long> openBySeverity = new LinkedHashMap<>();
        Map<String, Long> openBySource = new LinkedHashMap<>();
        Map<String, Long> byAction = new LinkedHashMap<>();
        for (RecallActionStatus status : RecallActionStatus.values()) {
            byAction.put(status.name(), 0L);
        }
        long pendingEquipment = 0;
        long outOfService = 0;
        long dueWithin7 = 0;
        LocalDate today = LocalDate.now();
        for (Recall recall : recalls) {
            List<RecallEquipment> items =
                    itemsByRecall.getOrDefault(recall.getId(), List.of());
            if (recall.getStatus() != RecallStatus.OPEN) {
                continue;
            }
            RecallDtos.Summary summary = toSummary(recall, items);
            openList.add(summary);
            if (summary.overdue()) {
                overdueList.add(summary);
            }
            if (recall.getDeadline() != null
                    && !recall.getDeadline().isBefore(today)
                    && !recall.getDeadline().isAfter(today.plusDays(7))) {
                dueWithin7++;
            }
            openBySeverity.merge(recall.getSeverity().name(), 1L, Long::sum);
            openBySource.merge(recall.getSourceType().name(), 1L, Long::sum);
            for (RecallEquipment item : items) {
                byAction.merge(item.getActionStatus().name(), 1L, Long::sum);
                if (!item.getActionStatus().isDone()) {
                    pendingEquipment++;
                }
                if (item.getActionStatus()
                        == RecallActionStatus.OUT_OF_SERVICE) {
                    outOfService++;
                }
            }
        }
        return new RecallDtos.Report(
                recalls.size(), openList.size(),
                recalls.size() - openList.size(), overdueList.size(),
                dueWithin7, pendingEquipment, outOfService,
                openBySeverity, openBySource, byAction,
                openList, overdueList);
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] reportExcel() {
        RecallDtos.Report report = report();
        Map<Long, List<RecallEquipment>> itemsByRecall = itemsByRecall();
        List<Recall> recalls = recallRepository
                .findAllByOrderByIssuedAtDescIdDesc();
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = workbook.createSheet("خلاصه");
            summary.setRightToLeft(true);
            writeRow(summary, 0, header, "شاخص", "مقدار");
            int r = 1;
            r = writeRow(summary, r, null, "کل فراخوان‌ها",
                    String.valueOf(report.totalRecalls()));
            r = writeRow(summary, r, null, "فراخوان باز",
                    String.valueOf(report.openRecalls()));
            r = writeRow(summary, r, null, "فراخوان بسته‌شده",
                    String.valueOf(report.closedRecalls()));
            r = writeRow(summary, r, null, "فراخوان باز معوق (مهلت گذشته)",
                    String.valueOf(report.overdueOpenRecalls()));
            r = writeRow(summary, r, null, "مهلت در ۷ روز آینده",
                    String.valueOf(report.dueWithin7Days()));
            r = writeRow(summary, r, null, "دستگاه مشمول تمام‌نشده",
                    String.valueOf(report.pendingEquipment()));
            r = writeRow(summary, r, null, "دستگاه خارج از سرویس به دلیل فراخوان",
                    String.valueOf(report.outOfServiceEquipment()));
            for (RecallSeverity severity : RecallSeverity.values()) {
                r = writeRow(summary, r, null,
                        "فراخوان باز با شدت خطر " + severity.label(),
                        String.valueOf(report.openBySeverity()
                                .getOrDefault(severity.name(), 0L)));
            }
            for (RecallSourceType source : RecallSourceType.values()) {
                r = writeRow(summary, r, null,
                        "فراخوان باز از منبع " + source.label(),
                        String.valueOf(report.openBySource()
                                .getOrDefault(source.name(), 0L)));
            }
            for (RecallActionStatus status : RecallActionStatus.values()) {
                r = writeRow(summary, r, null,
                        "دستگاه مشمول فراخوان باز: " + status.label(),
                        String.valueOf(report.equipmentByActionStatus()
                                .getOrDefault(status.name(), 0L)));
            }
            autoSize(summary, 2);

            Sheet open = workbook.createSheet("فراخوان‌های باز");
            open.setRightToLeft(true);
            writeRecallHeader(open, header);
            r = 1;
            for (Recall recall : recalls) {
                if (recall.getStatus() == RecallStatus.OPEN) {
                    r = writeRecallRow(open, r, recall,
                            itemsByRecall.getOrDefault(recall.getId(),
                                    List.of()));
                }
            }
            autoSize(open, 12);

            Sheet all = workbook.createSheet("همه فراخوان‌ها");
            all.setRightToLeft(true);
            writeRecallHeader(all, header);
            r = 1;
            for (Recall recall : recalls) {
                r = writeRecallRow(all, r, recall,
                        itemsByRecall.getOrDefault(recall.getId(), List.of()));
            }
            autoSize(all, 12);

            Sheet equipment = workbook.createSheet("دستگاه‌های مشمول");
            equipment.setRightToLeft(true);
            writeRow(equipment, 0, header, "شماره اطلاعیه", "عنوان فراخوان",
                    "شدت خطر", "مهلت اقدام", "کد دستگاه", "نام دستگاه",
                    "مدل", "سریال", "محل", "وضعیت اقدام", "مسئول پیگیری",
                    "تاریخ آخرین تغییر", "دلیل مشمول شدن");
            r = 1;
            for (Recall recall : recalls) {
                for (RecallEquipment item : itemsByRecall.getOrDefault(
                        recall.getId(), List.of())) {
                    Equipment e = item.getEquipment();
                    r = writeRow(equipment, r, null,
                            recall.getReferenceNo(), recall.getTitle(),
                            recall.getSeverity().label(),
                            recall.getDeadline() == null ? ""
                                    : JalaliDate.format(recall.getDeadline()),
                            e.getCode(), e.getName(),
                            nullToEmpty(e.getModel()),
                            nullToEmpty(e.getSerialNo()),
                            e.getLocation() == null ? ""
                                    : e.getLocation().getName(),
                            item.getActionStatus().label(),
                            nullToEmpty(responsibleName(item)),
                            JalaliDate.format(
                                    item.getStatusChangedAt().toLocalDate()),
                            nullToEmpty(item.getMatchReason()));
                }
            }
            autoSize(equipment, 13);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "ساخت فایل اکسل گزارش فراخوان ممکن نشد", ex);
        }
    }

    private void writeRecallHeader(Sheet sheet, CellStyle header) {
        writeRow(sheet, 0, header, "شماره اطلاعیه", "منبع", "عنوان",
                "شدت خطر", "وضعیت", "تاریخ اطلاعیه", "مهلت اقدام",
                "معوق", "دستگاه مشمول", "تمام‌نشده", "اقدام لازم",
                "مدل/قطعه مشمول");
    }

    private int writeRecallRow(Sheet sheet, int rowIndex, Recall recall,
                               List<RecallEquipment> items) {
        long pending = items.stream()
                .filter(i -> !i.getActionStatus().isDone()).count();
        String scope = recall.getPart() != null
                ? "قطعه: " + recall.getPart().getName()
                : notBlank(recall.getAffectedPartName())
                        ? "قطعه: " + recall.getAffectedPartName()
                        : nullToEmpty(recall.getModel());
        return writeRow(sheet, rowIndex, null,
                recall.getReferenceNo(), recall.getSourceType().label(),
                recall.getTitle(), recall.getSeverity().label(),
                recall.getStatus().label(),
                JalaliDate.format(recall.getIssuedAt().toLocalDate()),
                recall.getDeadline() == null ? ""
                        : JalaliDate.format(recall.getDeadline()),
                isOverdue(recall) ? "بله" : "نه",
                String.valueOf(items.size()), String.valueOf(pending),
                nullToEmpty(recall.getRequiredAction()), scope);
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
                         String... values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(values[i] == null ? "" : values[i]);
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

    // ---------- نگاشت و کمک‌کننده‌ها ----------

    private Map<Long, List<RecallEquipment>> itemsByRecall() {
        Map<Long, List<RecallEquipment>> map = new LinkedHashMap<>();
        for (RecallEquipment item : itemRepository.findAll()) {
            map.computeIfAbsent(item.getRecall().getId(),
                    k -> new ArrayList<>()).add(item);
        }
        return map;
    }

    private RecallDtos.Detail toDetail(Recall recall) {
        List<RecallEquipment> items =
                itemRepository.findByRecallIdOrderByIdAsc(recall.getId());
        List<RecallDtos.EquipmentItem> rows = items.stream()
                .map(this::toEquipmentItem).toList();
        List<RecallDtos.NoticeLog> logs = notificationLogRepository
                .findTop50ByRecallIdOrderByCreatedAtDescIdDesc(recall.getId())
                .stream().map(this::toNoticeLog).toList();
        return new RecallDtos.Detail(toSummary(recall, items), rows, logs,
                canManage());
    }

    private RecallDtos.NoticeLog toNoticeLog(NotificationLog log) {
        return new RecallDtos.NoticeLog(log.getId(), log.getTriggerKey(),
                log.getRecipientName(), log.getDestination(),
                log.getChannel().name(), log.getStatus().name(),
                log.getErrorMessage(), log.getCreatedAt());
    }

    private RecallDtos.EquipmentItem toEquipmentItem(RecallEquipment item) {
        Equipment e = item.getEquipment();
        List<RecallDtos.HistoryItem> history = historyRepository
                .findByRecallEquipmentIdOrderByChangedAtAscIdAsc(item.getId())
                .stream()
                .map(h -> new RecallDtos.HistoryItem(h.getId(),
                        h.getActionStatus().name(),
                        h.getActionStatus().label(),
                        h.getChangedBy() == null ? null
                                : h.getChangedBy().getFullName(),
                        h.getChangedAt(), h.getNote()))
                .toList();
        return new RecallDtos.EquipmentItem(
                item.getId(), e.getId(), e.getCode(), e.getName(),
                e.getModel(), e.getSerialNo(),
                e.getLocation() == null ? null : e.getLocation().getName(),
                e.getStatus().name(),
                item.getActionStatus().name(),
                item.getActionStatus().label(),
                item.getResponsibleUser() == null ? null
                        : item.getResponsibleUser().getId(),
                responsibleName(item), item.getMatchReason(),
                item.getIdentifiedAt(), item.getStatusChangedAt(),
                item.getStatusChangedBy() == null ? null
                        : item.getStatusChangedBy().getFullName(),
                item.getNote(),
                item.getWorkOrder() == null ? null
                        : item.getWorkOrder().getId(),
                history);
    }

    private String responsibleName(RecallEquipment item) {
        if (item.getResponsibleUser() != null) {
            return item.getResponsibleUser().getFullName();
        }
        return item.getEquipment().getResponsibleUser() == null ? null
                : item.getEquipment().getResponsibleUser().getFullName();
    }

    private RecallDtos.Summary toSummary(Recall recall,
                                         List<RecallEquipment> items) {
        Map<RecallActionStatus, Long> counts = new EnumMap<>(
                RecallActionStatus.class);
        for (RecallEquipment item : items) {
            counts.merge(item.getActionStatus(), 1L, Long::sum);
        }
        Long daysLeft = recall.getDeadline() == null ? null
                : ChronoUnit.DAYS.between(LocalDate.now(),
                        recall.getDeadline());
        int pending = (int) items.stream()
                .filter(i -> !i.getActionStatus().isDone()).count();
        return new RecallDtos.Summary(
                recall.getId(), recall.getReferenceNo(),
                recall.getSourceType().name(), recall.getSourceType().label(),
                recall.getSource(),
                recall.getManufacturer() == null ? null
                        : recall.getManufacturer().getId(),
                recall.getManufacturer() == null ? null
                        : recall.getManufacturer().getName(),
                recall.getModel(), recall.getSerialNos(),
                recall.getSerialFrom(), recall.getSerialTo(),
                recall.getPart() == null ? null : recall.getPart().getId(),
                recall.getPart() == null ? null : recall.getPart().getName(),
                recall.getAffectedPartName(),
                recall.getTitle(), recall.getDescription(),
                recall.getSeverity().name(), recall.getSeverity().label(),
                recall.getRequiredAction(), recall.getIssuedAt(),
                recall.getDeadline(),
                recall.getStatus().name(), recall.getStatus().label(),
                isOverdue(recall), daysLeft,
                items.size(),
                counts.getOrDefault(RecallActionStatus.IDENTIFIED, 0L).intValue(),
                counts.getOrDefault(RecallActionStatus.OUT_OF_SERVICE, 0L).intValue(),
                counts.getOrDefault(RecallActionStatus.CORRECTED, 0L).intValue(),
                counts.getOrDefault(RecallActionStatus.RETURNED_TO_SERVICE, 0L).intValue(),
                pending,
                recall.getCreatedBy() == null ? null
                        : recall.getCreatedBy().getFullName(),
                recall.getCreatedAt(),
                recall.getClosedBy() == null ? null
                        : recall.getClosedBy().getFullName(),
                recall.getClosedAt(), recall.getCloseNote());
    }

    private boolean isOverdue(Recall recall) {
        return recall.getStatus() == RecallStatus.OPEN
                && recall.getDeadline() != null
                && recall.getDeadline().isBefore(LocalDate.now());
    }

    private Recall findRecall(Long recallId) {
        return recallRepository.findById(recallId)
                .orElseThrow(() -> new NotFoundException(
                        "فراخوان یافت نشد: " + recallId));
    }

    private RecallEquipment findItem(Long recallId, Long itemId) {
        RecallEquipment item = itemRepository.findById(itemId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه مشمول یافت نشد: " + itemId));
        if (!item.getRecall().getId().equals(recallId)) {
            throw new NotFoundException(
                    "این دستگاه در این فراخوان نیست: " + itemId);
        }
        return item;
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(
                        "کاربر یافت نشد: " + userId));
    }

    private void requireOpen(Recall recall, String action) {
        if (recall.getStatus() == RecallStatus.CLOSED) {
            throw new ConflictException("فراخوان بسته شده است و " + action
                    + " روی آن ممکن نیست؛ اول آن را باز کنید");
        }
    }

    private boolean canManage() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> MANAGE_AUTHORITIES.contains(a.getAuthority()));
    }

    private void requireManage() {
        if (!canManage()) {
            throw new ForbiddenException(
                    "ثبت و مدیریت فراخوان فقط برای سرپرست نت و مدیر سیستم است.");
        }
    }

    private User currentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof AppUserDetails details) {
            return userRepository.findById(details.getUserId()).orElse(null);
        }
        return null;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value,
                                                   String label) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (Exception ex) {
            throw new IllegalArgumentException(label + " نامعتبر است: " + value);
        }
    }
}
