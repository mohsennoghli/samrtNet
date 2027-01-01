package ir.negahdar.salamat.modules.appsettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.appsettings.service.AppSettingsService;
import ir.negahdar.salamat.modules.appsettings.web.AppSettingsDtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * آدرس عمومی برنامه برای QR برچسب دستگاه: آی‌پی شبکه محلی و دامنه بیمارستان
 * پذیرفته و نرمال می‌شود، localhost رد می‌شود، خواندن برای کاربر واردشده و
 * تغییر فقط مدیر سیستم است و CORS آی‌پی شبکه محلی را اجازه می‌دهد.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AppSettingsServiceTest {

    @Autowired
    private AppSettingsService appSettings;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void lanAddressSavedAndNormalized() {
        AppSettingsDtos.Response saved = appSettings.updateSettings(
                new AppSettingsDtos.Update(" http://192.168.1.10:5173/ "));
        assertEquals("http://192.168.1.10:5173", saved.publicBaseUrl());
        assertEquals("http://192.168.1.10:5173",
                appSettings.getSettings().publicBaseUrl());

        AppSettingsDtos.Response domain = appSettings.updateSettings(
                new AppSettingsDtos.Update("https://negahdar.hospital.local/"));
        assertEquals("https://negahdar.hospital.local", domain.publicBaseUrl());

        AppSettingsDtos.Response cleared = appSettings.updateSettings(
                new AppSettingsDtos.Update(""));
        assertEquals("", cleared.publicBaseUrl());
    }

    @Test
    void localhostAndInvalidAddressesRejected() {
        assertThrows(IllegalArgumentException.class, () ->
                appSettings.updateSettings(
                        new AppSettingsDtos.Update("http://localhost:5173")));
        assertThrows(IllegalArgumentException.class, () ->
                appSettings.updateSettings(
                        new AppSettingsDtos.Update("http://127.0.0.1:5173")));
        assertThrows(IllegalArgumentException.class, () ->
                appSettings.updateSettings(
                        new AppSettingsDtos.Update("192.168.1.10:5173")));
        assertThrows(IllegalArgumentException.class, () ->
                appSettings.updateSettings(
                        new AppSettingsDtos.Update("http://192.168.1.10:5173/?x=1")));
    }

    @Test
    void apiReadForLoggedInUserAndWriteAdminOnly() throws Exception {
        String adminToken = login("admin", "123456");
        mockMvc.perform(put("/api/app-settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicBaseUrl\":\"http://192.168.1.10:5173\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicBaseUrl")
                        .value("http://192.168.1.10:5173"));

        String technicianToken = login("reza.mohammadi", "123456");
        mockMvc.perform(get("/api/app-settings")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicBaseUrl")
                        .value("http://192.168.1.10:5173"));
        mockMvc.perform(put("/api/app-settings")
                        .header("Authorization", "Bearer " + technicianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicBaseUrl\":\"http://192.168.1.11:5173\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void corsAllowsLanOrigin() throws Exception {
        mockMvc.perform(options("/api/equipment")
                        .header("Origin", "http://192.168.1.10:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin",
                        "http://192.168.1.10:5173"));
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
