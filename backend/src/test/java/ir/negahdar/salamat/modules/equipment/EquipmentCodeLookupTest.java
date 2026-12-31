package ir.negahdar.salamat.modules.equipment;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * پیدا کردن دستگاه با کد برای اسکن QR/بارکد برچسب و ورود دستی کد:
 * کد دقیق، کد با حروف کوچک و ارقام فارسی پیدا می‌شوند و کد ناموجود
 * خطای فارسی «پیدا نشد» می‌دهد. دسته ۳ = مانیتورینگ (MON).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EquipmentCodeLookupTest {

    @Autowired
    private MockMvc mockMvc;

    private String token;

    @BeforeEach
    void loginAndCreate() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ali.rezaei\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        token = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(body).path("token").asText();

        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"QR-MON-9001","name":"مانیتور برچسب QR","categoryId":3}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void findByExactCode() throws Exception {
        mockMvc.perform(get("/api/equipment/by-code/QR-MON-9001")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("QR-MON-9001"))
                .andExpect(jsonPath("$.name").value("مانیتور برچسب QR"));
    }

    @Test
    void findByCodeIgnoresCaseAndPersianDigits() throws Exception {
        // حروف کوچک و ارقام فارسی (ورود دستی با صفحه‌کلید فارسی)
        mockMvc.perform(get("/api/equipment/by-code/qr-mon-۹۰۰۱")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("QR-MON-9001"));
    }

    @Test
    void unknownCodeReturnsPersianNotFound() throws Exception {
        mockMvc.perform(get("/api/equipment/by-code/NOPE-404")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("پیدا نشد")))
                .andExpect(jsonPath("$.message", containsString("NOPE-404")));
    }

    @Test
    void lookupRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/equipment/by-code/QR-MON-9001"))
                .andExpect(status().isUnauthorized());
    }
}
