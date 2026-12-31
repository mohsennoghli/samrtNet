package ir.negahdar.salamat.modules.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * یادآوری سررسید روی داده نمونه H2: برنامه‌های نمونه نسبت به امروز
 * سررسیدهای +۳۰، +۱۵، ۵- (عقب‌افتاده)، +۷، +۴۵ و +۶۰ روز دارند؛
 * با تنظیم پیش‌فرض (۳۰،۷،۱،۰ و گیرنده مسئول+سرپرست و هر دو کانال)
 * امروز چهار برنامه نوبت یادآوری دارند. حالت تست پیش‌فرض روشن است،
 * پس هیچ پیام واقعی ارسال نمی‌شود.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReminderServiceTest {

    private static final Long ADMIN_ID = 5L;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void defaultSettingsAreDryRunBothChannels() {
        ReminderDtos.SettingsResponse settings = reminderService.getSettings();
        assertTrue(settings.enabled());
        assertEquals("BOTH", settings.channel());
        assertEquals(List.of(30, 7, 1, 0), settings.daysBefore());
        assertEquals("BOTH", settings.recipientMode());
        assertTrue(settings.dryRun());
        assertFalse(settings.emailConfigured());
        assertFalse(settings.smsConfigured());
    }

    @Test
    void runCreatesDryRunRemindersAndNeverDuplicates() {
        ReminderDtos.RunResult first = reminderService.runForDate(LocalDate.now());
        assertTrue(first.enabled());
        assertEquals(7, first.plansChecked());
        // برنامه +۳۰: مسئول همان سرپرست است (۱ گیرنده × ۲ کانال)
        // دو برنامه عقب‌افتاده (سی‌تی‌اسکن و گاز طبی مرکزی گام ۸): هر کدام ۱ گیرنده × ۲ کانال
        // برنامه +۷: مسئول و سرپرست جدا (۲ گیرنده × ۲ کانال)
        // فراخوان باز معوق Philips (گام ۹): مسئول دستگاه و سرپرست (۲ گیرنده × ۲ کانال)
        // هشدار انقضای قرارداد (گام ۱۰): ۹۰ و ۳۰ روزه هر کدام ۱ گیرنده × ۲ کانال،
        // معوق آنالایزر ۲ گیرنده × ۲ کانال؛ هشدار ۷ روزه سونوگرافی از قبل
        // لاگ نمونه دارد و تکراری حساب می‌شود (۲ تکراری)
        // هشدار انقضای گارانتی (گام ۱۰): ۹۰ و ۳۰ روزه هر کدام ۱ گیرنده × ۲ کانال،
        // ۷ روزه الکتروکاردیوگراف ۲ گیرنده × ۲ کانال منهای ۱ لاگ نمونه پیامک
        // هشدار برگشت جایگزین معوق (گام ۱۱): تحویل‌گیرنده، مسئول دستگاه
        // اصلی و سرپرست (۳ گیرنده × ۲ کانال) منهای ۱ لاگ نمونه پیامک سرپرست
        // هم‌مدل‌های گام ۱۳: PM معوق مانیتور ICU (مسئول و سرپرست جدا،
        // ۲ گیرنده × ۲ کانال) و سررسید فردای ونتیلاتور سوم (مسئول همان
        // سرپرست، ۱ گیرنده × ۲ کانال)
        // هشدار پیدا نشد و UTL (گام ۱۲): جستجوی معوق آنالایزر مسئول
        // جستجو و سرپرست (۲ گیرنده × ۲ کانال) منهای ۱ لاگ نمونه پیامک
        // سرپرست، و UTL آمبولانس مسئول دستگاه و سرپرست (۲ × ۲)
        // هشدار حداقل موجودی انبار (گام ۱۴): المنت اتوکلاو زیر حداقل و
        // باتری مانیتور تمام‌شده، هر کدام مسئول انبار و سرپرست
        // (۲ گیرنده × ۲ کانال)
        // PM چهل‌روز معوق دستگاه بیهوشی بحرانی (گام ۱۹): مسئول همان
        // سرپرست است (۱ گیرنده × ۲ کانال)
        assertEquals(57, first.remindersCreated());
        assertEquals(57, first.dryRun());
        assertEquals(0, first.sent());
        assertEquals(5, first.duplicatesSkipped());

        ReminderDtos.RunResult second = reminderService.runForDate(LocalDate.now());
        assertEquals(0, second.remindersCreated());
        assertEquals(62, second.duplicatesSkipped());
        // ۴۷ لاگ اجرای امروز + ۲ لاگ نمونه فراخوان وزارت (گام ۹)
        // + ۳ لاگ نمونه هشدار انقضای قرارداد/گارانتی (گام ۱۰)
        // + ۱ لاگ نمونه هشدار برگشت جایگزین معوق (گام ۱۱)
        // + ۱ لاگ نمونه هشدار جستجوی معوق آنالایزر (گام ۱۲)
        // + ۱ لاگ نمونه هشدار گروهی هم‌مدل‌ها (گام ۱۳)؛ فهرست سقف ۵۰ دارد
        assertEquals(50, reminderService.listLogs(50).size());
    }

    @Test
    void withoutDryRunUnconfiguredChannelsAreLoggedNotCrash() {
        reminderService.updateSettings(new ReminderDtos.SettingsUpdate(
                true, "BOTH", List.of(30, 7, 1, 0), "08:00", "BOTH", 1,
                "یادآوری {equipment} {dueDate}", false));
        ReminderDtos.RunResult result = reminderService.runForDate(LocalDate.now());
        assertEquals(57, result.remindersCreated());
        assertEquals(57, result.notConfigured());
        assertEquals(0, result.sent());
        // لاگ‌های تازه همه «پیکربندی نشده»اند؛ لاگ‌های نمونه فراخوان وزارت
        // (گام ۹) و هشدار انقضای قرارداد/گارانتی (گام ۱۰) از قبل با
        // وضعیت حالت تست در لاگ هست.
        assertEquals(57, reminderService.listLogs(100).stream()
                .filter(l -> "NOT_CONFIGURED".equals(l.status())).count());
    }

    @Test
    void disabledSettingsSendNothing() {
        reminderService.updateSettings(new ReminderDtos.SettingsUpdate(
                false, "SMS", List.of(7), "09:30", "RESPONSIBLE", 0,
                "یادآوری {equipment}", true));
        ReminderDtos.RunResult result = reminderService.runForDate(LocalDate.now());
        assertFalse(result.enabled());
        assertEquals(0, result.remindersCreated());
    }

    @Test
    void invalidChannelIsRejected() {
        assertThrows(IllegalArgumentException.class, () ->
                reminderService.updateSettings(new ReminderDtos.SettingsUpdate(
                        true, "PIGEON", List.of(7), "08:00", "BOTH", 1,
                        "یادآوری", true)));
    }

    @Test
    void testSendGoesToAdminInDryRun() {
        ReminderDtos.TestResult result = reminderService.sendTest(ADMIN_ID);
        assertEquals(2, result.logs().size());
        assertTrue(result.logs().stream().allMatch(l -> "DRY_RUN".equals(l.status())));
        assertTrue(result.logs().stream().anyMatch(l -> "SMS".equals(l.channel())));
        assertTrue(result.logs().stream().anyMatch(l -> "EMAIL".equals(l.channel())));
    }

    @Test
    void jalaliConversionIsCorrect() {
        assertEquals("1405/10/09", JalaliDate.format(LocalDate.of(2026, 12, 30)));
        assertEquals("1403/01/01", JalaliDate.format(LocalDate.of(2024, 3, 20)));
    }

    @Test
    void apiIsAdminOnly() throws Exception {
        String adminToken = login("admin", "123456");
        mockMvc.perform(get("/api/notifications/settings")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.channel").value("BOTH"));

        String technicianToken = login("reza.mohammadi", "123456");
        mockMvc.perform(get("/api/notifications/settings")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isForbidden());
    }

    private String login(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username
                                + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readTree(body).path("token").asText();
    }
}
