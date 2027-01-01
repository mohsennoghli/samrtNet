package ir.negahdar.salamat.modules.appsettings.web;

import ir.negahdar.salamat.modules.appsettings.service.AppSettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * تنظیمات عمومی برنامه: خواندن برای همه کاربران واردشده (برای ساخت QR)،
 * تغییر فقط مدیر سیستم (در SecurityConfig محافظت می‌شود).
 */
@RestController
@RequestMapping("/api/app-settings")
public class AppSettingsController {

    private final AppSettingsService service;

    public AppSettingsController(AppSettingsService service) {
        this.service = service;
    }

    @GetMapping
    public AppSettingsDtos.Response getSettings() {
        return service.getSettings();
    }

    @PutMapping
    public AppSettingsDtos.Response updateSettings(
            @Valid @RequestBody AppSettingsDtos.Update dto) {
        return service.updateSettings(dto);
    }
}
