package ir.negahdar.salamat.modules.samemodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳). داده نمونه: مانیتور
 * Philips IntelliVue MX750 سه دستگاه (یکی در تعمیر، یکی PM معوق)،
 * پمپ Fresenius Agilia VP دو دستگاه (یکی دستور کار PM باز، یکی
 * بدون برنامه PM) و ونتیلاتور Hamilton C1 دو دستگاه.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SameModelGroupTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();

    private static final String MONITOR_GROUP =
            "{\"manufacturerId\":2,\"model\":\"IntelliVue MX750\","
                    + "\"categoryId\":3}";
    private static final String PUMP_GROUP =
            "{\"manufacturerId\":7,\"model\":\"Agilia VP\","
                    + "\"categoryId\":10}";

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username
                                + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).path("token").asText();
    }

    private JsonNode getJson(String token, String path) throws Exception {
        String body = mockMvc.perform(get(path)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private JsonNode postJson(String token, String path, String body)
            throws Exception {
        String response = mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response);
    }


    private JsonNode getGroup(String token, long manufacturerId,
                              String model, long categoryId)
            throws Exception {
        String body = mockMvc.perform(get("/api/same-model/group")
                        .param("manufacturerId",
                                String.valueOf(manufacturerId))
                        .param("model", model)
                        .param("categoryId", String.valueOf(categoryId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    @Test
    void seededGroupsDetailAndEquipmentPeers() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode groups = getJson(supervisor, "/api/same-model/groups");
        assertEquals(3, groups.size());
        JsonNode monitor = null;
        for (JsonNode group : groups) {
            if ("IntelliVue MX750".equals(group.path("model").asText())) {
                monitor = group;
            }
        }
        assertTrue(monitor != null);
        assertEquals(3, monitor.path("equipmentCount").asInt());
        assertEquals(1, monitor.path("pmOverdue").asInt());
        assertEquals(2, monitor.path("pmDueSoon").asInt());
        assertEquals(0, monitor.path("pmWithoutPlan").asInt());
        assertTrue(monitor.path("recentFailures90d").asInt() >= 2);
        assertTrue(monitor.path("partsCostTotal").asLong() >= 8_500_000L);
        assertEquals(3, monitor.path("locationNames").size());

        // جستجو و نمایش همه گروه‌ها (تک‌دستگاهی‌ها هم).
        assertEquals(1, getJson(supervisor,
                "/api/same-model/groups?q=Agilia").size());
        assertTrue(getJson(supervisor,
                "/api/same-model/groups?multiOnly=false").size() > 3);

        JsonNode detail = getGroup(supervisor, 2, "IntelliVue MX750", 3);
        assertEquals(3, detail.path("members").size());
        assertTrue(detail.path("recentFailures").size() >= 2);
        // هشدار گروهی نمونه با لاگ ارسال در سابقه گروه هست.
        assertEquals(1, detail.path("actions").size());
        assertEquals("ALERT",
                detail.path("actions").get(0).path("actionType").asText());
        assertEquals(1, detail.path("noticeLogs").size());
        assertEquals("DRY_RUN",
                detail.path("noticeLogs").get(0).path("status").asText());
        assertTrue(detail.path("defaultAlertMessage").asText()
                .contains("IntelliVue MX750"));

        // پنل پرونده دستگاه: هم‌مدل‌های مانیتور ICU دو دستگاه دیگرند.
        JsonNode peers = getJson(supervisor, "/api/same-model/equipment/19");
        assertTrue(peers.path("hasGroup").asBoolean());
        assertEquals(2, peers.path("peers").size());
        // سی‌تی‌اسکن هم‌مدل ندارد.
        JsonNode alone = getJson(supervisor, "/api/same-model/equipment/3");
        assertEquals(false, alone.path("hasGroup").asBoolean());
    }

    @Test
    void pmPlanPreviewApplyOnlyWithoutPlanAndUpdateAll() throws Exception {
        String supervisor = login("ali.rezaei");
        String due = LocalDate.now().plusDays(45).toString();
        String body = "{\"group\":" + PUMP_GROUP
                + ",\"intervalDays\":90,\"firstDueDate\":\"" + due
                + "\",\"onlyWithoutPlan\":true}";

        // پیش‌نمایش: پمپ ICU برنامه دارد و رد می‌شود، پمپ CCU ساخته می‌شود.
        JsonNode preview = postJson(supervisor,
                "/api/same-model/pm-plan/preview", body);
        assertEquals(1, preview.path("willApply").asInt());
        assertEquals(1, preview.path("willSkip").asInt());

        JsonNode applied = postJson(supervisor, "/api/same-model/pm-plan",
                body);
        assertEquals(1, applied.path("applied").asInt());
        assertEquals("PM_PLAN",
                applied.path("action").path("actionType").asText());

        JsonNode detail = getGroup(supervisor, 7, "Agilia VP", 10);
        assertEquals(0, detail.path("summary").path("pmWithoutPlan").asInt());
        assertEquals(1, detail.path("actions").size());

        // تنظیم همه: فاصله و سررسید هر دو پمپ عوض می‌شود.
        String allBody = "{\"group\":" + PUMP_GROUP
                + ",\"intervalDays\":180,\"firstDueDate\":\"" + due
                + "\",\"onlyWithoutPlan\":false}";
        JsonNode updated = postJson(supervisor, "/api/same-model/pm-plan",
                allBody);
        assertEquals(2, updated.path("applied").asInt());

        // تکنسین اقدام گروهی نمی‌کند.
        String technician = login("mohammad.karimi");
        mockMvc.perform(post("/api/same-model/pm-plan")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allBody))
                .andExpect(status().isForbidden());
    }

    @Test
    void pmWorkOrdersSkipOpenDuplicateAndAssign() throws Exception {
        String supervisor = login("ali.rezaei");
        String body = "{\"group\":" + PUMP_GROUP
                + ",\"assignedToId\":2,\"priority\":\"HIGH\","
                + "\"note\":\"بررسی گروهی پمپ‌های هم‌مدل\"}";

        // پمپ ICU دستور کار PM باز دارد (WO-0009) و رد می‌شود.
        JsonNode preview = postJson(supervisor,
                "/api/same-model/pm-work-orders/preview", body);
        assertEquals(1, preview.path("willApply").asInt());
        assertEquals(1, preview.path("willSkip").asInt());
        assertTrue(preview.path("rows").toString().contains("WO-0009"));

        JsonNode created = postJson(supervisor,
                "/api/same-model/pm-work-orders", body);
        assertEquals(1, created.path("applied").asInt());
        assertEquals(1, created.path("createdWorkOrderNos").size());

        // اجرای دوباره: هر دو پمپ دستور کار PM باز دارند و خطای تعارض می‌دهد.
        mockMvc.perform(post("/api/same-model/pm-work-orders")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message",
                        Matchers.containsString("دستور کار PM")));
    }

    @Test
    void alertPreviewSendLogsAndInAppNotification() throws Exception {
        String supervisor = login("ali.rezaei");
        String body = "{\"group\":" + MONITOR_GROUP
                + ",\"title\":\"هشدار تست هم‌مدل‌ها\""
                + ",\"message\":\"کانکتور سنسور هر سه مانیتور بررسی شود.\""
                + ",\"includeSupervisors\":true}";

        // گیرنده‌ها: محمد کریمی، سارا احمدی و سرپرست علی رضایی.
        JsonNode preview = postJson(supervisor,
                "/api/same-model/alert/preview", body);
        assertEquals(3, preview.path("willApply").asInt());
        assertEquals(3, preview.path("recipients").size());

        JsonNode sent = postJson(supervisor, "/api/same-model/alert", body);
        assertEquals(3, sent.path("inAppCount").asInt());
        // ایمیل و پیامک هر سه گیرنده در حالت تست یادآوری لاگ می‌شود.
        assertEquals(6, sent.path("noticeLogs").size());
        for (JsonNode log : sent.path("noticeLogs")) {
            assertEquals("DRY_RUN", log.path("status").asText());
        }
        long actionId = sent.path("action").path("id").asLong();

        // اعلان داخل برنامه مسئول با پیوند اقدام گروهی ساخته شده است.
        String technician = login("mohammad.karimi");
        JsonNode notifications = getJson(technician, "/api/my-notifications");
        boolean found = false;
        for (JsonNode item : notifications.path("items")) {
            if (item.path("groupActionId").asLong() == actionId) {
                found = true;
            }
        }
        assertTrue(found);

        // سابقه گروه حالا دو هشدار و لاگ‌های تازه را دارد.
        JsonNode detail = getGroup(supervisor, 2, "IntelliVue MX750", 3);
        assertEquals(2, detail.path("actions").size());
        assertTrue(detail.path("noticeLogs").size() >= 7);
    }

    @Test
    void selectedSubsetAndValidation() throws Exception {
        String supervisor = login("ali.rezaei");
        // فقط مانیتور ICU از گروه انتخاب می‌شود.
        String body = "{\"group\":" + MONITOR_GROUP
                + ",\"assignedToId\":3,\"equipmentIds\":[19]}";
        JsonNode preview = postJson(supervisor,
                "/api/same-model/pm-work-orders/preview", body);
        assertEquals(1, preview.path("rows").size());
        assertEquals(1, preview.path("willApply").asInt());

        // گروه ناموجود و فاصله نامعتبر و متن خالی هشدار رد می‌شوند.
        mockMvc.perform(get("/api/same-model/group?model=NoSuchModel")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/same-model/pm-plan/preview")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"group\":" + MONITOR_GROUP
                                + ",\"intervalDays\":0,"
                                + "\"firstDueDate\":\"2027-01-01\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/same-model/alert")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"group\":" + MONITOR_GROUP
                                + ",\"title\":\"عنوان\",\"message\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportAndExcelRtlSheets() throws Exception {
        String supervisor = login("ali.rezaei");
        JsonNode report = getJson(supervisor, "/api/same-model/report");
        assertEquals(3, report.path("multiGroupCount").asInt());
        assertEquals(7, report.path("equipmentInGroups").asInt());
        assertEquals(1, report.path("pmOverdue").asInt());
        assertEquals(1, report.path("pmWithoutPlan").asInt());
        assertTrue(report.path("recentActions").size() >= 1);

        byte[] xlsx = mockMvc.perform(get("/api/same-model/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string("Content-Disposition",
                        Matchers.containsString("same-model-report.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(xlsx))) {
            assertEquals(5, workbook.getNumberOfSheets());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("گروه‌های هم‌مدل",
                    workbook.getSheetAt(1).getSheetName());
            assertEquals("دستگاه‌های گروه‌ها",
                    workbook.getSheetAt(2).getSheetName());
            assertTrue(workbook.getSheetAt(1).isRightToLeft());
            // سرستون + سه گروه و سرستون + هفت دستگاه عضو گروه‌ها
            assertEquals(3, workbook.getSheetAt(1).getLastRowNum());
            assertEquals(7, workbook.getSheetAt(2).getLastRowNum());
        }

        // اکسل یک گروه مشخص فقط همان گروه را دارد.
        byte[] groupXlsx = mockMvc.perform(get("/api/same-model/report.xlsx")
                        .param("manufacturerId", "2")
                        .param("model", "IntelliVue MX750")
                        .param("categoryId", "3")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(groupXlsx))) {
            assertEquals(1, workbook.getSheetAt(1).getLastRowNum());
            assertEquals(3, workbook.getSheetAt(2).getLastRowNum());
        }
    }
}
