package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.unplanned.model.AcceptanceDecision;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderAcceptance;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPriority;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderSyncOperation;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderAcceptanceRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderSyncOperationRepository;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WorkOrderServiceImpl implements WorkOrderService {

    /** گذرهای مجاز وضعیت دستور کار */
    private static final Map<WorkOrderStatus, Set<WorkOrderStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(WorkOrderStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.NEW, Set.of(WorkOrderStatus.ASSIGNED, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.ASSIGNED, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.IN_PROGRESS, Set.of(
                WorkOrderStatus.WAITING_PART, WorkOrderStatus.WAITING_DECISION,
                WorkOrderStatus.DONE, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.WAITING_PART, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.WAITING_DECISION, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CLOSED));
        // انجام‌شده (DONE) یعنی در انتظار تأیید بخش؛ بستن آن فقط با تأیید
        // تحویل (decideAcceptance) ممکن است، نه با تغییر وضعیت دستی.
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.DONE, Set.of());
        // برگشت برای اصلاح: تکنسین دوباره شروع می‌کند یا نتیجه اصلاح‌شده را ثبت می‌کند.
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.RETURNED, Set.of(
                WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.DONE, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.CLOSED, Set.of());
    }

    /** برچسب فارسی وضعیت‌ها برای پیام‌های تعارض همگام‌سازی. */
    private static final Map<WorkOrderStatus, String> STATUS_LABELS = new EnumMap<>(WorkOrderStatus.class);

    static {
        STATUS_LABELS.put(WorkOrderStatus.NEW, "جدید");
        STATUS_LABELS.put(WorkOrderStatus.ASSIGNED, "ارجاع شده");
        STATUS_LABELS.put(WorkOrderStatus.IN_PROGRESS, "در حال انجام");
        STATUS_LABELS.put(WorkOrderStatus.WAITING_PART, "در انتظار قطعه");
        STATUS_LABELS.put(WorkOrderStatus.WAITING_DECISION, "در انتظار تصمیم");
        STATUS_LABELS.put(WorkOrderStatus.DONE, "انجام‌شده، در انتظار تأیید بخش");
        STATUS_LABELS.put(WorkOrderStatus.RETURNED, "برگشت برای اصلاح");
        STATUS_LABELS.put(WorkOrderStatus.CLOSED, "بسته شده");
    }

    /** سقف حجم تصویر امضا (بایت PNG) تا دیتابیس با امضای بزرگ پر نشود. */
    private static final int MAX_SIGNATURE_BYTES = 512 * 1024;

    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderSyncOperationRepository syncOperationRepository;
    private final WorkOrderAcceptanceRepository acceptanceRepository;
    private final UserRepository userRepository;
    private final InAppNotificationService notificationService;

    public WorkOrderServiceImpl(WorkOrderRepository workOrderRepository,
                                WorkOrderSyncOperationRepository syncOperationRepository,
                                WorkOrderAcceptanceRepository acceptanceRepository,
                                UserRepository userRepository,
                                InAppNotificationService notificationService) {
        this.workOrderRepository = workOrderRepository;
        this.syncOperationRepository = syncOperationRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    @Override
    public List<WorkOrderDtos.Response> list(Long equipmentId, WorkOrderStatus status) {
        List<WorkOrder> orders;
        if (equipmentId != null && status != null) {
            orders = workOrderRepository.findByEquipmentIdAndStatus(equipmentId, status);
        } else if (equipmentId != null) {
            orders = workOrderRepository.findByEquipmentId(equipmentId);
        } else if (status != null) {
            orders = workOrderRepository.findByStatus(status);
        } else {
            orders = workOrderRepository.findAll();
        }
        return toResponses(orders);
    }

    @Transactional(readOnly = true)
    @Override
    public WorkOrderDtos.Response getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    /**
     * تغییر وضعیت با اعتبارسنجی گذر مجاز؛
     * بستن (CLOSED) زمان بسته‌شدن را ثبت می‌کند و وضعیت تجهیز را به ACTIVE برمی‌گرداند.
     */
    @Override
    public WorkOrderDtos.Response updateStatus(Long id, String newStatusRaw) {
        WorkOrder workOrder = findOrThrow(id);
        WorkOrderStatus newStatus;
        try {
            newStatus = WorkOrderStatus.valueOf(newStatusRaw.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("وضعیت نامعتبر: " + newStatusRaw);
        }
        WorkOrderStatus current = workOrder.getStatus();
        if (newStatus == WorkOrderStatus.RETURNED) {
            throw new IllegalStateException(
                    "«برگشت برای اصلاح» فقط با رد تحویل توسط بخش درخواست‌کننده ثبت می‌شود");
        }
        if (current == WorkOrderStatus.DONE && newStatus == WorkOrderStatus.CLOSED) {
            throw new IllegalStateException(
                    "دستور کار انجام‌شده در انتظار تأیید بخش است و فقط با تأیید تحویل "
                            + "بخش درخواست‌کننده (با امضا) بسته می‌شود");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(newStatus)) {
            throw new IllegalStateException("گذر وضعیت از «" + STATUS_LABELS.get(current)
                    + "» به «" + STATUS_LABELS.get(newStatus) + "» مجاز نیست");
        }
        workOrder.setStatus(newStatus);
        if (newStatus == WorkOrderStatus.CLOSED) {
            workOrder.setClosedAt(LocalDateTime.now());
            Equipment equipment = workOrder.getEquipment();
            equipment.setStatus(EquipmentStatus.ACTIVE);
        }
        return toResponse(workOrderRepository.save(workOrder));
    }

    @Override
    public WorkOrderDtos.Response complete(Long id, WorkOrderDtos.Complete dto) {
        WorkOrder workOrder = findOrThrow(id);
        WorkOrderStatus current = workOrder.getStatus();
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(WorkOrderStatus.DONE)) {
            throw new IllegalStateException(
                    "ثبت نتیجه از وضعیت «" + STATUS_LABELS.get(current)
                            + "» مجاز نیست؛ اول دستور کار را به «در حال انجام» ببرید");
        }
        workOrder.setLaborHours(dto.laborHours());
        workOrder.setCompletedAt(dto.completedAt());
        workOrder.setDelayReason(dto.delayReason() == null ? null : dto.delayReason().trim());
        workOrder.setCompletionNotes(dto.completionNotes() == null ? null : dto.completionNotes().trim());
        workOrder.setStatus(WorkOrderStatus.DONE);
        WorkOrder saved = workOrderRepository.save(workOrder);
        notifyAcceptanceNeeded(saved, null);
        return toResponse(saved);
    }

    /**
     * تأیید/رد تحویل (گام ۶). قواعد دسترسی:
     * تکنسین انجام‌دهنده کار خودش را تأیید نمی‌کند مگر مدیر سیستم باشد؛
     * اگر دستور کار از درخواست تعمیر آمده، فقط همان درخواست‌کننده بخش
     * (یا سرپرست نت/مدیر سیستم) تصمیم می‌گیرد؛ دستور کار بدون درخواست
     * (مثل PM) را هر دارنده مجوز work_order:accept می‌تواند تأیید کند.
     */
    @Override
    public WorkOrderDtos.Response decideAcceptance(Long id, Long userId, boolean isAdmin,
                                                   boolean canAccept, boolean canManage,
                                                   WorkOrderDtos.AcceptanceRequest dto) {
        WorkOrder workOrder = findOrThrow(id);
        if (workOrder.getStatus() != WorkOrderStatus.DONE) {
            throw new IllegalStateException(
                    "تأیید یا رد تحویل فقط برای دستور کار «انجام‌شده، در انتظار تأیید بخش» "
                            + "ممکن است؛ وضعیت فعلی «" + STATUS_LABELS.get(workOrder.getStatus()) + "» است");
        }
        AcceptanceDecision decision;
        try {
            decision = AcceptanceDecision.valueOf(dto.decision().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("تصمیم نامعتبر است؛ تأیید (APPROVED) یا رد (REJECTED) را انتخاب کنید");
        }
        User decider = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("کاربر یافت نشد: " + userId));

        boolean isAssignee = workOrder.getAssignedTo() != null
                && workOrder.getAssignedTo().getId().equals(userId);
        if (isAssignee && !isAdmin) {
            throw new ForbiddenException(
                    "تکنسین نمی‌تواند انجام کار خودش را تأیید کند؛ تحویل باید توسط بخش "
                            + "درخواست‌کننده یا سرپرست نت تأیید شود");
        }
        Long requesterId = workOrder.getRequest() == null
                ? null : workOrder.getRequest().getRequester().getId();
        boolean eligible = isAdmin || canManage
                || (canAccept && (requesterId == null || requesterId.equals(userId)))
                || userId.equals(requesterId);
        if (!eligible) {
            throw new ForbiddenException(requesterId != null
                    ? "فقط درخواست‌کننده همین دستور کار (بخش درخواست‌کننده)، سرپرست نت یا مدیر سیستم "
                            + "می‌تواند تحویل را تأیید یا رد کند"
                    : "برای تأیید تحویل، مجوز تأیید بخش (درخواست‌کننده/سرپرست نت) لازم است");
        }

        String reason = dto.reason() == null ? null : dto.reason().trim();
        if (decision == AcceptanceDecision.REJECTED && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("دلیل رد تحویل الزامی است تا تکنسین بداند چه چیزی را اصلاح کند");
        }
        String signature = validateSignature(dto.signatureImage(),
                decision == AcceptanceDecision.APPROVED);

        WorkOrderAcceptance acceptance = new WorkOrderAcceptance();
        acceptance.setWorkOrder(workOrder);
        acceptance.setDecision(decision);
        acceptance.setDecidedBy(decider);
        acceptance.setSignerName(dto.signerName().trim());
        acceptance.setReason(reason == null || reason.isBlank() ? null : reason);
        acceptance.setSignatureImage(signature);
        acceptance.setDecidedAt(LocalDateTime.now());
        acceptanceRepository.save(acceptance);

        if (decision == AcceptanceDecision.APPROVED) {
            workOrder.setStatus(WorkOrderStatus.CLOSED);
            workOrder.setClosedAt(LocalDateTime.now());
            workOrder.getEquipment().setStatus(EquipmentStatus.ACTIVE);
        } else {
            workOrder.setStatus(WorkOrderStatus.RETURNED);
            workOrder.setClosedAt(null);
            if (workOrder.getEquipment().getStatus() != EquipmentStatus.SCRAPPED) {
                workOrder.getEquipment().setStatus(EquipmentStatus.IN_REPAIR);
            }
        }
        WorkOrder saved = workOrderRepository.save(workOrder);

        List<Long> notifyIds = new ArrayList<>();
        if (saved.getAssignedTo() != null) {
            notifyIds.add(saved.getAssignedTo().getId());
        }
        if (saved.getSupervisor() != null) {
            notifyIds.add(saved.getSupervisor().getId());
        }
        if (decision == AcceptanceDecision.APPROVED) {
            notificationService.notifyUsers(notifyIds, userId, "تحویل تأیید شد",
                    "تحویل دستور کار " + saved.getWoNo() + " (" + saved.getEquipment().getName()
                            + ") توسط «" + acceptance.getSignerName()
                            + "» تأیید و دستور کار بسته شد.",
                    saved.getId());
        } else {
            notificationService.notifyUsers(notifyIds, userId, "برگشت برای اصلاح",
                    "تحویل دستور کار " + saved.getWoNo() + " (" + saved.getEquipment().getName()
                            + ") توسط «" + acceptance.getSignerName() + "» رد شد. دلیل: " + reason,
                    saved.getId());
        }
        return toResponse(saved);
    }

    /** امضای دستی باید PNG واقعیِ canvas باشد؛ در تأیید الزامی است. */
    private String validateSignature(String signatureImage, boolean required) {
        if (signatureImage == null || signatureImage.isBlank()) {
            if (required) {
                throw new IllegalArgumentException(
                        "امضای دستی تأییدکننده الزامی است؛ روی کادر امضا با انگشت یا ماوس امضا کنید");
            }
            return null;
        }
        String prefix = "data:image/png;base64,";
        String value = signatureImage.trim();
        if (!value.startsWith(prefix)) {
            throw new IllegalArgumentException("تصویر امضا معتبر نیست؛ دوباره روی کادر امضا امضا کنید");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(value.substring(prefix.length()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("تصویر امضا معتبر نیست؛ دوباره روی کادر امضا امضا کنید");
        }
        // امضای PNG با بایت‌های ثابت شروع می‌شود؛ فایل دیگری به جای امضا قبول نیست.
        if (bytes.length < 8 || bytes.length > MAX_SIGNATURE_BYTES
                || (bytes[0] & 0xFF) != 0x89 || bytes[1] != 'P'
                || bytes[2] != 'N' || bytes[3] != 'G') {
            throw new IllegalArgumentException(
                    "تصویر امضا معتبر یا بیش از حد بزرگ است؛ دوباره روی کادر امضا امضا کنید");
        }
        return value;
    }

    /** اعلان «در انتظار تأیید بخش» برای درخواست‌کننده و سرپرست نت. */
    private void notifyAcceptanceNeeded(WorkOrder workOrder, Long excludeUserId) {
        List<Long> notifyIds = new ArrayList<>();
        if (workOrder.getRequest() != null) {
            notifyIds.add(workOrder.getRequest().getRequester().getId());
        }
        if (workOrder.getSupervisor() != null) {
            notifyIds.add(workOrder.getSupervisor().getId());
        }
        notificationService.notifyUsers(notifyIds, excludeUserId, "در انتظار تأیید بخش",
                "دستور کار " + workOrder.getWoNo() + " (" + workOrder.getEquipment().getName()
                        + ") انجام شد و در انتظار تأیید تحویل بخش است.",
                workOrder.getId());
    }

    @Transactional(readOnly = true)
    @Override
    public List<WorkOrderDtos.Response> listMine(Long userId) {
        return toResponses(workOrderRepository.findByAssignedToIdOrderByOpenedAtDesc(userId));
    }

    /**
     * همگام‌سازی صف آفلاین: هر عملیات جدا سنجیده می‌شود تا تعارض یکی،
     * بقیه را از بین نبرد. نتیجه هر عملیات با clientOpId ذخیره می‌شود؛
     * ارسال دوباره همان عملیات، نتیجه قبلی را برمی‌گرداند (ALREADY_APPLIED
     * برای اعمال‌شده‌ها) و چیزی دوباره اعمال نمی‌شود. در تعارض، وضعیت
     * سرور دست‌نخورده می‌ماند و ثبت تکنسین روی گوشی نگه داشته می‌شود.
     */
    @Override
    public WorkOrderDtos.SyncResponse sync(Long userId, boolean canManage,
                                           WorkOrderDtos.SyncRequest request) {
        List<WorkOrderDtos.SyncResult> results = new ArrayList<>();
        for (WorkOrderDtos.SyncOperation op : request.operations()) {
            results.add(syncOne(userId, canManage, op));
        }
        return new WorkOrderDtos.SyncResponse(results);
    }

    private WorkOrderDtos.SyncResult syncOne(Long userId, boolean canManage,
                                             WorkOrderDtos.SyncOperation op) {
        String action = op.action() == null ? "" : op.action().trim().toUpperCase();
        var previous = syncOperationRepository.findByClientOpId(op.clientOpId());
        if (previous.isPresent()) {
            WorkOrderSyncOperation stored = previous.get();
            WorkOrder current = workOrderRepository.findById(op.workOrderId()).orElse(null);
            String outcome = WorkOrderSyncOperation.APPLIED.equals(stored.getOutcome())
                    ? "ALREADY_APPLIED" : stored.getOutcome();
            return new WorkOrderDtos.SyncResult(op.clientOpId(), op.workOrderId(), outcome,
                    stored.getMessage(),
                    current == null ? null : current.getStatus().name(),
                    current == null ? null : toResponse(current));
        }

        WorkOrder workOrder = workOrderRepository.findById(op.workOrderId()).orElse(null);
        if (workOrder == null) {
            return record(userId, op, action, WorkOrderSyncOperation.REJECTED,
                    "دستور کار در سرور پیدا نشد (ممکن است حذف شده باشد)؛ ثبت آفلاین شما روی گوشی نگه داشته شد تا گم نشود.",
                    null);
        }

        if (!canManage && workOrder.getAssignedTo() != null
                && !workOrder.getAssignedTo().getId().equals(userId)) {
            return record(userId, op, action, WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور به «"
                            + workOrder.getAssignedTo().getFullName()
                            + "» ارجاع شده است؛ ثبت آفلاین شما اعمال نشد و روی گوشی نگه داشته شد.",
                    workOrder);
        }

        WorkOrderStatus current = workOrder.getStatus();
        return switch (action) {
            case "START" -> syncStart(userId, op, workOrder, current);
            case "COMPLETE" -> syncComplete(userId, op, workOrder, current);
            case "STATUS" -> syncStatus(userId, op, workOrder, current);
            default -> record(userId, op, action, WorkOrderSyncOperation.REJECTED,
                    "نوع عملیات آفلاین نامعتبر است: " + op.action(), workOrder);
        };
    }

    private WorkOrderDtos.SyncResult syncStart(Long userId, WorkOrderDtos.SyncOperation op,
                                               WorkOrder workOrder, WorkOrderStatus current) {
        if (current == WorkOrderStatus.IN_PROGRESS) {
            return record(userId, op, "START", WorkOrderSyncOperation.APPLIED,
                    "شروع کار دستور " + workOrder.getWoNo() + " همگام شد (در سرور هم «در حال انجام» بود).",
                    workOrder);
        }
        if (current == WorkOrderStatus.DONE || current == WorkOrderStatus.CLOSED) {
            return record(userId, op, "START", WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور «" + STATUS_LABELS.get(current)
                            + "» است؛ شروع کاری که آفلاین ثبت کرده بودید اعمال نشد و روی گوشی نگه داشته شد.",
                    workOrder);
        }
        // NEW/ASSIGNED/WAITING_*: شروع کار یعنی پذیرش و رفتن به «در حال انجام».
        workOrder.setStatus(WorkOrderStatus.IN_PROGRESS);
        workOrderRepository.save(workOrder);
        return record(userId, op, "START", WorkOrderSyncOperation.APPLIED,
                "شروع کار دستور " + workOrder.getWoNo() + " همگام شد.", workOrder);
    }

    private WorkOrderDtos.SyncResult syncComplete(Long userId, WorkOrderDtos.SyncOperation op,
                                                  WorkOrder workOrder, WorkOrderStatus current) {
        if (op.laborHours() == null || op.laborHours().compareTo(BigDecimal.ZERO) < 0
                || op.completedAt() == null) {
            return record(userId, op, "COMPLETE", WorkOrderSyncOperation.REJECTED,
                    "ثبت اتمام کار ناقص است (ساعت کار یا تاریخ انجام ندارد)؛ روی گوشی نگه داشته شد تا اصلاح شود.",
                    workOrder);
        }
        if (current == WorkOrderStatus.DONE || current == WorkOrderStatus.CLOSED) {
            return record(userId, op, "COMPLETE", WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور قبلاً «" + STATUS_LABELS.get(current)
                            + "» شده است؛ شرح و ساعت کاری که آفلاین ثبت کرده بودید اعمال نشد و روی گوشی نگه داشته شد تا با سرپرست بررسی شود.",
                    workOrder);
        }
        // از هر وضعیت باز (حتی اگر شروع کار آفلاین به سرور نرسیده باشد) اتمام
        // ثبت می‌شود تا کار انجام‌شده تکنسین به خاطر یک گذر میانی گم نشود.
        workOrder.setLaborHours(op.laborHours());
        workOrder.setCompletedAt(op.completedAt());
        workOrder.setDelayReason(op.delayReason() == null ? null : op.delayReason().trim());
        workOrder.setCompletionNotes(op.completionNotes() == null ? null : op.completionNotes().trim());
        workOrder.setStatus(WorkOrderStatus.DONE);
        workOrderRepository.save(workOrder);
        notifyAcceptanceNeeded(workOrder, userId);
        return record(userId, op, "COMPLETE", WorkOrderSyncOperation.APPLIED,
                "اتمام کار دستور " + workOrder.getWoNo()
                        + " همگام شد و در انتظار تأیید تحویل بخش است.",
                workOrder);
    }

    private WorkOrderDtos.SyncResult syncStatus(Long userId, WorkOrderDtos.SyncOperation op,
                                                WorkOrder workOrder, WorkOrderStatus current) {
        WorkOrderStatus target;
        try {
            target = WorkOrderStatus.valueOf(
                    op.targetStatus() == null ? "" : op.targetStatus().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return record(userId, op, "STATUS", WorkOrderSyncOperation.REJECTED,
                    "وضعیت مقصد نامعتبر است: " + op.targetStatus(), workOrder);
        }
        if (target == WorkOrderStatus.DONE || target == WorkOrderStatus.RETURNED) {
            return record(userId, op, "STATUS", WorkOrderSyncOperation.CONFLICT,
                    "وضعیت «" + STATUS_LABELS.get(target) + "» با تغییر وضعیت ساده ثبت نمی‌شود؛ "
                            + "انجام کار با ثبت نتیجه و برگشت برای اصلاح با رد تحویل بخش است. "
                            + "ثبت آفلاین شما روی گوشی نگه داشته شد.",
                    workOrder);
        }
        if (target == current) {
            return record(userId, op, "STATUS", WorkOrderSyncOperation.APPLIED,
                    "وضعیت دستور " + workOrder.getWoNo() + " همگام شد (در سرور هم «"
                            + STATUS_LABELS.get(current) + "» بود).", workOrder);
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            return record(userId, op, "STATUS", WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور «" + STATUS_LABELS.get(current)
                            + "» است و نمی‌توان آن را به «" + STATUS_LABELS.get(target)
                            + "» برد؛ ثبت آفلاین شما روی گوشی نگه داشته شد.", workOrder);
        }
        workOrder.setStatus(target);
        if (target == WorkOrderStatus.CLOSED) {
            workOrder.setClosedAt(LocalDateTime.now());
            workOrder.getEquipment().setStatus(EquipmentStatus.ACTIVE);
        }
        workOrderRepository.save(workOrder);
        return record(userId, op, "STATUS", WorkOrderSyncOperation.APPLIED,
                "وضعیت دستور " + workOrder.getWoNo() + " به «" + STATUS_LABELS.get(target)
                        + "» همگام شد.", workOrder);
    }

    private WorkOrderDtos.SyncResult record(Long userId, WorkOrderDtos.SyncOperation op,
                                            String action, String outcome, String message,
                                            WorkOrder workOrder) {
        WorkOrderSyncOperation stored = new WorkOrderSyncOperation();
        stored.setClientOpId(op.clientOpId());
        stored.setUserId(userId);
        stored.setWorkOrderId(op.workOrderId());
        stored.setAction(action.isBlank() ? "UNKNOWN" : action);
        stored.setOutcome(outcome);
        stored.setMessage(message);
        stored.setCreatedAt(LocalDateTime.now());
        syncOperationRepository.save(stored);
        return new WorkOrderDtos.SyncResult(op.clientOpId(), op.workOrderId(), outcome, message,
                workOrder == null ? null : workOrder.getStatus().name(),
                workOrder == null ? null : toResponse(workOrder));
    }

    @Override
    public WorkOrderDtos.Response assign(Long id, Long assigneeId, Long actorId) {
        WorkOrder workOrder = findOrThrow(id);
        if (workOrder.getStatus() == WorkOrderStatus.DONE
                || workOrder.getStatus() == WorkOrderStatus.CLOSED) {
            throw new IllegalStateException("دستور کار " + workOrder.getWoNo()
                    + " «" + STATUS_LABELS.get(workOrder.getStatus())
                    + "» است و تخصیص آن ممکن نیست");
        }
        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new NotFoundException("کاربر یافت نشد: " + assigneeId));
        if (!assignee.isActive()) {
            throw new IllegalStateException("کاربر «" + assignee.getFullName()
                    + "» غیرفعال است و دستور کار به او تخصیص داده نمی‌شود");
        }
        workOrder.setAssignedTo(assignee);
        if (workOrder.getStatus() == WorkOrderStatus.NEW) {
            workOrder.setStatus(WorkOrderStatus.ASSIGNED);
        }
        WorkOrder saved = workOrderRepository.save(workOrder);
        // اعلان داخل برنامه به تکنسین؛ اگر خودش تخصیص داده، اعلان لازم نیست.
        notificationService.notifyUsers(List.of(assignee.getId()), actorId,
                "دستور کار به شما ارجاع شد",
                "دستور کار " + saved.getWoNo() + " (" + saved.getEquipment().getName()
                        + ") با اولویت " + saved.getPriority().name()
                        + " به شما تخصیص داده شد.",
                saved.getId());
        return toResponse(saved);
    }

    private WorkOrder requireEditable(Long id, String action) {
        WorkOrder workOrder = findOrThrow(id);
        if (workOrder.getStatus() == WorkOrderStatus.CLOSED) {
            throw new IllegalStateException("دستور کار " + workOrder.getWoNo()
                    + " بسته‌شده است و " + action + " آن ممکن نیست");
        }
        return workOrder;
    }

    @Override
    public WorkOrderDtos.Response changePriority(Long id, String priority) {
        WorkOrder workOrder = requireEditable(id, "تغییر اولویت");
        workOrder.setPriority(WorkOrderPriority.valueOf(priority.trim().toUpperCase()));
        return toResponse(workOrderRepository.save(workOrder));
    }

    @Override
    public WorkOrderDtos.Response changeSupervisor(Long id, Long supervisorId) {
        WorkOrder workOrder = requireEditable(id, "تغییر سرپرست");
        workOrder.setSupervisor(supervisorId == null ? null
                : userRepository.findById(supervisorId)
                        .orElseThrow(() -> new NotFoundException("کاربر یافت نشد: " + supervisorId)));
        return toResponse(workOrderRepository.save(workOrder));
    }

    @Override
    public WorkOrderDtos.Response changeDelayReason(Long id, String delayReason) {
        WorkOrder workOrder = requireEditable(id, "تغییر علت تأخیر");
        workOrder.setDelayReason(delayReason == null ? null : delayReason.trim());
        return toResponse(workOrderRepository.save(workOrder));
    }

    @Override
    public WorkOrderDtos.Response changeCompletionNotes(Long id, String completionNotes) {
        WorkOrder workOrder = requireEditable(id, "تغییر شرح نتیجه");
        workOrder.setCompletionNotes(completionNotes == null ? null : completionNotes.trim());
        return toResponse(workOrderRepository.save(workOrder));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByEquipmentId(Long equipmentId) {
        return workOrderRepository.existsByEquipmentId(equipmentId);
    }

    @Override
    public WorkOrder findOrThrow(Long id) {
        return workOrderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("دستور کار یافت نشد: " + id));
    }

    @Override
    public WorkOrderDtos.Response toResponse(WorkOrder w) {
        return toResponse(w, acceptanceRepository
                .findByWorkOrderIdOrderByDecidedAtAscIdAsc(w.getId()));
    }

    private List<WorkOrderDtos.Response> toResponses(List<WorkOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Map<Long, List<WorkOrderAcceptance>> byWorkOrder = acceptanceRepository
                .findByWorkOrderIdInOrderByDecidedAtAscIdAsc(
                        orders.stream().map(WorkOrder::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(a -> a.getWorkOrder().getId()));
        return orders.stream()
                .map(w -> toResponse(w, byWorkOrder.getOrDefault(w.getId(), List.of())))
                .toList();
    }

    private WorkOrderDtos.Response toResponse(WorkOrder w, List<WorkOrderAcceptance> acceptances) {
        return new WorkOrderDtos.Response(
                w.getId(), w.getWoNo(),
                w.getEquipment().getId(), w.getEquipment().getName(),
                w.getRequest() == null ? null : w.getRequest().getId(),
                w.getRequest() == null ? null : w.getRequest().getRequester().getId(),
                w.getRequest() == null ? null : w.getRequest().getRequester().getFullName(),
                w.getType().name(),
                w.getAssignedTo() == null ? null : w.getAssignedTo().getId(),
                w.getAssignedTo() == null ? null : w.getAssignedTo().getFullName(),
                w.getSupervisor() == null ? null : w.getSupervisor().getId(),
                w.getSupervisor() == null ? null : w.getSupervisor().getFullName(),
                w.getFailureMode() == null ? null : w.getFailureMode().getId(),
                w.getFailureCause() == null ? null : w.getFailureCause().getId(),
                w.getPriority().name(), w.getStatus().name(),
                w.getDowntimeHours(), w.getLaborHours(),
                w.getOpenedAt(), w.getClosedAt(),
                w.getCompletedAt(), w.getDelayReason(), w.getCompletionNotes(),
                acceptances.stream()
                        .map(a -> new WorkOrderDtos.AcceptanceResponse(
                                a.getId(), a.getDecision().name(),
                                a.getDecidedBy().getId(), a.getDecidedBy().getFullName(),
                                a.getSignerName(), a.getReason(), a.getSignatureImage(),
                                a.getDecidedAt()))
                        .toList()
        );
    }
}
