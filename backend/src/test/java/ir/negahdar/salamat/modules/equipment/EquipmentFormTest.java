package ir.negahdar.salamat.modules.equipment;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * فرم ثبت و ویرایش دستگاه روی داده نمونه H2:
 * کد خودکار یکتا وقتی کد خالی است، کد دستی با بررسی تکراری نبودن،
 * سریال یکتا، اعتبارسنجی فیلدهای لازم و تاریخ‌ها با پیام فارسی،
 * ویرایش کامل فرم (شامل پاک کردن فیلد اختیاری و ثبت سابقه وضعیت)
 * و گزینه‌های انتخابی فرم.
 * دسته ۳ = مانیتورینگ (MON)، مکان ۳ = ICU، کاربر ۱ = سرپرست نت.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EquipmentFormTest {

    @Autowired
    private MockMvc mockMvc;

    private String token;

    @BeforeEach
    void login() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ali.rezaei\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        token = new ObjectMapper().readTree(body).path("token").asText();
    }

    @Test
    void createWithBlankCodeGeneratesUniqueAutoCode() throws Exception {
        String first = createEquipment("""
                {"code":"","name":"مانیتور تست یک","categoryId":3,"locationId":3,
                 "responsibleUserId":1,"model":"TestMon X1","serialNo":"TEST-SN-001",
                 "purchaseDate":"2024-01-10","warrantyEnd":"2027-01-10"}
                """);
        JsonNode firstNode = new ObjectMapper().readTree(first);
        String firstCode = firstNode.path("code").asText();
        org.junit.jupiter.api.Assertions.assertTrue(firstCode.startsWith("MON-"),
                "کد خودکار باید با پیشوند دسته شروع شود: " + firstCode);
        org.junit.jupiter.api.Assertions.assertEquals("ACTIVE", firstNode.path("status").asText());

        String second = createEquipment("""
                {"name":"مانیتور تست دو","categoryId":3}
                """);
        String secondCode = new ObjectMapper().readTree(second).path("code").asText();
        org.junit.jupiter.api.Assertions.assertNotEquals(firstCode, secondCode);
    }

    @Test
    void createWithManualCodeAndDuplicateCodeIsRejected() throws Exception {
        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"HOSP-MON-900","name":"مانیتور با کد دستی","categoryId":3}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("HOSP-MON-900"));

        // همان کد با حروف کوچک هم تکراری حساب می‌شود
        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"hosp-mon-900","name":"مانیتور دوم","categoryId":3}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("کد دستگاه تکراری است")));
    }

    @Test
    void duplicateSerialIsRejectedButBlankSerialIsAllowed() throws Exception {
        createEquipment("""
                {"name":"دستگاه سریال‌دار","categoryId":3,"serialNo":"DUP-SN-1"}
                """);
        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"دستگاه دوم","categoryId":3,"serialNo":"dup-sn-1"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("شماره سریال تکراری است")));

        // چند دستگاه بدون سریال نباید با هم تداخل کنند
        createEquipment("""
                {"name":"دستگاه بدون سریال یک","categoryId":3,"serialNo":""}
                """);
        createEquipment("""
                {"name":"دستگاه بدون سریال دو","categoryId":3,"serialNo":"  "}
                """);
    }

    @Test
    void validationErrorsArePersian() throws Exception {
        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("نام دستگاه الزامی است")))
                .andExpect(jsonPath("$.message", containsString("دسته‌بندی دستگاه الزامی است")));

        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"کد فارسی","name":"دستگاه","categoryId":3}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("کد دستگاه فقط می‌تواند")));

        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"دستگاه","categoryId":3,
                                 "purchaseDate":"2024-05-01","warrantyEnd":"2024-04-01"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message",
                        containsString("پایان گارانتی نمی‌تواند قبل از تاریخ خرید باشد")));

        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"دستگاه","categoryId":3,"purchaseDate":"2999-01-01"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("تاریخ خرید نمی‌تواند در آینده باشد")));

        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"دستگاه","categoryId":99999}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("دسته‌بندی انتخاب‌شده یافت نشد")));
    }

    @Test
    void updateEditsAllFieldsAndRecordsStatusHistory() throws Exception {
        String created = createEquipment("""
                {"name":"مانیتور قبل از ویرایش","categoryId":3,"model":"OldModel",
                 "serialNo":"EDIT-SN-1","locationId":3,"responsibleUserId":1}
                """);
        JsonNode createdNode = new ObjectMapper().readTree(created);
        long id = createdNode.path("id").asLong();
        String code = createdNode.path("code").asText();

        // ویرایش کامل: نام و وضعیت عوض، مدل و سریال پاک، مکان عوض می‌شود
        mockMvc.perform(put("/api/equipment/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","name":"مانیتور بعد از ویرایش","categoryId":3,
                                 "model":"","serialNo":"","locationId":4,"status":"IN_REPAIR"}
                                """.formatted(code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("مانیتور بعد از ویرایش"))
                .andExpect(jsonPath("$.status").value("IN_REPAIR"))
                .andExpect(jsonPath("$.model").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.serialNo").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.locationName").value("CCU"));

        // سابقه وضعیت: ثبت دستگاه + تغییر وضعیت
        mockMvc.perform(get("/api/equipment/" + id + "/complete-record")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusHistory.length()").value(2))
                .andExpect(jsonPath("$.statusHistory[1].status").value("IN_REPAIR"));
    }

    @Test
    void updateRejectsDuplicateCodeAndSerialOfOtherEquipment() throws Exception {
        String first = createEquipment("""
                {"code":"EDIT-CODE-1","name":"دستگاه اول","categoryId":3,"serialNo":"EDIT-DUP-1"}
                """);
        long firstId = new ObjectMapper().readTree(first).path("id").asLong();
        createEquipment("""
                {"code":"EDIT-CODE-2","name":"دستگاه دوم","categoryId":3,"serialNo":"EDIT-DUP-2"}
                """);

        mockMvc.perform(put("/api/equipment/" + firstId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"EDIT-CODE-2","name":"دستگاه اول","categoryId":3}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("کد دستگاه تکراری است")));

        mockMvc.perform(put("/api/equipment/" + firstId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"EDIT-CODE-1","name":"دستگاه اول","categoryId":3,
                                 "serialNo":"EDIT-DUP-2"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("شماره سریال تکراری است")));

        // نگه داشتن کد و سریال خودش در ویرایش مجاز است
        mockMvc.perform(put("/api/equipment/" + firstId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"EDIT-CODE-1","name":"دستگاه اول ویرایش‌شده","categoryId":3,
                                 "serialNo":"EDIT-DUP-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("دستگاه اول ویرایش‌شده"));
    }

    @Test
    void formOptionsContainCategoriesManufacturersLocationsAndActiveUsers() throws Exception {
        mockMvc.perform(get("/api/equipment/form-options")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.manufacturers.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.locations.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.responsibleUsers.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.categories[0].code", not(org.hamcrest.Matchers.emptyOrNullString())));
    }

    @Test
    void createWithoutLoginIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/equipment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"دستگاه","categoryId":3}
                                """))
                .andExpect(status().isUnauthorized());
    }

    private String createEquipment(String json) throws Exception {
        return mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }
}
