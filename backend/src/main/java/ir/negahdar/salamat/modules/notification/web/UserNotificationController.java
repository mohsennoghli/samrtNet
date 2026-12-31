package ir.negahdar.salamat.modules.notification.web;

import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * اعلان‌های داخل برنامهٔ خود کاربر (زنگوله بالای صفحه).
 * مسیر جدا از /api/notifications است که تنظیمات یادآوری سررسید و فقط
 * برای مدیر سیستم است.
 */
@RestController
@RequestMapping("/api/my-notifications")
public class UserNotificationController {

    private final InAppNotificationService notificationService;

    public UserNotificationController(InAppNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public UserNotificationDtos.Listing listMine(
            @AuthenticationPrincipal AppUserDetails principal) {
        return notificationService.listMine(principal.getUserId());
    }

    @PostMapping("/{id}/read")
    public UserNotificationDtos.Response markRead(
            @AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long id) {
        return notificationService.markRead(principal.getUserId(), id);
    }
}
