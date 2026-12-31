package ir.negahdar.salamat.modules.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.notification.service.EmailSettingsService;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * تنظیم سرور ایمیل داخل برنامه: ذخیره در دیتابیس، رمز در پاسخ برنمی‌گردد،
 * رمز خالی یعنی قبلی بماند و تنظیم دیتابیس بر env اولویت دارد.
 * در تست هیچ ایمیل واقعی ارسال نمی‌شود.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmailSettingsServiceTest {

    @Autowired
    private EmailSettingsService emailSettings;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void initiallyUnconfiguredWithoutEnv() {
        ReminderDtos.EmailSettingsResponse settings = emailSettings.getSettings();
        assertFalse(settings.configured());
        assertFalse(settings.passwordSet());
        assertFalse(settings.fromDatabase());
        assertEquals(587, settings.port());
    }

    @Test
    void saveReadAndBlankPasswordKeepsPrevious() {
        ReminderDtos.EmailSettingsResponse saved = emailSettings.updateSettings(
                new ReminderDtos.EmailSettingsUpdate("smtp.gmail.com", 587,
                        "negahdar@example.com", "app-password-1",
                        "negahdar@example.com", "STARTTLS"));
        assertTrue(saved.configured());
        assertTrue(saved.fromDatabase());
        assertTrue(saved.passwordSet());
        assertEquals("smtp.gmail.com", saved.host());

        // رمز خالی: رمز قبلی می‌ماند، بقیه به‌روز می‌شود.
        emailSettings.updateSettings(new ReminderDtos.EmailSettingsUpdate(
                "smtp.gmail.com", 587, "other@example.com", "",
                "other@example.com", "STARTTLS"));
        assertEquals("app-password-1", emailSettings.effective().password());
        assertEquals("other@example.com", emailSettings.effective().username());
        assertEquals("smtp.gmail.com", emailSettings.buildMailSender().getHost());
        assertEquals(587, emailSettings.buildMailSender().getPort());
    }

    @Test
    void databaseSettingsWinOverEnvDefaults() {
        emailSettings.updateSettings(new ReminderDtos.EmailSettingsUpdate(
                "mail.hospital.ir", 465, "a@hospital.ir", "secret",
                "a@hospital.ir", "SSL"));
        EmailSettingsService.Effective effective = emailSettings.effective();
        assertEquals("mail.hospital.ir", effective.host());
        assertEquals(465, effective.port());
        assertEquals("SSL", effective.securityMode());
        assertTrue(emailSettings.isConfigured());
    }

    @Test
    void invalidSecurityModeRejected() {
        assertThrows(IllegalArgumentException.class, () ->
                emailSettings.updateSettings(new ReminderDtos.EmailSettingsUpdate(
                        "smtp.gmail.com", 587, "a@b.ir", "x", "a@b.ir", "MAYBE")));
    }

    @Test
    void apiIsAdminOnlyAndNeverReturnsPassword() throws Exception {
        String adminToken = login("admin", "123456");
        mockMvc.perform(put("/api/notifications/email-settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"host\":\"smtp.gmail.com\",\"port\":587,"
                                + "\"username\":\"negahdar@example.com\","
                                + "\"password\":\"top-secret-value\","
                                + "\"mailFrom\":\"negahdar@example.com\","
                                + "\"securityMode\":\"STARTTLS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.passwordSet").value(true))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("top-secret-value"))));

        mockMvc.perform(get("/api/notifications/email-settings")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.host").value("smtp.gmail.com"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("top-secret-value"))));

        String technicianToken = login("reza.mohammadi", "123456");
        mockMvc.perform(get("/api/notifications/email-settings")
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
