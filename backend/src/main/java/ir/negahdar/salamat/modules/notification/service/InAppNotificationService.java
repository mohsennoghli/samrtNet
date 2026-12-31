package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.notification.model.UserNotification;
import ir.negahdar.salamat.modules.notification.repository.UserNotificationRepository;
import ir.negahdar.salamat.modules.notification.web.UserNotificationDtos;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * اعلان داخل برنامه (زنگوله بالای صفحه): ساختن اعلان برای یک یا چند کاربر
 * و خواندن/خوانده‌کردن اعلان‌های خود کاربر. پیامک و ایمیل یادآوری سررسید
 * جدا از این است و در ReminderService انجام می‌شود.
 */
@Service
@Transactional
public class InAppNotificationService {

    private final UserNotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public InAppNotificationService(UserNotificationRepository notificationRepository,
                                    UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /**
     * برای هر کاربر یک اعلان می‌سازد؛ شناسه تکراری و خالی نادیده گرفته
     * می‌شود و excludeUserId (کسی که خودش کار را انجام داده) اعلان نمی‌گیرد.
     */
    public void notifyUsers(Collection<Long> userIds, Long excludeUserId,
                            String title, String message, Long workOrderId) {
        notify(userIds, excludeUserId, title, message, workOrderId, null,
                null, null, null, null, null, null, null);
    }

    /** اعلان فراخوان (گام ۹)؛ کلیک روی آن صفحه فراخوان‌ها را باز می‌کند. */
    public int notifyRecall(Collection<Long> userIds, String title,
                            String message, Long recallId) {
        return notify(userIds, null, title, message, null, recallId,
                null, null, null, null, null, null, null);
    }

    /**
     * اعلان هشدار انقضای قرارداد (گام ۱۰)؛ کلیک صفحه قراردادها را باز
     * می‌کند و همان کلید ماشه به همان کاربر دوبار اعلان نمی‌سازد.
     */
    public int notifyContract(Collection<Long> userIds, String title,
                              String message, Long contractId,
                              String triggerKey) {
        return notify(userIds, null, title, message, null, null,
                contractId, null, null, null, triggerKey, null, null);
    }

    /**
     * اعلان مربوط به دستگاه (گام ۱۸، دستیار چتی)؛ کلیک پرونده دستگاه
     * را باز می‌کند. triggerKey یکتا از تکرار جلوگیری می‌کند.
     */
    public int notifyEquipment(Collection<Long> userIds, Long excludeUserId,
                               String title, String message, Long equipmentId,
                               String triggerKey) {
        return notify(userIds, excludeUserId, title, message, null, null,
                null, equipmentId, null, null, triggerKey, null, null);
    }

    /** اعلان هشدار انقضای گارانتی (گام ۱۰)؛ کلیک پرونده دستگاه را باز می‌کند. */
    public int notifyWarranty(Collection<Long> userIds, String title,
                              String message, Long equipmentId,
                              String triggerKey) {
        return notify(userIds, null, title, message, null, null,
                null, equipmentId, null, null, triggerKey, null, null);
    }

    /**
     * اعلان هشدار برگشت دستگاه جایگزین (گام ۱۱)؛ کلیک صفحه
     * جایگزین‌ها را باز می‌کند و همان کلید ماشه به همان کاربر دوبار
     * اعلان نمی‌سازد.
     */
    public int notifyLoaner(Collection<Long> userIds, String title,
                            String message, Long loanerAssignmentId,
                            String triggerKey) {
        return notify(userIds, null, title, message, null, null,
                null, null, loanerAssignmentId, null, triggerKey, null, null);
    }

    /**
     * اعلان هشدار دستگاه پیدا‌نشده و UTL (گام ۱۲)؛ کلیک صفحه پیدا
     * نشد و UTL را باز می‌کند و همان کلید ماشه به همان کاربر دوبار
     * اعلان نمی‌سازد.
     */
    public int notifyMissing(Collection<Long> userIds, String title,
                             String message, Long missingCaseId,
                             String triggerKey) {
        return notify(userIds, null, title, message, null, null,
                null, null, null, missingCaseId, triggerKey, null, null);
    }

    /**
     * اعلان هشدار گروهی دستگاه‌های هم‌مدل (گام ۱۳)؛ کلیک روی آن صفحه
     * هم‌مدل‌ها را باز می‌کند. هر هشدار اقدام تازه‌ای است و اعلانش
     * تکراری حساب نمی‌شود.
     */
    public int notifySameModel(Collection<Long> userIds, String title,
                               String message, Long groupActionId) {
        return notify(userIds, null, title, message, null, null,
                null, null, null, null, null, groupActionId, null);
    }

    /**
     * اعلان هشدار حداقل موجودی قطعه (گام ۱۴)؛ کلیک روی آن صفحه انبار
     * قطعات را باز می‌کند و همان کلید ماشه به همان کاربر دوبار اعلان
     * نمی‌سازد.
     */
    public int notifyPart(Collection<Long> userIds, String title,
                          String message, Long partId, String triggerKey) {
        return notify(userIds, null, title, message, null, null,
                null, null, null, null, triggerKey, null, partId);
    }

    private int notify(Collection<Long> userIds, Long excludeUserId,
                       String title, String message, Long workOrderId,
                       Long recallId, Long serviceContractId,
                       Long equipmentId, Long loanerAssignmentId,
                       Long missingCaseId, String triggerKey,
                       Long groupActionId, Long partId) {
        LinkedHashSet<Long> targets = new LinkedHashSet<>();
        for (Long userId : userIds) {
            if (userId != null && !userId.equals(excludeUserId)) {
                targets.add(userId);
            }
        }
        int created = 0;
        for (Long userId : targets) {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null || !user.isActive()) {
                continue;
            }
            if (triggerKey != null && serviceContractId != null
                    && notificationRepository
                            .existsByUserIdAndServiceContractIdAndTriggerKey(
                                    userId, serviceContractId, triggerKey)) {
                continue;
            }
            if (triggerKey != null && equipmentId != null
                    && notificationRepository
                            .existsByUserIdAndEquipmentIdAndTriggerKey(
                                    userId, equipmentId, triggerKey)) {
                continue;
            }
            if (triggerKey != null && loanerAssignmentId != null
                    && notificationRepository
                            .existsByUserIdAndLoanerAssignmentIdAndTriggerKey(
                                    userId, loanerAssignmentId, triggerKey)) {
                continue;
            }
            if (triggerKey != null && missingCaseId != null
                    && notificationRepository
                            .existsByUserIdAndMissingCaseIdAndTriggerKey(
                                    userId, missingCaseId, triggerKey)) {
                continue;
            }
            if (triggerKey != null && partId != null
                    && notificationRepository
                            .existsByUserIdAndPartIdAndTriggerKey(
                                    userId, partId, triggerKey)) {
                continue;
            }
            UserNotification notification = new UserNotification();
            notification.setUser(user);
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setWorkOrderId(workOrderId);
            notification.setRecallId(recallId);
            notification.setServiceContractId(serviceContractId);
            notification.setEquipmentId(equipmentId);
            notification.setLoanerAssignmentId(loanerAssignmentId);
            notification.setMissingCaseId(missingCaseId);
            notification.setGroupActionId(groupActionId);
            notification.setPartId(partId);
            notification.setTriggerKey(triggerKey);
            notification.setRead(false);
            notification.setCreatedAt(LocalDateTime.now());
            notificationRepository.save(notification);
            created++;
        }
        return created;
    }

    @Transactional(readOnly = true)
    public UserNotificationDtos.Listing listMine(Long userId) {
        List<UserNotificationDtos.Response> items = notificationRepository
                .findTop50ByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream().map(InAppNotificationService::toResponse).toList();
        long unread = notificationRepository.countByUserIdAndReadFalse(userId);
        return new UserNotificationDtos.Listing(items, unread);
    }

    public UserNotificationDtos.Response markRead(Long userId, Long notificationId) {
        UserNotification notification = notificationRepository
                .findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotFoundException("اعلان یافت نشد: " + notificationId));
        notification.setRead(true);
        return toResponse(notificationRepository.save(notification));
    }

    private static UserNotificationDtos.Response toResponse(UserNotification n) {
        return new UserNotificationDtos.Response(
                n.getId(), n.getTitle(), n.getMessage(), n.getWorkOrderId(),
                n.getRecallId(), n.getServiceContractId(), n.getEquipmentId(),
                n.getLoanerAssignmentId(), n.getMissingCaseId(), n.getGroupActionId(), n.getPartId(),
                n.isRead(), n.getCreatedAt());
    }
}
