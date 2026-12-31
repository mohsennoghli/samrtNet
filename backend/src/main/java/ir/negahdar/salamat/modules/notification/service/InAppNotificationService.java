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
        notify(userIds, excludeUserId, title, message, workOrderId, null);
    }

    /** اعلان فراخوان (گام ۹)؛ کلیک روی آن صفحه فراخوان‌ها را باز می‌کند. */
    public int notifyRecall(Collection<Long> userIds, String title,
                            String message, Long recallId) {
        return notify(userIds, null, title, message, null, recallId);
    }

    private int notify(Collection<Long> userIds, Long excludeUserId,
                       String title, String message, Long workOrderId,
                       Long recallId) {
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
            UserNotification notification = new UserNotification();
            notification.setUser(user);
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setWorkOrderId(workOrderId);
            notification.setRecallId(recallId);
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
                n.getRecallId(), n.isRead(), n.getCreatedAt());
    }
}
