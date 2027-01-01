package ir.negahdar.salamat.modules.appsettings.service;

import ir.negahdar.salamat.modules.appsettings.model.AppSettings;
import ir.negahdar.salamat.modules.appsettings.repository.AppSettingsRepository;
import ir.negahdar.salamat.modules.appsettings.web.AppSettingsDtos;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * آدرس عمومی برنامه برای QR برچسب دستگاه. اگر مدیر آدرسی تعیین نکند،
 * فرانت‌اند آدرس فعلی مرورگر را به کار می‌برد؛ آدرس localhost پذیرفته نمی‌شود
 * چون گوشی هنگام اسکن QR آن را روی خودش باز می‌کند و به برنامه نمی‌رسد.
 */
@Service
public class AppSettingsService {

    private final AppSettingsRepository repository;

    public AppSettingsService(AppSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public AppSettingsDtos.Response getSettings() {
        String value = repository.findById(AppSettings.SINGLETON_ID)
                .map(AppSettings::getPublicBaseUrl)
                .orElse(null);
        return new AppSettingsDtos.Response(value == null ? "" : value);
    }

    @Transactional
    public AppSettingsDtos.Response updateSettings(AppSettingsDtos.Update dto) {
        String normalized = normalizePublicBaseUrl(dto == null ? null : dto.publicBaseUrl());
        AppSettings settings = repository.findById(AppSettings.SINGLETON_ID)
                .orElseGet(AppSettings::new);
        settings.setPublicBaseUrl(normalized);
        repository.save(settings);
        return new AppSettingsDtos.Response(normalized == null ? "" : normalized);
    }

    static String normalizePublicBaseUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("آدرس عمومی برنامه معتبر نیست");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new IllegalArgumentException("آدرس عمومی برنامه باید با http:// یا https:// شروع شود");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("آدرس عمومی برنامه معتبر نیست");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (lowerHost.equals("localhost") || lowerHost.equals("127.0.0.1") || lowerHost.equals("::1")) {
            throw new IllegalArgumentException(
                    "آدرس localhost برای QR قابل استفاده نیست؛ آی‌پی شبکه محلی یا دامنه بیمارستان را وارد کنید");
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("آدرس عمومی برنامه نباید نام کاربری، پارامتر یا بخش # داشته باشد");
        }
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        while (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        String port = uri.getPort() >= 0 ? ":" + uri.getPort() : "";
        String displayHost = host.contains(":") ? "[" + host + "]" : host;
        return scheme + "://" + displayHost + port + path;
    }
}
