package ir.negahdar.salamat.modules.inventory.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.inventory.model.InventoryTransaction;
import ir.negahdar.salamat.modules.inventory.model.InventoryTransactionType;
import ir.negahdar.salamat.modules.inventory.model.Part;
import ir.negahdar.salamat.modules.inventory.model.PartEquipment;
import ir.negahdar.salamat.modules.inventory.model.PartOrderStatus;
import ir.negahdar.salamat.modules.inventory.model.PartPurchaseOrder;
import ir.negahdar.salamat.modules.inventory.repository.InventoryTransactionRepository;
import ir.negahdar.salamat.modules.inventory.repository.PartEquipmentRepository;
import ir.negahdar.salamat.modules.inventory.repository.PartPurchaseOrderRepository;
import ir.negahdar.salamat.modules.inventory.repository.PartRepository;
import ir.negahdar.salamat.modules.inventory.web.InventoryDtos;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.service.ReminderServiceImpl;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPart;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderPartRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
 * انبار قطعات کامل (گام ۱۴).
 *
 * قطعه کد یکتا (خالی یعنی خودکار)، دسته، سازنده و مدل سازگار و
 * دستگاه‌های مرتبط، واحد، محل انبار، قیمت خرید و میانگین قیمت موزون
 * و حداقل موجودی دارد. موجودی فقط از گردش انبار عوض می‌شود: ورود
 * خرید (مستقیم یا تحویل سفارش)، مصرف روی دستور کار، برگشت قطعه
 * مصرف‌نشده و تعدیل انبارگردانی با دلیل؛ هر حرکت با کاربر، تاریخ و
 * موجودی پس از حرکت سابقه می‌گیرد و موجودی منفی ممکن نیست. سفارش
 * خرید با تأمین‌کننده و تاریخ مورد انتظار و وضعیت ثبت‌شده تا تحویل
 * کامل و لغو گردش می‌کند و تحویلش موجودی و میانگین قیمت را به‌روز
 * می‌کند. مصرف روی دستور کار هزینه قطعه را با میانگین قیمت همان
 * لحظه روی دستور کار و دستگاه ثبت می‌کند و برگشت هزینه خالص را کم
 * می‌کند. وقتی موجودی از حداقل پایین‌تر می‌رود (یا حداقل بالاتر از
 * موجودی گذاشته می‌شود) همان لحظه به مسئول انبار و سرپرست نت اعلان
 * داخل برنامه و ایمیل/پیامک از مسیر یادآوری می‌رود و اجرای روزانه
 * یادآوری هم قطعات زیر حداقل را با تکرار تنظیمات یادآوری پیگیری
 * می‌کند، بدون ارسال تکراری بی‌معنا و با لاگ.
 */
