package ir.negahdar.salamat.modules.pilot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.Role;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.RoleRepository;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.notification.model.EmailSettings;
import ir.negahdar.salamat.modules.notification.model.ReminderSettings;
import ir.negahdar.salamat.modules.notification.repository.EmailSettingsRepository;
import ir.negahdar.salamat.modules.notification.repository.ReminderSettingsRepository;
import ir.negahdar.salamat.modules.pilot.model.PilotChecklistState;
import ir.negahdar.salamat.modules.pilot.repository.PilotChecklistStateRepository;
import ir.negahdar.salamat.modules.pilot.repository.UserChangeHistoryRepository;
import ir.negahdar.salamat.modules.pilot.web.PilotDtos;
import ir.negahdar.salamat.modules.reports.repository.AccreditationSettingsRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * آماده‌سازی پایلوت (گام ۲۰): ماتریس نقش‌ها و مجوزها از داده واقعی
 * نقش‌ها، سابقه تغییر کاربر/نقش و چک‌لیست راه‌اندازی که هرجا ممکن
 * است وضعیتش خودکار از داده واقعی خوانده می‌شود و بقیه دستی تیک
 * می‌خورد. هیچ رمزی در خروجی‌ها نیست؛ فقط بود/نبود تنظیمات.
 */
@Service
@Transactional(readOnly = true)
public class PilotService {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final EquipmentRepository equipmentRepository;
    private final AccreditationSettingsRepository accreditationSettingsRepository;
    private final EmailSettingsRepository emailSettingsRepository;
    private final ReminderSettingsRepository reminderSettingsRepository;
    private final PilotChecklistStateRepository checklistRepository;
    private final UserChangeHistoryRepository changeHistoryRepository;
    private final BackupService backupService;
    private final boolean smsConfigured;
    private final boolean smtpEnvConfigured;
    private final ObjectMapper mapper = new ObjectMapper();

