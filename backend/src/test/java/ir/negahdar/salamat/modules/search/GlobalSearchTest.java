package ir.negahdar.salamat.modules.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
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
 * جست‌وجوی سراسری بالای صفحه (ظاهر کاربرپسند ۲): دستگاه/دستور کار/
 * درخواست/قطعه گروه‌بندی‌شده، نرمال‌سازی ارقام فارسی و ي/ك و فاصله و
 * نیم‌فاصله، محدوده نقش (تکنسین فقط کار خودش، درخواست‌کننده فقط
 * درخواست خودش و بدون قطعه) و سقف تعداد هر گروه.
 * کاربران نمونه: ali.rezaei سرپرست نت، mohammad.karimi تکنسین،
 * maryam.hosseini درخواست‌کننده.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GlobalSearchTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username
                                + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).path("token").asText();
    }

    private JsonNode search(String token, String q) throws Exception {
        return search(token, q, null);
    }

    private JsonNode search(String token, String q, Integer limit)
            throws Exception {
        var request = get("/api/search")
                .header("Authorization", "Bearer " + token)
                .param("q", q);
        if (limit != null) {
            request = request.param("limit", String.valueOf(limit));
        }
        String body = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private static String toneOf(JsonNode result, String group, String code) {
        for (JsonNode hit : result.path(group)) {
            if (code.equals(hit.path("code").asText())) {
                return hit.path("statusTone").asText();
            }
        }
        return "";
    }

    private static List<String> codes(JsonNode result, String group) {
        List<String> codes = new ArrayList<>();
        for (JsonNode hit : result.path(group)) {
            codes.add(hit.path("code").asText());
        }
        return codes;
    }

    @Test
    void supervisorFindsEquipmentWorkOrderAndPartByName() throws Exception {
        String token = login("ali.rezaei");
        JsonNode result = search(token, "مانیتور");
        assertTrue(codes(result, "equipment").contains("MED-0002"),
                result.toString());
        assertTrue(codes(result, "workOrders").contains("WO-0001"),
                result.toString());
        assertTrue(codes(result, "parts").contains("PRT-0009"),
                result.toString());
        // نشان وضعیت فارسی و رنگی همراه نتیجه است و لحنش همان نظام
        // یکدست وضعیت‌هاست: دستگاه فعال سبز، دستور کار در حال انجام آبی.
        JsonNode equipment = result.path("equipment").get(0);
        assertFalse(equipment.path("statusLabel").asText().isBlank());
        assertEquals("success", toneOf(result, "equipment", "MED-0002"));
        assertEquals("info", toneOf(result, "workOrders", "WO-0001"));
    }

    @Test
    void normalizationPersianDigitsArabicLettersAndSpaces() throws Exception {
        String token = login("ali.rezaei");
        // کد با حروف کوچک، فاصله به‌جای خط تیره و ارقام فارسی
        JsonNode byCode = search(token, "med ۰۰۰۲");
        assertEquals("MED-0002",
                byCode.path("equipment").get(0).path("code").asText());
        // ي عربی به‌جای ی فارسی
        assertTrue(codes(search(token, "مانيتور"), "equipment")
                .contains("MED-0002"));
        // نیم‌فاصله به‌جای فاصله در نام
        assertTrue(codes(search(token, "علائم‌حیاتی"), "equipment")
                .contains("MED-0002"));
        // سریال با ارقام فارسی و فاصله اضافه
        assertTrue(codes(search(token, "  ph ۲۰۲۳ ۰۸۴۲ "), "equipment")
                .contains("MED-0002"));
        // شماره دستور کار و قطعه با ارقام فارسی
        assertTrue(codes(search(token, "WO ۰۰۰۱"), "workOrders")
                .contains("WO-0001"));
        JsonNode part = search(token, "prt-۰۰۰۷");
        assertEquals("PRT-0007",
                part.path("parts").get(0).path("code").asText());
        assertEquals("موجود",
                part.path("parts").get(0).path("statusLabel").asText());
    }

    @Test
    void requesterSeesOnlyOwnRequestsAndNoParts() throws Exception {
        String token = login("maryam.hosseini");
        // درخواست خودش (REQ-0004) و دستور کار همان درخواست (WO-0006)
        assertTrue(codes(search(token, "REQ-0004"), "repairRequests")
                .contains("REQ-0004"));
        assertTrue(codes(search(token, "WO-0006"), "workOrders")
                .contains("WO-0006"));
        // درخواست و دستور کار دیگران دیده نمی‌شود.
        assertTrue(codes(search(token, "REQ-0003"), "repairRequests")
                .isEmpty());
        assertTrue(codes(search(token, "WO-0002"), "workOrders").isEmpty());
        // قطعه انبار برای درخواست‌کننده نیست؛ دستگاه هست.
        assertTrue(codes(search(token, "PRT-0007"), "parts").isEmpty());
        assertTrue(codes(search(token, "MED-0002"), "equipment")
                .contains("MED-0002"));
    }

    @Test
    void technicianSeesOnlyAssignedWorkOrders() throws Exception {
        String token = login("mohammad.karimi");
        // WO-0002 به او ارجاع شده و درخواستش REQ-0003 است.
        assertTrue(codes(search(token, "WO-0002"), "workOrders")
                .contains("WO-0002"));
        assertTrue(codes(search(token, "REQ-0003"), "repairRequests")
                .contains("REQ-0003"));
        // دستور کار تکنسین دیگر و درخواست نامرتبط دیده نمی‌شود.
        assertTrue(codes(search(token, "WO-0006"), "workOrders").isEmpty());
        assertTrue(codes(search(token, "REQ-0004"), "repairRequests")
                .isEmpty());
        // قطعه برای تکنسین هست.
        assertTrue(codes(search(token, "PRT-0007"), "parts")
                .contains("PRT-0007"));
    }

    @Test
    void limitIsClampedAndShortQueryIsEmpty() throws Exception {
        String token = login("ali.rezaei");
        JsonNode one = search(token, "MED", 1);
        assertTrue(one.path("equipment").size() <= 1);
        JsonNode huge = search(token, "MED", 100);
        assertTrue(huge.path("equipment").size() <= 10);
        assertEquals(0, search(token, "م").path("total").asInt());
        assertEquals(0, search(token, "  ").path("total").asInt());
    }

    @Test
    void searchRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "مانیتور"))
                .andExpect(status().isUnauthorized());
    }
}