@Service
@Transactional
public class InventoryServiceImpl implements InventoryService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "inventory:manage",
            "work_order:manage");
    private static final Set<String> OPERATE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "inventory:manage",
            "work_order:manage", "work_order:execute");
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";
    private static final List<String> DEFAULT_CATEGORIES = List.of(
            "مصرفی تنفسی", "مصرفی عمومی", "الکترونیکی", "مکانیکی",
            "باتری و منبع تغذیه", "سنسور و کابل", "فیلتر", "سایر");
    private static final List<String> DEFAULT_UNITS = List.of(
            "عدد", "بسته", "ست", "متر", "لیتر", "کیلوگرم");
    private static final Set<WorkOrderStatus> CONSUMABLE_STATUSES = Set.of(
            WorkOrderStatus.NEW, WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.WAITING_PART,
            WorkOrderStatus.WAITING_DECISION, WorkOrderStatus.RETURNED);

    private final PartRepository partRepository;
    private final InventoryTransactionRepository transactionRepository;
    private final PartEquipmentRepository partEquipmentRepository;
    private final PartPurchaseOrderRepository orderRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final InAppNotificationService inAppNotificationService;
    private final ReminderService reminderService;

    public InventoryServiceImpl(
            PartRepository partRepository,
            InventoryTransactionRepository transactionRepository,
            PartEquipmentRepository partEquipmentRepository,
            PartPurchaseOrderRepository orderRepository,
            WorkOrderRepository workOrderRepository,
            WorkOrderPartRepository workOrderPartRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository,
            NotificationLogRepository notificationLogRepository,
            InAppNotificationService inAppNotificationService,
            ReminderService reminderService) {
        this.partRepository = partRepository;
        this.transactionRepository = transactionRepository;
        this.partEquipmentRepository = partEquipmentRepository;
        this.orderRepository = orderRepository;
        this.workOrderRepository = workOrderRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.reminderService = reminderService;
    }

    // ---------- گزینه‌ها و فهرست قطعات ----------

    @Override
    @Transactional(readOnly = true)
    public InventoryDtos.Options options() {
        List<InventoryDtos.UserOption> users = userRepository.findAll()
                .stream().filter(User::isActive)
                .sorted(Comparator.comparing(User::getFullName))
                .map(u -> new InventoryDtos.UserOption(u.getId(),
                        u.getFullName(),
                        u.getRole() == null ? null : u.getRole().getName()))
                .toList();
        List<InventoryDtos.EquipmentOption> equipment = equipmentRepository
                .findAll().stream()
                .sorted(Comparator.comparing(Equipment::getCode))
                .map(e -> new InventoryDtos.EquipmentOption(e.getId(),
                        e.getCode(), e.getName(),
                        e.getLocation() == null ? null
                                : e.getLocation().getName()))
                .toList();
        LinkedHashSet<String> categories = new LinkedHashSet<>(
                DEFAULT_CATEGORIES);
        LinkedHashSet<String> units = new LinkedHashSet<>(DEFAULT_UNITS);
        for (Part part : partRepository.findAll()) {
            if (part.getCategory() != null && !part.getCategory().isBlank()) {
                categories.add(part.getCategory());
            }
            if (part.getUnit() != null && !part.getUnit().isBlank()) {
                units.add(part.getUnit());
            }
        }
        return new InventoryDtos.Options(users, equipment,
                List.copyOf(categories), List.copyOf(units));
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryDtos.PartSummary> parts(String q, String category,
                                                String stock) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String stockFilter = stock == null || stock.isBlank()
                ? "ALL" : stock.trim().toUpperCase(Locale.ROOT);
        Map<Long, List<PartEquipment>> links = linksByPart();
        Map<Long, Integer> openQty = openOrderQtyByPart();
        Map<Long, LocalDateTime> lastMovement = lastMovementByPart();
        return partRepository.findAllByOrderByCodeAsc().stream()
                .filter(part -> category == null || category.isBlank()
                        || category.trim().equals(part.getCategory()))
                .filter(part -> switch (stockFilter) {
                    case "LOW" -> part.isLowStock()
                            && part.getCurrentStock() > 0;
                    case "OUT" -> part.getCurrentStock() <= 0;
                    case "LOW_OR_OUT" -> part.isLowStock();
                    case "OK" -> !part.isLowStock()
                            && part.getCurrentStock() > 0;
                    default -> true;
                })
                .map(part -> toSummary(part,
                        links.getOrDefault(part.getId(), List.of()),
                        openQty.getOrDefault(part.getId(), 0),
                        lastMovement.get(part.getId())))
                .filter(summary -> needle.isEmpty()
                        || contains(summary.code(), needle)
                        || contains(summary.name(), needle)
                        || contains(summary.category(), needle)
                        || contains(summary.compatibleManufacturer(), needle)
                        || contains(summary.compatibleModel(), needle)
                        || contains(summary.storageLocation(), needle)
                        || contains(summary.supplierName(), needle)
                        || summary.equipmentCodes().stream()
                                .anyMatch(code -> contains(code, needle)))
                .sorted(Comparator
                        .comparingInt((InventoryDtos.PartSummary s) ->
                                "OUT".equals(s.stockState()) ? 0
                                        : "LOW".equals(s.stockState())
                                                ? 1 : 2)
                        .thenComparing(InventoryDtos.PartSummary::code))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryDtos.PartDetail partDetail(Long partId) {
        return detailOf(requirePart(partId));
    }

    private InventoryDtos.PartDetail detailOf(Part part) {
        List<PartEquipment> links = partEquipmentRepository
                .findByPartIdOrderByIdAsc(part.getId());
        List<InventoryDtos.Movement> movements = transactionRepository
                .findTop100ByPartIdOrderByCreatedAtDescIdDesc(part.getId())
                .stream().map(this::toMovement).toList();
        List<InventoryDtos.OrderSummary> orders = orderRepository
                .findByPartIdOrderByCreatedAtDescIdDesc(part.getId())
                .stream().map(this::toOrderSummary).toList();
        List<InventoryDtos.Consumption> consumptions = workOrderPartRepository
                .findTop50ByPartIdOrderByIdDesc(part.getId()).stream()
                .map(this::toConsumption).toList();
        List<InventoryDtos.NoticeLog> logs = notificationLogRepository
                .findTop50ByPartIdOrderByCreatedAtDescIdDesc(part.getId())
                .stream().map(this::toNoticeLog).toList();
        int openQty = orders.stream()
                .filter(o -> PartOrderStatus.valueOf(o.status()).isOpen())
                .mapToInt(InventoryDtos.OrderSummary::remainingQty).sum();
        LocalDateTime lastMovement = movements.isEmpty() ? null
                : movements.get(0).createdAt();
        return new InventoryDtos.PartDetail(
                toSummary(part, links, openQty, lastMovement),
                links.stream().map(link -> new InventoryDtos.EquipmentLink(
                        link.getEquipment().getId(),
                        link.getEquipment().getCode(),
                        link.getEquipment().getName(),
                        link.getEquipment().getLocation() == null ? null
                                : link.getEquipment().getLocation().getName(),
                        link.getNote())).toList(),
                movements, orders, consumptions, logs);
    }

    // ---------- ثبت و ویرایش قطعه ----------

    @Override
    public InventoryDtos.PartDetail createPart(InventoryDtos.PartSave dto) {
        requireManage();
        Part part = new Part();
        applyPartFields(part, dto, null);
        part.setCode(dto.code() == null || dto.code().isBlank()
                ? nextPartCode() : dto.code().trim());
        if (partRepository.existsByCodeIgnoreCase(part.getCode())) {
            throw new ConflictException("قطعه‌ای با کد «" + part.getCode()
                    + "» از قبل هست؛ کد قطعه باید یکتا باشد.");
        }
        part.setCurrentStock(0);
        part.setAveragePrice(dto.purchasePrice());
        part = partRepository.save(part);
        saveEquipmentLinks(part, dto.equipmentIds());
        int initial = dto.initialStock() == null ? 0 : dto.initialStock();
        if (initial > 0) {
            applyMovement(part, InventoryTransactionType.PURCHASE, initial,
                    dto.purchasePrice(),
                    "موجودی آغازین هنگام ثبت قطعه", null, null);
        }
        return detailOf(part);
    }

    @Override
    public InventoryDtos.PartDetail updatePart(Long partId,
                                              InventoryDtos.PartSave dto) {
        requireManage();
        Part part = requirePart(partId);
        boolean wasLow = part.isLowStock();
        if (dto.code() != null && !dto.code().isBlank()
                && !dto.code().trim().equalsIgnoreCase(part.getCode())) {
            if (partRepository.existsByCodeIgnoreCaseAndIdNot(
                    dto.code().trim(), part.getId())) {
                throw new ConflictException("قطعه‌ای با کد «"
                        + dto.code().trim()
                        + "» از قبل هست؛ کد قطعه باید یکتا باشد.");
            }
            part.setCode(dto.code().trim());
        }
        applyPartFields(part, dto, part.getId());
        part = partRepository.save(part);
        if (dto.equipmentIds() != null) {
            partEquipmentRepository.deleteByPartId(part.getId());
            partEquipmentRepository.flush();
            saveEquipmentLinks(part, dto.equipmentIds());
        }
        // حداقل موجودی بالاتر از موجودی فعلی گذاشته شد: همان لحظه هشدار.
        if (!wasLow && part.isLowStock()) {
            alertLowStock(part, "LOW-EDIT-" + part.getId() + "-"
                    + System.currentTimeMillis() / 1000);
        }
        return detailOf(part);
    }

    private void applyPartFields(Part part, InventoryDtos.PartSave dto,
                                 Long selfId) {
        part.setName(dto.name().trim());
        part.setCategory(blankToNull(dto.category()));
        part.setCompatibleManufacturer(
                blankToNull(dto.compatibleManufacturer()));
        part.setCompatibleModel(blankToNull(dto.compatibleModel()));
        part.setUnit(dto.unit() == null || dto.unit().isBlank()
                ? "عدد" : dto.unit().trim());
        part.setStorageLocation(blankToNull(dto.storageLocation()));
        if (dto.purchasePrice() != null) {
            part.setPurchasePrice(dto.purchasePrice());
            if (part.getAveragePrice() == null) {
                part.setAveragePrice(dto.purchasePrice());
            }
        }
        part.setMinStock(dto.minStock() == null ? 0 : dto.minStock());
        part.setSupplierName(blankToNull(dto.supplierName()));
        part.setWarehouseResponsible(dto.warehouseResponsibleId() == null
                ? null
                : userRepository.findById(dto.warehouseResponsibleId())
                        .orElseThrow(() -> new NotFoundException(
                                "مسئول انبار یافت نشد: "
                                        + dto.warehouseResponsibleId())));
        part.setDescription(blankToNull(dto.description()));
    }

    private void saveEquipmentLinks(Part part, List<Long> equipmentIds) {
        if (equipmentIds == null) {
            return;
        }
        for (Long equipmentId : new LinkedHashSet<>(equipmentIds)) {
            if (equipmentId == null) {
                continue;
            }
            Equipment equipment = equipmentRepository.findById(equipmentId)
                    .orElseThrow(() -> new NotFoundException(
                            "دستگاه مرتبط یافت نشد: " + equipmentId));
            PartEquipment link = new PartEquipment();
            link.setPart(part);
            link.setEquipment(equipment);
            partEquipmentRepository.save(link);
        }
    }

    private String nextPartCode() {
        int max = 0;
        for (Part part : partRepository.findAll()) {
            String code = part.getCode();
            if (code != null && code.toUpperCase(Locale.ROOT)
                    .startsWith("PRT-")) {
                try {
                    max = Math.max(max, Integer.parseInt(
                            code.substring(4).trim()));
                } catch (NumberFormatException ignored) {
                    // کد دستی غیرعددی در شماره‌گذاری خودکار حساب نمی‌شود.
                }
            }
        }
        String code;
        do {
            code = String.format("PRT-%04d", ++max);
        } while (partRepository.existsByCodeIgnoreCase(code));
        return code;
    }

    // ---------- گردش موجودی ----------

    @Override
    public InventoryDtos.PartDetail purchaseIn(Long partId,
                                              InventoryDtos.PurchaseIn dto) {
        requireManage();
        Part part = requirePart(partId);
        BigDecimal price = dto.unitPrice() != null ? dto.unitPrice()
                : part.getPurchasePrice();
        purchaseIntoStock(part, dto.qty(), price,
                blankToNull(dto.reason()) == null
                        ? "ورود خرید مستقیم"
                                + (blankToNull(dto.supplierName()) == null
                                        ? "" : " از "
                                                + dto.supplierName().trim())
                        : dto.reason().trim(),
                null);
        if (blankToNull(dto.supplierName()) != null) {
            part.setSupplierName(dto.supplierName().trim());
            partRepository.save(part);
        }
        return detailOf(part);
    }

    @Override
    public InventoryDtos.PartDetail adjust(Long partId,
                                          InventoryDtos.Adjust dto) {
        requireManage();
        Part part = requirePart(partId);
        int delta = dto.targetStock() - part.getCurrentStock();
        if (delta == 0) {
            throw new ConflictException("موجودی شمارش‌شده ("
                    + dto.targetStock() + " " + part.getUnit()
                    + ") با موجودی فعلی یکی است؛ تعدیلی لازم نیست.");
        }
        applyMovement(part, InventoryTransactionType.ADJUST, delta,
                part.effectivePrice(), dto.reason().trim(), null, null);
        return detailOf(part);
    }

    /** ورود خرید به موجودی با به‌روزرسانی میانگین قیمت موزون. */
    private InventoryTransaction purchaseIntoStock(
            Part part, int qty, BigDecimal price, String reason,
            PartPurchaseOrder order) {
        if (price != null) {
            BigDecimal beforePrice = part.getAveragePrice() != null
                    ? part.getAveragePrice()
                    : part.getPurchasePrice() != null
                            ? part.getPurchasePrice() : price;
            int before = part.getCurrentStock();
            BigDecimal average = beforePrice
                    .multiply(BigDecimal.valueOf(before))
                    .add(price.multiply(BigDecimal.valueOf(qty)))
                    .divide(BigDecimal.valueOf(before + qty), 2,
                            RoundingMode.HALF_UP);
            part.setAveragePrice(average);
            part.setPurchasePrice(price);
        }
        return applyMovement(part, InventoryTransactionType.PURCHASE, qty,
                price, reason, null, order);
    }

    /**
     * ثبت یک حرکت انبار: موجودی منفی نمی‌شود، سابقه با کاربر و موجودی
     * پس از حرکت می‌نشیند و عبور از حداقل موجودی همان لحظه هشدار
     * حداقل موجودی می‌فرستد.
     */
    private InventoryTransaction applyMovement(
            Part part, InventoryTransactionType type, int signedQty,
            BigDecimal unitPrice, String reason, WorkOrder workOrder,
            PartPurchaseOrder order) {
        int before = part.getCurrentStock();
        int after = before + signedQty;
        if (after < 0) {
            throw new ConflictException("موجودی «" + part.getName()
                    + "» (" + part.getCode() + ") فقط " + before + " "
                    + part.getUnit() + " است و خروج " + (-signedQty)
                    + " " + part.getUnit()
                    + " ممکن نیست؛ موجودی انبار منفی نمی‌شود.");
        }
        part.setCurrentStock(after);
        partRepository.save(part);
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setPart(part);
        transaction.setWorkOrder(workOrder);
        transaction.setPurchaseOrder(order);
        transaction.setType(type);
        transaction.setQty(signedQty);
        transaction.setUnitPrice(unitPrice);
        transaction.setBalanceAfter(after);
        transaction.setReason(reason);
        transaction.setCreatedBy(currentUser());
        transaction.setCreatedAt(LocalDateTime.now());
        transaction = transactionRepository.save(transaction);
        if (part.getMinStock() > 0 && before >= part.getMinStock()
                && after < part.getMinStock()) {
            alertLowStock(part, "LOW-TX-" + transaction.getId());
        }
        return transaction;
    }

    // ---------- هشدار حداقل موجودی ----------

    @Override
    public InventoryDtos.AlertResult sendLowStockAlert(Long partId) {
        requireManage();
        Part part = requirePart(partId);
        if (!part.isLowStock()) {
            throw new ConflictException("موجودی «" + part.getName()
                    + "» " + part.getCurrentStock() + " " + part.getUnit()
                    + " است و زیر حداقل موجودی (" + part.getMinStock()
                    + ") نیست؛ هشدار حداقل موجودی لازم نیست.");
        }
        String trigger = "LOW-MANUAL-" + System.currentTimeMillis() / 1000;
        AlertOutcome outcome = alertLowStock(part, trigger);
        return new InventoryDtos.AlertResult(part.getId(), part.getCode(),
                outcome.inAppCount(), outcome.logs(),
                "هشدار حداقل موجودی «" + part.getName()
                        + "» به سرپرست نت و مسئول انبار فرستاده شد ("
                        + outcome.inAppCount() + " اعلان داخل برنامه، "
                        + outcome.logs().size()
                        + " لاگ ایمیل/پیامک از مسیر یادآوری).");
    }

    private record AlertOutcome(int inAppCount,
                                List<InventoryDtos.NoticeLog> logs) {
    }

    private AlertOutcome alertLowStock(Part part, String triggerKey) {
        Map<Long, User> recipients = lowStockRecipients(part);
        String title = ReminderServiceImpl.lowStockTitle(part);
        String message = ReminderServiceImpl.lowStockMessage(part,
                openOrderQty(part));
        int inApp = inAppNotificationService.notifyPart(recipients.keySet(),
                title, message, part.getId(), triggerKey);
        List<ReminderDtos.LogResponse> logs = reminderService.sendPartNotice(
                part, recipients.values(),
                "هشدار حداقل موجودی انبار قطعات — نگهدار سلامت",
                message, triggerKey);
        return new AlertOutcome(inApp, logs.stream()
                .map(log -> new InventoryDtos.NoticeLog(log.id(),
                        log.triggerKey(), log.recipientName(),
                        log.destination(), log.channel(), log.status(),
                        log.message(),
                        log.createdAt() == null ? null
                                : LocalDateTime.parse(log.createdAt())))
                .toList());
    }

    private Map<Long, User> lowStockRecipients(Part part) {
        Map<Long, User> recipients = new LinkedHashMap<>();
        User responsible = part.getWarehouseResponsible();
        if (responsible != null && responsible.isActive()) {
            recipients.put(responsible.getId(), responsible);
        }
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            recipients.putIfAbsent(supervisor.getId(), supervisor);
        }
        return recipients;
    }

    private int openOrderQty(Part part) {
        return orderRepository.findByPartIdOrderByCreatedAtDescIdDesc(
                        part.getId()).stream()
                .filter(order -> order.getStatus().isOpen())
                .mapToInt(PartPurchaseOrder::remainingQty).sum();
    }

    // ---------- سفارش خرید قطعه ----------

    @Override
    @Transactional(readOnly = true)
    public List<InventoryDtos.OrderSummary> orders(String status, String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return orderRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .filter(order -> status == null || status.isBlank()
                        || "ALL".equalsIgnoreCase(status.trim())
                        || ("OPEN".equalsIgnoreCase(status.trim())
                                ? order.getStatus().isOpen()
                                : order.getStatus().name().equalsIgnoreCase(
                                        status.trim())))
                .map(this::toOrderSummary)
                .filter(summary -> needle.isEmpty()
                        || contains(summary.orderNo(), needle)
                        || contains(summary.partCode(), needle)
                        || contains(summary.partName(), needle)
                        || contains(summary.supplierName(), needle))
                .toList();
    }

    @Override
    public InventoryDtos.OrderSummary createOrder(
            InventoryDtos.OrderSave dto) {
        requireManage();
        Part part = requirePart(dto.partId());
        PartOrderStatus status = parseOrderStatus(dto.status(),
                PartOrderStatus.REGISTERED);
        if (status != PartOrderStatus.REGISTERED
                && status != PartOrderStatus.ORDERED) {
            throw new ConflictException("سفارش تازه فقط «ثبت‌شده» یا "
                    + "«سفارش‌شده» می‌شود؛ تحویل جزئی و کامل از راه "
                    + "تحویل گرفتن سفارش ثبت می‌شود.");
        }
        PartPurchaseOrder order = new PartPurchaseOrder();
        order.setOrderNo(nextOrderNo());
        order.setPart(part);
        applyOrderFields(order, dto);
        order.setStatus(status);
        order.setReceivedQty(0);
        order.setCreatedBy(currentUser());
        order.setCreatedAt(LocalDateTime.now());
        return toOrderSummary(orderRepository.save(order));
    }

    @Override
    public InventoryDtos.OrderSummary updateOrder(
            Long orderId, InventoryDtos.OrderSave dto) {
        requireManage();
        PartPurchaseOrder order = requireOrder(orderId);
        if (!order.getStatus().isOpen()) {
            throw new ConflictException("سفارش " + order.getOrderNo()
                    + " «" + order.getStatus().label()
                    + "» است و ویرایش نمی‌شود.");
        }
        if (dto.qty() < Math.max(1, order.getReceivedQty())) {
            throw new ConflictException("تعداد سفارش نمی‌تواند از تعداد "
                    + "تحویل‌گرفته‌شده (" + order.getReceivedQty()
                    + ") کمتر شود.");
        }
        if (!dto.partId().equals(order.getPart().getId())) {
            if (order.getReceivedQty() > 0) {
                throw new ConflictException("از سفارش " + order.getOrderNo()
                        + " تحویل گرفته شده است و قطعه‌اش عوض نمی‌شود.");
            }
            order.setPart(requirePart(dto.partId()));
        }
        applyOrderFields(order, dto);
        if (order.getReceivedQty() > 0
                && order.getReceivedQty() >= order.getOrderedQty()) {
            order.setStatus(PartOrderStatus.FULFILLED);
        }
        order.setUpdatedAt(LocalDateTime.now());
        return toOrderSummary(orderRepository.save(order));
    }

    private void applyOrderFields(PartPurchaseOrder order,
                                  InventoryDtos.OrderSave dto) {
        order.setSupplierName(dto.supplierName().trim());
        order.setSupplierContact(blankToNull(dto.supplierContact()));
        order.setOrderedQty(dto.qty());
        order.setUnitPrice(dto.unitPrice() != null ? dto.unitPrice()
                : order.getPart().getPurchasePrice());
        order.setExpectedDate(dto.expectedDate());
        order.setNote(blankToNull(dto.note()));
    }

    @Override
    public InventoryDtos.OrderSummary changeOrderStatus(
            Long orderId, InventoryDtos.OrderStatusChange dto) {
        requireManage();
        PartPurchaseOrder order = requireOrder(orderId);
        PartOrderStatus target = parseOrderStatus(dto.status(), null);
        if (!order.getStatus().isOpen()) {
            throw new ConflictException("سفارش " + order.getOrderNo()
                    + " «" + order.getStatus().label()
                    + "» است و وضعیتش عوض نمی‌شود.");
        }
        switch (target) {
            case ORDERED -> {
                if (order.getStatus() != PartOrderStatus.REGISTERED) {
                    throw new ConflictException("سفارش " + order.getOrderNo()
                            + " «" + order.getStatus().label()
                            + "» است؛ فقط سفارش ثبت‌شده به «سفارش‌شده» "
                            + "می‌رود.");
                }
                order.setStatus(PartOrderStatus.ORDERED);
            }
            case CANCELLED -> {
                order.setStatus(PartOrderStatus.CANCELLED);
                String reason = blankToNull(dto.reason());
                order.setNote((order.getNote() == null ? ""
                        : order.getNote() + " | ")
                        + "لغو سفارش"
                        + (reason == null ? "" : ": " + reason)
                        + (order.getReceivedQty() > 0
                                ? " (تحویل‌گرفته‌شده " + order.getReceivedQty()
                                        + " " + order.getPart().getUnit()
                                        + " در موجودی ماند)"
                                : ""));
            }
            default -> throw new ConflictException(
                    "وضعیت «" + target.label()
                            + "» دستی گذاشته نمی‌شود؛ تحویل جزئی و کامل "
                            + "از راه تحویل گرفتن سفارش ثبت می‌شود.");
        }
        order.setUpdatedAt(LocalDateTime.now());
        return toOrderSummary(orderRepository.save(order));
    }

    @Override
    public InventoryDtos.OrderSummary receiveOrder(
            Long orderId, InventoryDtos.OrderReceive dto) {
        requireManage();
        PartPurchaseOrder order = requireOrder(orderId);
        if (!order.getStatus().isOpen()) {
            throw new ConflictException("سفارش " + order.getOrderNo()
                    + " «" + order.getStatus().label()
                    + "» است و تحویل روی آن ممکن نیست.");
        }
        if (dto.qty() > order.remainingQty()) {
            throw new ConflictException("از سفارش " + order.getOrderNo()
                    + " فقط " + order.remainingQty() + " "
                    + order.getPart().getUnit()
                    + " باقی مانده است و تحویل " + dto.qty()
                    + " ممکن نیست.");
        }
        Part part = order.getPart();
        BigDecimal price = dto.unitPrice() != null ? dto.unitPrice()
                : order.getUnitPrice() != null ? order.getUnitPrice()
                        : part.getPurchasePrice();
        purchaseIntoStock(part, dto.qty(), price,
                "تحویل سفارش " + order.getOrderNo() + " از "
                        + order.getSupplierName()
                        + (blankToNull(dto.note()) == null ? ""
                                : " — " + dto.note().trim()),
                order);
        order.setReceivedQty(order.getReceivedQty() + dto.qty());
        order.setStatus(order.getReceivedQty() >= order.getOrderedQty()
                ? PartOrderStatus.FULFILLED : PartOrderStatus.PARTIAL);
        order.setUpdatedAt(LocalDateTime.now());
        return toOrderSummary(orderRepository.save(order));
    }

    private String nextOrderNo() {
        int max = 0;
        for (PartPurchaseOrder order : orderRepository.findAll()) {
            String no = order.getOrderNo();
            if (no != null && no.toUpperCase(Locale.ROOT)
                    .startsWith("PO-")) {
                try {
                    max = Math.max(max,
                            Integer.parseInt(no.substring(3).trim()));
                } catch (NumberFormatException ignored) {
                    // شماره دستی غیرعددی حساب نمی‌شود.
                }
            }
        }
        String no;
        do {
            no = String.format("PO-%04d", ++max);
        } while (orderRepository.existsByOrderNoIgnoreCase(no));
        return no;
    }

    private static PartOrderStatus parseOrderStatus(String value,
                                                    PartOrderStatus fallback) {
        if (value == null || value.isBlank()) {
            if (fallback != null) {
                return fallback;
            }
            throw new IllegalArgumentException(
                    "وضعیت سفارش خرید لازم است.");
        }
        try {
            return PartOrderStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "وضعیت سفارش خرید نامعتبر است: " + value);
        }
    }

    // ---------- مصرف روی دستور کار و برگشت ----------

    @Override
    @Transactional(readOnly = true)
    public InventoryDtos.WorkOrderParts workOrderParts(Long workOrderId) {
        return workOrderPartsOf(requireWorkOrder(workOrderId));
    }

    private InventoryDtos.WorkOrderParts workOrderPartsOf(WorkOrder order) {
        List<InventoryDtos.Consumption> items = workOrderPartRepository
                .findByWorkOrderIdOrderByIdAsc(order.getId()).stream()
                .map(this::toConsumption).toList();
        BigDecimal total = items.stream()
                .map(InventoryDtos.Consumption::netCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Equipment equipment = order.getEquipment();
        return new InventoryDtos.WorkOrderParts(order.getId(),
                order.getWoNo(), equipment.getId(), equipment.getCode(),
                equipment.getName(), order.getStatus().name(), items,
                total);
    }

    @Override
    public InventoryDtos.WorkOrderParts consume(Long workOrderId,
                                                InventoryDtos.Consume dto) {
        requireOperate();
        WorkOrder order = requireWorkOrder(workOrderId);
        if (!CONSUMABLE_STATUSES.contains(order.getStatus())) {
            throw new ConflictException("دستور کار " + order.getWoNo()
                    + " انجام یا بسته شده است و مصرف قطعه روی آن ممکن "
                    + "نیست؛ اگر قطعه‌ای مصرف شده و ثبت نشده، با سرپرست "
                    + "نت هماهنگ کنید.");
        }
        Part part = requirePart(dto.partId());
        if (dto.qty() > part.getCurrentStock()) {
            throw new ConflictException("موجودی «" + part.getName()
                    + "» (" + part.getCode() + ") فقط "
                    + part.getCurrentStock() + " " + part.getUnit()
                    + " است و مصرف " + dto.qty() + " " + part.getUnit()
                    + " روی دستور کار ممکن نیست"
                    + (openOrderQty(part) > 0
                            ? "؛ برای این قطعه سفارش باز در راه است."
                            : "؛ اول سفارش خرید ثبت کنید."));
        }
        BigDecimal unitPrice = part.effectivePrice();
        WorkOrderPart consumption = new WorkOrderPart();
        consumption.setWorkOrder(order);
        consumption.setPart(part);
        consumption.setQty(dto.qty());
        consumption.setReturnedQty(0);
        consumption.setUnitPrice(unitPrice);
        consumption.setNote(blankToNull(dto.note()));
        consumption.setCreatedBy(currentUser());
        consumption.setCreatedAt(LocalDateTime.now());
        workOrderPartRepository.save(consumption);
        applyMovement(part, InventoryTransactionType.CONSUME, -dto.qty(),
                unitPrice,
                "مصرف روی دستور کار " + order.getWoNo() + " ("
                        + order.getEquipment().getCode() + ")"
                        + (blankToNull(dto.note()) == null ? ""
                                : " — " + dto.note().trim()),
                order, null);
        return workOrderPartsOf(order);
    }

    @Override
    public InventoryDtos.WorkOrderParts returnPart(
            Long workOrderPartId, InventoryDtos.ReturnPart dto) {
        requireOperate();
        WorkOrderPart consumption = workOrderPartRepository
                .findById(workOrderPartId)
                .orElseThrow(() -> new NotFoundException(
                        "مصرف قطعه روی دستور کار یافت نشد: "
                                + workOrderPartId));
        WorkOrder order = consumption.getWorkOrder();
        if (order.getStatus() == WorkOrderStatus.CLOSED) {
            throw new ConflictException("دستور کار " + order.getWoNo()
                    + " بسته شده است و برگشت قطعه روی آن ممکن نیست.");
        }
        int returnable = consumption.getQty()
                - consumption.getReturnedQty();
        if (dto.qty() > returnable) {
            throw new ConflictException("از «"
                    + consumption.getPart().getName() + "» روی دستور کار "
                    + order.getWoNo() + " فقط " + returnable + " "
                    + consumption.getPart().getUnit()
                    + " برای برگشت مانده است و برگشت " + dto.qty()
                    + " ممکن نیست.");
        }
        consumption.setReturnedQty(
                consumption.getReturnedQty() + dto.qty());
        workOrderPartRepository.save(consumption);
        applyMovement(consumption.getPart(),
                InventoryTransactionType.RETURN, dto.qty(),
                consumption.getUnitPrice(),
                "برگشت قطعه مصرف‌نشده از دستور کار " + order.getWoNo()
                        + (blankToNull(dto.reason()) == null ? ""
                                : " — " + dto.reason().trim()),
                order, null);
        return workOrderPartsOf(order);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryDtos.EquipmentParts equipmentParts(Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه یافت نشد: " + equipmentId));
        Map<Long, List<PartEquipment>> links = linksByPart();
        Map<Long, Integer> openQty = openOrderQtyByPart();
        Map<Long, LocalDateTime> lastMovement = lastMovementByPart();
        List<InventoryDtos.PartSummary> related = partEquipmentRepository
                .findByEquipmentIdOrderByIdAsc(equipmentId).stream()
                .map(link -> toSummary(link.getPart(),
                        links.getOrDefault(link.getPart().getId(), List.of()),
                        openQty.getOrDefault(link.getPart().getId(), 0),
                        lastMovement.get(link.getPart().getId())))
                .toList();
        List<InventoryDtos.Consumption> consumptions = workOrderPartRepository
                .findByEquipmentId(equipmentId).stream()
                .map(this::toConsumption).toList();
        BigDecimal total = consumptions.stream()
                .map(InventoryDtos.Consumption::netCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new InventoryDtos.EquipmentParts(equipment.getId(),
                equipment.getCode(), equipment.getName(), related,
                consumptions, total);
    }

    // ---------- گزارش انبار و هزینه قطعات ----------

    @Override
    @Transactional(readOnly = true)
    public InventoryDtos.Report report(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(89) : from;
        if (start.isAfter(end)) {
            throw new IllegalArgumentException(
                    "تاریخ شروع گزارش نمی‌تواند بعد از تاریخ پایان باشد.");
        }
        List<Part> allParts = partRepository.findAllByOrderByCodeAsc();
        BigDecimal stockValue = allParts.stream()
                .map(part -> part.effectivePrice().multiply(
                        BigDecimal.valueOf(part.getCurrentStock())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Part> low = allParts.stream().filter(Part::isLowStock).toList();
        int outCount = (int) allParts.stream()
                .filter(part -> part.getCurrentStock() <= 0).count();

        List<PartPurchaseOrder> openOrders = orderRepository
                .findByStatusInOrderByExpectedDateAscIdAsc(List.of(
                        PartOrderStatus.REGISTERED, PartOrderStatus.ORDERED,
                        PartOrderStatus.PARTIAL));
        int openQty = openOrders.stream()
                .mapToInt(PartPurchaseOrder::remainingQty).sum();
        BigDecimal openAmount = openOrders.stream()
                .map(order -> (order.getUnitPrice() == null
                        ? BigDecimal.ZERO : order.getUnitPrice())
                        .multiply(BigDecimal.valueOf(
                                order.remainingQty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<InventoryTransaction> period = transactionRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAscIdAsc(
                        start.atStartOfDay(), end.plusDays(1).atStartOfDay());

        // مصرف دوره از روی حرکت‌های مصرف و برگشت همان دوره حساب می‌شود
        // تا برگشتِ مصرفِ دوره قبل هم در دوره خودش دیده شود.
        Map<Long, PeriodAcc> byPart = new LinkedHashMap<>();
        Map<Long, EquipmentAcc> byEquipment = new LinkedHashMap<>();
        Map<String, LocationAcc> byLocation = new LinkedHashMap<>();
        int consumedQty = 0;
        int returnedQty = 0;
        BigDecimal netCost = BigDecimal.ZERO;
        BigDecimal purchaseAmount = BigDecimal.ZERO;
        for (InventoryTransaction tx : period) {
            BigDecimal price = tx.getUnitPrice() == null
                    ? BigDecimal.ZERO : tx.getUnitPrice();
            switch (tx.getType()) {
                case PURCHASE -> purchaseAmount = purchaseAmount.add(
                        price.multiply(BigDecimal.valueOf(tx.getQty())));
                case CONSUME, RETURN -> {
                    int qty = Math.abs(tx.getQty());
                    boolean isReturn = tx.getType()
                            == InventoryTransactionType.RETURN;
                    BigDecimal amount = price.multiply(
                            BigDecimal.valueOf(qty));
                    if (isReturn) {
                        returnedQty += qty;
                        netCost = netCost.subtract(amount);
                    } else {
                        consumedQty += qty;
                        netCost = netCost.add(amount);
                    }
                    PeriodAcc acc = byPart.computeIfAbsent(
                            tx.getPart().getId(),
                            id -> new PeriodAcc(tx.getPart()));
                    if (isReturn) {
                        acc.returned += qty;
                        acc.cost = acc.cost.subtract(amount);
                    } else {
                        acc.consumed += qty;
                        acc.cost = acc.cost.add(amount);
                    }
                    if (tx.getWorkOrder() != null) {
                        Equipment equipment = tx.getWorkOrder()
                                .getEquipment();
                        EquipmentAcc eAcc = byEquipment.computeIfAbsent(
                                equipment.getId(),
                                id -> new EquipmentAcc(equipment));
                        LocationAcc lAcc = byLocation.computeIfAbsent(
                                locationName(equipment),
                                name -> new LocationAcc());
                        int signed = isReturn ? -qty : qty;
                        BigDecimal signedAmount = isReturn
                                ? amount.negate() : amount;
                        if (!isReturn) {
                            eAcc.count++;
                            lAcc.count++;
                        }
                        eAcc.netQty += signed;
                        eAcc.cost = eAcc.cost.add(signedAmount);
                        lAcc.netQty += signed;
                        lAcc.cost = lAcc.cost.add(signedAmount);
                    }
                }
                case ADJUST -> {
                    // تعدیل انبارگردانی مصرف نیست و در هزینه قطعات نمی‌آید.
                }
            }
        }

        List<InventoryDtos.PeriodConsumption> consumption = byPart.values()
                .stream().map(PeriodAcc::toDto)
                .sorted(Comparator.comparing(
                        InventoryDtos.PeriodConsumption::partCode))
                .toList();
        List<InventoryDtos.PeriodConsumption> topConsumed = consumption
                .stream()
                .filter(item -> item.netQty() > 0)
                .sorted(Comparator.comparingInt(
                                InventoryDtos.PeriodConsumption::netQty)
                        .reversed()
                        .thenComparing(Comparator.comparing(
                                InventoryDtos.PeriodConsumption::netCost)
                                .reversed()))
                .limit(10).toList();
        List<InventoryDtos.EquipmentCost> costByEquipment = byEquipment
                .values().stream().map(EquipmentAcc::toDto)
                .sorted(Comparator.comparing(
                        InventoryDtos.EquipmentCost::netCost).reversed())
                .toList();
        List<InventoryDtos.LocationCost> costByLocation = byLocation
                .entrySet().stream()
                .map(entry -> new InventoryDtos.LocationCost(entry.getKey(),
                        entry.getValue().count, entry.getValue().netQty,
                        entry.getValue().cost))
                .sorted(Comparator.comparing(
                        InventoryDtos.LocationCost::netCost).reversed())
                .toList();

        Map<String, List<Part>> partsByCategory = allParts.stream()
                .collect(Collectors.groupingBy(
                        part -> part.getCategory() == null
                                || part.getCategory().isBlank()
                                        ? "بدون دسته" : part.getCategory(),
                        LinkedHashMap::new, Collectors.toList()));
        List<InventoryDtos.CategoryValue> valueByCategory = partsByCategory
                .entrySet().stream()
                .map(entry -> new InventoryDtos.CategoryValue(entry.getKey(),
                        entry.getValue().size(),
                        entry.getValue().stream()
                                .map(part -> part.effectivePrice().multiply(
                                        BigDecimal.valueOf(
                                                part.getCurrentStock())))
                                .reduce(BigDecimal.ZERO, BigDecimal::add)))
                .sorted(Comparator.comparing(
                        InventoryDtos.CategoryValue::stockValue).reversed())
                .toList();

        Map<Long, List<PartEquipment>> links = linksByPart();
        Map<Long, Integer> openByPart = openOrderQtyByPart();
        Map<Long, LocalDateTime> lastMovement = lastMovementByPart();
        return new InventoryDtos.Report(start, end, allParts.size(),
                low.size(), outCount, stockValue, openOrders.size(),
                openQty, openAmount, consumedQty, returnedQty,
                consumedQty - returnedQty, netCost, purchaseAmount,
                valueByCategory, consumption, topConsumed, costByEquipment,
                costByLocation,
                low.stream().map(part -> toSummary(part,
                        links.getOrDefault(part.getId(), List.of()),
                        openByPart.getOrDefault(part.getId(), 0),
                        lastMovement.get(part.getId()))).toList(),
                openOrders.stream().map(this::toOrderSummary).toList());
    }

    private static final class PeriodAcc {
        private final Part part;
        private int consumed;
        private int returned;
        private BigDecimal cost = BigDecimal.ZERO;

        PeriodAcc(Part part) {
            this.part = part;
        }

        InventoryDtos.PeriodConsumption toDto() {
            return new InventoryDtos.PeriodConsumption(part.getId(),
                    part.getCode(), part.getName(), part.getUnit(),
                    consumed, returned, consumed - returned, cost);
        }
    }

    private static final class EquipmentAcc {
        private final Equipment equipment;
        private int count;
        private int netQty;
        private BigDecimal cost = BigDecimal.ZERO;

        EquipmentAcc(Equipment equipment) {
            this.equipment = equipment;
        }

        InventoryDtos.EquipmentCost toDto() {
            return new InventoryDtos.EquipmentCost(equipment.getId(),
                    equipment.getCode(), equipment.getName(),
                    locationName(equipment), count, netQty, cost);
        }
    }

    private static final class LocationAcc {
        private int count;
        private int netQty;
        private BigDecimal cost = BigDecimal.ZERO;
    }

    private static String locationName(Equipment equipment) {
        return equipment.getLocation() == null ? "بدون بخش"
                : equipment.getLocation().getName();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] reportExcel(LocalDate from, LocalDate to) {
        InventoryDtos.Report report = report(from, to);
        List<InventoryDtos.PartSummary> allParts = parts(null, null, "ALL");
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = workbook.createSheet("خلاصه");
            summary.setRightToLeft(true);
            writeRow(summary, 0, header, "شاخص", "مقدار");
            int r = 1;
            r = writeRow(summary, r, null, "دوره گزارش",
                    JalaliDate.format(report.from()) + " تا "
                            + JalaliDate.format(report.to()));
            r = writeRow(summary, r, null, "تعداد قطعات انبار",
                    report.partCount());
            r = writeRow(summary, r, null, "ارزش موجودی انبار (تومان)",
                    report.stockValue());
            r = writeRow(summary, r, null, "قطعات زیر حداقل موجودی",
                    report.lowCount());
            r = writeRow(summary, r, null, "قطعات تمام‌شده",
                    report.outCount());
            r = writeRow(summary, r, null, "سفارش‌های باز",
                    report.openOrderCount());
            r = writeRow(summary, r, null, "تعداد در راه سفارش‌های باز",
                    report.openOrderQty());
            r = writeRow(summary, r, null,
                    "مبلغ باقی‌مانده سفارش‌های باز (تومان)",
                    report.openOrderAmount());
            r = writeRow(summary, r, null, "مصرف دوره (تعداد)",
                    report.periodConsumedQty());
            r = writeRow(summary, r, null, "برگشت دوره (تعداد)",
                    report.periodReturnedQty());
            r = writeRow(summary, r, null, "مصرف خالص دوره (تعداد)",
                    report.periodNetQty());
            r = writeRow(summary, r, null, "هزینه خالص قطعات دوره (تومان)",
                    report.periodNetCost());
            r = writeRow(summary, r, null, "خرید دوره (تومان)",
                    report.periodPurchaseAmount());
            autoSize(summary, 2);

            Sheet stock = workbook.createSheet("موجودی قطعات");
            stock.setRightToLeft(true);
            writeRow(stock, 0, header, "کد قطعه", "نام قطعه", "دسته",
                    "سازنده سازگار", "مدل سازگار", "واحد", "محل انبار",
                    "حداقل موجودی", "موجودی فعلی", "وضعیت موجودی",
                    "قیمت خرید (تومان)", "میانگین قیمت (تومان)",
                    "ارزش موجودی (تومان)", "تأمین‌کننده", "مسئول انبار",
                    "دستگاه‌های مرتبط", "سفارش باز (تعداد)");
            r = 1;
            for (InventoryDtos.PartSummary part : allParts) {
                r = writeRow(stock, r, null, part.code(), part.name(),
                        nullToEmpty(part.category()),
                        nullToEmpty(part.compatibleManufacturer()),
                        nullToEmpty(part.compatibleModel()), part.unit(),
                        nullToEmpty(part.storageLocation()), part.minStock(),
                        part.currentStock(), part.stockStateLabel(),
                        part.purchasePrice(), part.averagePrice(),
                        part.stockValue(),
                        nullToEmpty(part.supplierName()),
                        nullToEmpty(part.warehouseResponsibleName()),
                        String.join("، ", part.equipmentCodes()),
                        part.openOrderQty());
            }
            autoSize(stock, 17);

            Sheet lowSheet = workbook.createSheet("زیر حداقل موجودی");
            lowSheet.setRightToLeft(true);
            writeRow(lowSheet, 0, header, "کد قطعه", "نام قطعه", "واحد",
                    "حداقل موجودی", "موجودی فعلی", "کسری تا حداقل",
                    "وضعیت", "محل انبار", "مسئول انبار", "تأمین‌کننده",
                    "سفارش باز (تعداد)");
            r = 1;
            for (InventoryDtos.PartSummary part : report.lowStock()) {
                r = writeRow(lowSheet, r, null, part.code(), part.name(),
                        part.unit(), part.minStock(), part.currentStock(),
                        part.minStock() - part.currentStock(),
                        part.stockStateLabel(),
                        nullToEmpty(part.storageLocation()),
                        nullToEmpty(part.warehouseResponsibleName()),
                        nullToEmpty(part.supplierName()),
                        part.openOrderQty());
            }
            autoSize(lowSheet, 11);

            Sheet consumptionSheet = workbook.createSheet("مصرف دوره");
            consumptionSheet.setRightToLeft(true);
            writeRow(consumptionSheet, 0, header, "کد قطعه", "نام قطعه",
                    "واحد", "مصرف دوره", "برگشت دوره", "مصرف خالص",
                    "هزینه خالص (تومان)");
            r = 1;
            for (InventoryDtos.PeriodConsumption item
                    : report.consumption()) {
                r = writeRow(consumptionSheet, r, null, item.partCode(),
                        item.partName(), item.unit(), item.consumedQty(),
                        item.returnedQty(), item.netQty(), item.netCost());
            }
            autoSize(consumptionSheet, 7);

            Sheet equipmentSheet = workbook.createSheet("هزینه هر دستگاه");
            equipmentSheet.setRightToLeft(true);
            writeRow(equipmentSheet, 0, header, "کد دستگاه", "نام دستگاه",
                    "بخش", "تعداد مصرف", "مصرف خالص (تعداد)",
                    "هزینه قطعات (تومان)");
            r = 1;
            for (InventoryDtos.EquipmentCost item
                    : report.costByEquipment()) {
                r = writeRow(equipmentSheet, r, null, item.equipmentCode(),
                        item.equipmentName(),
                        nullToEmpty(item.locationName()),
                        item.consumptionCount(), item.netQty(),
                        item.netCost());
            }
            autoSize(equipmentSheet, 6);

            Sheet locationSheet = workbook.createSheet("هزینه هر بخش");
            locationSheet.setRightToLeft(true);
            writeRow(locationSheet, 0, header, "بخش", "تعداد مصرف",
                    "مصرف خالص (تعداد)", "هزینه قطعات (تومان)");
            r = 1;
            for (InventoryDtos.LocationCost item : report.costByLocation()) {
                r = writeRow(locationSheet, r, null, item.locationName(),
                        item.consumptionCount(), item.netQty(),
                        item.netCost());
            }
            autoSize(locationSheet, 4);

            Sheet ordersSheet = workbook.createSheet("سفارش‌های باز");
            ordersSheet.setRightToLeft(true);
            writeRow(ordersSheet, 0, header, "شماره سفارش", "کد قطعه",
                    "نام قطعه", "تأمین‌کننده", "تعداد سفارش",
                    "تحویل‌گرفته‌شده", "باقی‌مانده", "قیمت واحد (تومان)",
                    "تاریخ مورد انتظار", "وضعیت", "معوق");
            r = 1;
            for (InventoryDtos.OrderSummary order : report.openOrders()) {
                r = writeRow(ordersSheet, r, null, order.orderNo(),
                        order.partCode(), order.partName(),
                        order.supplierName(), order.orderedQty(),
                        order.receivedQty(), order.remainingQty(),
                        order.unitPrice(),
                        order.expectedDate() == null ? ""
                                : JalaliDate.format(order.expectedDate()),
                        order.statusLabel(),
                        order.overdue() ? "بله" : "خیر");
            }
            autoSize(ordersSheet, 11);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "ساخت فایل اکسل گزارش انبار ممکن نشد.", ex);
        }
    }

    // ---------- نگاشت و کمکی ----------

    private InventoryDtos.PartSummary toSummary(Part part,
                                                List<PartEquipment> links,
                                                int openOrderQty,
                                                LocalDateTime lastMovement) {
        String state;
        String stateLabel;
        if (part.getCurrentStock() <= 0) {
            state = "OUT";
            stateLabel = "تمام‌شده";
        } else if (part.isLowStock()) {
            state = "LOW";
            stateLabel = "زیر حداقل";
        } else {
            state = "OK";
            stateLabel = "کافی";
        }
        return new InventoryDtos.PartSummary(part.getId(), part.getCode(),
                part.getName(), part.getCategory(),
                part.getCompatibleManufacturer(),
                part.getCompatibleModel(), part.getUnit(),
                part.getStorageLocation(), part.getPurchasePrice(),
                part.getAveragePrice(), part.getMinStock(),
                part.getCurrentStock(),
                part.effectivePrice().multiply(
                        BigDecimal.valueOf(part.getCurrentStock())),
                state, stateLabel, part.getSupplierName(),
                part.getWarehouseResponsible() == null ? null
                        : part.getWarehouseResponsible().getId(),
                part.getWarehouseResponsible() == null ? null
                        : part.getWarehouseResponsible().getFullName(),
                part.getDescription(), links.size(),
                links.stream().map(link -> link.getEquipment().getCode())
                        .toList(),
                openOrderQty, lastMovement);
    }

    private InventoryDtos.Movement toMovement(InventoryTransaction tx) {
        return new InventoryDtos.Movement(tx.getId(), tx.getType().name(),
                tx.getType().label(), tx.getQty(), tx.getUnitPrice(),
                tx.getBalanceAfter(), tx.getReason(),
                tx.getWorkOrder() == null ? null : tx.getWorkOrder().getId(),
                tx.getWorkOrder() == null ? null
                        : tx.getWorkOrder().getWoNo(),
                tx.getPurchaseOrder() == null ? null
                        : tx.getPurchaseOrder().getOrderNo(),
                tx.getCreatedBy() == null ? null
                        : tx.getCreatedBy().getFullName(),
                tx.getCreatedAt());
    }

    private InventoryDtos.Consumption toConsumption(
            WorkOrderPart consumption) {
        WorkOrder order = consumption.getWorkOrder();
        Equipment equipment = order.getEquipment();
        Part part = consumption.getPart();
        return new InventoryDtos.Consumption(consumption.getId(),
                order.getId(), order.getWoNo(), equipment.getId(),
                equipment.getCode(), equipment.getName(),
                locationName(equipment), part.getId(), part.getCode(),
                part.getName(), part.getUnit(), consumption.getQty(),
                consumption.getReturnedQty(), consumption.netQty(),
                consumption.getUnitPrice(), consumption.netCost(),
                consumption.getNote(),
                consumption.getCreatedBy() == null ? null
                        : consumption.getCreatedBy().getFullName(),
                consumption.getCreatedAt());
    }

    private InventoryDtos.OrderSummary toOrderSummary(
            PartPurchaseOrder order) {
        Part part = order.getPart();
        boolean overdue = order.getStatus().isOpen()
                && order.getExpectedDate() != null
                && order.getExpectedDate().isBefore(LocalDate.now());
        return new InventoryDtos.OrderSummary(order.getId(),
                order.getOrderNo(), part.getId(), part.getCode(),
                part.getName(), part.getUnit(), order.getSupplierName(),
                order.getSupplierContact(), order.getOrderedQty(),
                order.getReceivedQty(), order.remainingQty(),
                order.getUnitPrice(),
                (order.getUnitPrice() == null ? BigDecimal.ZERO
                        : order.getUnitPrice()).multiply(BigDecimal.valueOf(
                                order.getOrderedQty())),
                order.getExpectedDate(), order.getStatus().name(),
                order.getStatus().label(), overdue, order.getNote(),
                order.getCreatedBy() == null ? null
                        : order.getCreatedBy().getFullName(),
                order.getCreatedAt());
    }

    private InventoryDtos.NoticeLog toNoticeLog(NotificationLog log) {
        return new InventoryDtos.NoticeLog(log.getId(), log.getTriggerKey(),
                log.getRecipientName(), log.getDestination(),
                log.getChannel().name(), log.getStatus().name(),
                log.getMessage(), log.getCreatedAt());
    }

    private Map<Long, List<PartEquipment>> linksByPart() {
        return partEquipmentRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        link -> link.getPart().getId()));
    }

    private Map<Long, Integer> openOrderQtyByPart() {
        Map<Long, Integer> result = new LinkedHashMap<>();
        for (PartPurchaseOrder order : orderRepository.findAll()) {
            if (order.getStatus().isOpen()) {
                result.merge(order.getPart().getId(),
                        order.remainingQty(), Integer::sum);
            }
        }
        return result;
    }

    private Map<Long, LocalDateTime> lastMovementByPart() {
        Map<Long, LocalDateTime> result = new LinkedHashMap<>();
        for (InventoryTransaction tx : transactionRepository.findAll()) {
            if (tx.getCreatedAt() != null) {
                result.merge(tx.getPart().getId(), tx.getCreatedAt(),
                        (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        return result;
    }

    private Part requirePart(Long partId) {
        return partRepository.findById(partId)
                .orElseThrow(() -> new NotFoundException(
                        "قطعه یافت نشد: " + partId));
    }

    private PartPurchaseOrder requireOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException(
                        "سفارش خرید قطعه یافت نشد: " + orderId));
    }

    private WorkOrder requireWorkOrder(Long workOrderId) {
        return workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new NotFoundException(
                        "دستور کار یافت نشد: " + workOrderId));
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

    private static boolean contains(String value, String needle) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(needle);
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
            throw new ForbiddenException("مدیریت انبار قطعات (ثبت قطعه، "
                    + "ورود و تعدیل موجودی و سفارش خرید) فقط برای سرپرست "
                    + "نت، مسئول انبار و مدیر سیستم است.");
        }
    }

    private void requireOperate() {
        if (!hasAnyAuthority(OPERATE_AUTHORITIES)) {
            throw new ForbiddenException("مصرف و برگشت قطعه روی دستور "
                    + "کار فقط برای تکنسین، سرپرست نت و مدیر سیستم است.");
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