    public PilotService(RoleRepository roleRepository,
                        UserRepository userRepository,
                        EquipmentRepository equipmentRepository,
                        AccreditationSettingsRepository accreditationSettingsRepository,
                        EmailSettingsRepository emailSettingsRepository,
                        ReminderSettingsRepository reminderSettingsRepository,
                        PilotChecklistStateRepository checklistRepository,
                        UserChangeHistoryRepository changeHistoryRepository,
                        BackupService backupService,
                        @Value("${app.notification.sms.kavenegar.api-key:}")
                        String smsApiKey,
                        @Value("${spring.mail.host:}") String smtpHost) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.equipmentRepository = equipmentRepository;
        this.accreditationSettingsRepository = accreditationSettingsRepository;
        this.emailSettingsRepository = emailSettingsRepository;
        this.reminderSettingsRepository = reminderSettingsRepository;
        this.checklistRepository = checklistRepository;
        this.changeHistoryRepository = changeHistoryRepository;
        this.backupService = backupService;
        this.smsConfigured = smsApiKey != null && !smsApiKey.isBlank();
        this.smtpEnvConfigured = smtpHost != null && !smtpHost.isBlank();
    }

    // ---- نقش‌ها و مجوزها ----

    public PilotDtos.RolesMatrix rolesMatrix() {
        List<Role> roles = roleRepository.findAll();
        List<User> users = userRepository.findAll();
        Set<String> seen = new LinkedHashSet<>();
        List<PilotDtos.PermissionItem> permissions = new ArrayList<>();
        for (PermissionCatalog.Permission permission : PermissionCatalog.ALL) {
            permissions.add(new PilotDtos.PermissionItem(
                    permission.code(), permission.label(), permission.module()));
            seen.add(permission.code());
        }
        List<PilotDtos.RoleItem> roleItems = new ArrayList<>();
        for (Role role : roles) {
            List<String> codes = permissionCodes(role);
            for (String code : codes) {
                if (!"*".equals(code) && seen.add(code)) {
                    // مجوزی در داده نقش هست که در کاتالوگ نیست؛ پنهان نمی‌ماند.
                    permissions.add(new PilotDtos.PermissionItem(
                            code, code, "سایر"));
                }
            }
            long total = users.stream()
                    .filter(u -> u.getRole() != null
                            && role.getId().equals(u.getRole().getId()))
                    .count();
            long active = users.stream()
                    .filter(u -> u.isActive() && u.getRole() != null
                            && role.getId().equals(u.getRole().getId()))
                    .count();
            roleItems.add(new PilotDtos.RoleItem(role.getId(), role.getName(),
                    SecurityAuthorities.isAdmin(role), codes, active, total));
        }
        return new PilotDtos.RolesMatrix(permissions, roleItems);
    }

    public List<PilotDtos.UserChangeItem> userChanges() {
        return changeHistoryRepository.findTop50ByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(h -> new PilotDtos.UserChangeItem(h.getId(),
                        h.getActorName(), h.getTargetUsername(), h.getAction(),
                        actionLabel(h.getAction()), h.getDetail(),
                        h.getCreatedAt()))
                .toList();
    }

    private static String actionLabel(String action) {
        return switch (action == null ? "" : action) {
            case "CREATE" -> "ساخت کاربر";
            case "UPDATE" -> "ویرایش مشخصات";
            case "ROLE_CHANGE" -> "تغییر نقش";
            case "ACTIVATE" -> "فعال‌سازی";
            case "DEACTIVATE" -> "غیرفعال‌سازی";
            case "RESET_PASSWORD" -> "بازنشانی رمز";
            case "DELETE" -> "حذف کاربر";
            default -> action;
        };
    }

    private List<String> permissionCodes(Role role) {
        List<String> codes = new ArrayList<>();
        String json = role.getPermissions();
        if (json == null || json.isBlank()) {
            return codes;
        }
        try {
            for (JsonNode node : mapper.readTree(json)) {
                codes.add(node.asText());
            }
        } catch (Exception ignored) {
            // مجوز خراب در ماتریس خالی دیده می‌شود، نه خطای صفحه.
        }
        return codes;
    }

    // ---- چک‌لیست راه‌اندازی پایلوت ----

    private record CatalogItem(String key, String group, String title,
                               String description, String route,
                               boolean autoCounts) {
    }

    private static final List<CatalogItem> CATALOG = List.of(
            new CatalogItem("hospital-name", "اطلاعات بیمارستان",
                    "نام بیمارستان و واحد مهندسی پزشکی ثبت شد",
                    "در صفحه «بسته اسناد اعتباربخشی» نام واقعی بیمارستان و واحد را بگذارید تا روی گزارش‌ها بیاید.",
                    "reports", true),
            new CatalogItem("admin-hardening", "کاربران و نقش‌ها",
                    "رمز مدیر پیش‌فرض عوض و مدیر دوم ساخته شد",
                    "با کاربر admin وارد شوید، رمز را عوض کنید و یک مدیر سیستم دوم بسازید تا با رفتن یک نفر سامانه بی‌مدیر نماند.",
                    "users", true),
            new CatalogItem("users-roles", "کاربران و نقش‌ها",
                    "کاربران واقعی هر نقش تعریف شدند",
                    "سرپرست نت، تکنسین‌ها، درخواست‌کننده‌های بخش‌ها و مدیر بیمارستان با موبایل و ایمیل درست؛ کاربران نمونه غیرفعال شوند.",
                    "users", false),
            new CatalogItem("equipment-import", "دستگاه‌ها",
                    "دستگاه‌های واقعی وارد شدند",
                    "ایمپورت اکسل تجهیزات یا ثبت دستی با کد، بخش، محل و مسئول؛ داده نمونه پیش از شروع پایلوت پاک یا غیرفعال شود.",
                    "list", false),
            new CatalogItem("pm-plans", "دستگاه‌ها",
                    "برنامه PM و کالیبراسیون دستگاه‌های مهم تنظیم شد",
                    "برای دستگاه‌های بحرانی برنامه سرویس دوره‌ای، چک‌لیست و سررسید کالیبراسیون ثبت شود.",
                    "pm", false),
            new CatalogItem("email-settings", "ایمیل و پیامک",
                    "تنظیمات ایمیل (SMTP) بیمارستان وارد شد",
                    "در صفحه «یادآوری سررسید» مشخصات سرور ایمیل بیمارستان را بگذارید و ارسال آزمایشی بگیرید.",
                    "reminders", true),
            new CatalogItem("sms-settings", "ایمیل و پیامک",
                    "پنل پیامک تنظیم شد",
                    "کلید API و شماره فرستنده کاوه‌نگار در فایل .env سرور بیمارستان گذاشته شود (نه داخل برنامه).",
                    "reminders", true),
            new CatalogItem("reminder-live", "ایمیل و پیامک",
                    "حالت تست یادآوری خاموش شد",
                    "تا وقتی حالت تست روشن است پیام واقعی نمی‌رود؛ بعد از تست موفق ایمیل/پیامک آن را خاموش کنید.",
                    "reminders", true),
            new CatalogItem("backup-first", "پشتیبان‌گیری",
                    "اولین پشتیبان گرفته و بیرون سرور نگه داشته شد",
                    "از همین صفحه پشتیبان بگیرید، دانلود کنید و یک نسخه بیرون سرور بیمارستان نگه دارید.",
                    "pilot", true),
            new CatalogItem("backup-schedule", "پشتیبان‌گیری",
                    "پشتیبان‌گیری زمان‌بندی‌شده روشن است",
                    "پشتیبان روزانه خودکار (پیش‌فرض ساعت ۲:۳۰) و نگهداری چند نسخه آخر؛ در تنظیمات همین صفحه دیده می‌شود.",
                    "pilot", true),
            new CatalogItem("restore-drill", "پشتیبان‌گیری",
                    "بازیابی یک بار آزمایشی انجام شد",
                    "روی یک نسخه آزمایشی یا در ساعت خلوت، بازیابی را تمرین کنید تا روز حادثه اولین بار نباشد.",
                    "pilot", false),
            new CatalogItem("scenario-repair", "تست سناریوهای اصلی",
                    "سناریوی درخواست تعمیر تا تأیید بخش تست شد",
                    "درخواست‌کننده ثبت کند، سرپرست تبدیل و تخصیص دهد، تکنسین انجام دهد و بخش تحویل را تأیید کند.",
                    "repair", false),
            new CatalogItem("scenario-pm", "تست سناریوهای اصلی",
                    "سناریوی PM و چک‌لیست تصویری تست شد",
                    "یک سرویس دوره‌ای با چک‌لیست انجام و نتیجه و عکس آن در پرونده دستگاه دیده شود.",
                    "pmchecklist", false),
            new CatalogItem("scenario-reports", "تست سناریوهای اصلی",
                    "داشبورد مدیر و بسته اعتباربخشی بررسی شد",
                    "مدیر بیمارستان داشبورد و خروجی اکسل/PDF بسته اسناد را با داده واقعی ببیند.",
                    "reports", false),
            new CatalogItem("training", "آموزش",
                    "آموزش هر نقش انجام شد",
                    "صفحه «آموزش و راهنما» مسیر شروع هر نقش را دارد؛ با هر گروه یک بار گردش اصلی خودش را تمرین کنید.",
                    "help", false),
            new CatalogItem("network", "نصب و شبکه",
                    "نشانی ثابت سرور و دسترسی شبکه داخلی مشخص شد",
                    "سرور پایلوت آی‌پی ثابت در شبکه بیمارستان داشته باشد و کاربران با همان نشانی وارد شوند؛ پورت‌های داخلی روی اینترنت باز نباشد.",
                    "help", false));

    public PilotDtos.Checklist checklist() {
        Map<String, PilotChecklistState> states = checklistRepository.findAll()
                .stream().collect(Collectors.toMap(
                        PilotChecklistState::getItemKey, Function.identity()));
        List<PilotDtos.ChecklistItem> items = new ArrayList<>();
        for (CatalogItem catalog : CATALOG) {
            AutoCheck auto = autoCheck(catalog.key());
            PilotChecklistState state = states.get(catalog.key());
            boolean manualDone = state != null && state.isDone();
            boolean done = manualDone
                    || (catalog.autoCounts()
                            && Boolean.TRUE.equals(auto.satisfied()));
            items.add(new PilotDtos.ChecklistItem(catalog.key(),
                    catalog.group(), catalog.title(), catalog.description(),
                    catalog.route(), auto.satisfied(), auto.detail(),
                    manualDone, done,
                    state == null ? null : state.getNote(),
                    state == null ? null : state.getUpdatedBy(),
                    state == null ? null : state.getUpdatedAt()));
        }
        int doneCount = (int) items.stream()
                .filter(PilotDtos.ChecklistItem::done).count();
        int percent = items.isEmpty() ? 100
                : (int) Math.round(doneCount * 100.0 / items.size());
        return new PilotDtos.Checklist(items, doneCount, items.size(), percent);
    }

    @Transactional
    public PilotDtos.Checklist updateChecklistItem(
            String key, boolean done, String note, String actor) {
        boolean known = CATALOG.stream().anyMatch(c -> c.key().equals(key));
        if (!known) {
            throw new NotFoundException("مورد چک‌لیست پیدا نشد: " + key);
        }
        PilotChecklistState state = checklistRepository.findById(key)
                .orElseGet(() -> {
                    PilotChecklistState fresh = new PilotChecklistState();
                    fresh.setItemKey(key);
                    return fresh;
                });
        state.setDone(done);
        state.setNote(note == null || note.isBlank() ? null : note.trim());
        state.setUpdatedBy(actor);
        state.setUpdatedAt(LocalDateTime.now());
        checklistRepository.save(state);
        return checklist();
    }

    private record AutoCheck(Boolean satisfied, String detail) {
    }

    private AutoCheck autoCheck(String key) {
        return switch (key) {
            case "hospital-name" -> {
                String name = accreditationSettingsRepository
                        .findById(1L)
                        .map(s -> s.getHospitalName())
                        .orElse(null);
                boolean real = name != null && !name.isBlank()
                        && !name.contains("نمونه");
                yield new AutoCheck(real, real
                        ? "نام ثبت‌شده: " + name
                        : "هنوز نام نمونه است؛ نام واقعی بیمارستان را ثبت کنید.");
            }
            case "admin-hardening" -> {
                long admins = userRepository.findAll().stream()
                        .filter(u -> u.isActive()
                                && SecurityAuthorities.isAdmin(u.getRole()))
                        .count();
                yield new AutoCheck(admins >= 2,
                        admins + " مدیر سیستم فعال وجود دارد"
                                + (admins >= 2 ? "."
                                        : "؛ مدیر دوم بسازید و رمز پیش‌فرض را عوض کنید."));
            }
            case "users-roles" -> {
                Map<String, Long> byRole = userRepository.findAll().stream()
                        .filter(User::isActive)
                        .collect(Collectors.groupingBy(
                                u -> u.getRole() == null ? "بدون نقش"
                                        : u.getRole().getName(),
                                Collectors.counting()));
                String detail = byRole.entrySet().stream()
                        .map(e -> e.getKey() + ": " + e.getValue())
                        .collect(Collectors.joining("، "));
                yield new AutoCheck(null,
                        "کاربران فعال فعلی — " + detail
                                + " (داده نمونه هم در این شمارش هست؛ بعد از تعریف کاربران واقعی دستی تیک بزنید).");
            }
            case "equipment-import" -> new AutoCheck(null,
                    equipmentRepository.count() + " دستگاه در سامانه هست"
                            + " (داده نمونه هم در این شمارش هست؛ بعد از ورود دستگاه‌های واقعی دستی تیک بزنید).");
            case "email-settings" -> {
                boolean configured = smtpEnvConfigured
                        || emailSettingsRepository.findById(EmailSettings.SINGLETON_ID)
                                .map(s -> s.getHost() != null
                                        && !s.getHost().isBlank())
                                .orElse(false);
                yield new AutoCheck(configured, configured
                        ? "سرور ایمیل تنظیم شده است."
                        : "سرور ایمیل هنوز تنظیم نشده است.");
            }
            case "sms-settings" -> new AutoCheck(smsConfigured, smsConfigured
                    ? "کلید پنل پیامک در سرور تنظیم شده است."
                    : "کلید پنل پیامک در .env سرور نیست.");
            case "reminder-live" -> {
                ReminderSettings settings = reminderSettingsRepository
                        .findById(ReminderSettings.SINGLETON_ID).orElse(null);
                boolean live = settings != null && settings.isEnabled()
                        && !settings.isDryRun();
                yield new AutoCheck(live, settings == null
                        ? "تنظیمات یادآوری پیدا نشد."
                        : !settings.isEnabled()
                                ? "یادآوری خاموش است."
                                : settings.isDryRun()
                                        ? "حالت تست روشن است؛ پیام واقعی نمی‌رود."
                                        : "یادآوری زنده است و حالت تست خاموش است.");
            }
            case "backup-first" -> {
                int count = backupService.listBackups().size();
                yield new AutoCheck(count > 0, count > 0
                        ? count + " پشتیبان روی سرور هست."
                        : "هنوز پشتیبانی گرفته نشده است.");
            }
            case "backup-schedule" -> {
                boolean enabled = backupService.settings().scheduleEnabled();
                yield new AutoCheck(enabled, enabled
                        ? "پشتیبان‌گیری روزانه خودکار روشن است؛ "
                                + backupService.settings().retention()
                                + " نسخه آخر نگه داشته می‌شود."
                        : "پشتیبان‌گیری خودکار خاموش است (BACKUP_ENABLED).");
            }
            default -> new AutoCheck(null, null);
        };
    }
}
