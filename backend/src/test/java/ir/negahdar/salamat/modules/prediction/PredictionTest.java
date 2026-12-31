package ir.negahdar.salamat.modules.prediction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.prediction.service.FailureRiskScoring;
import java.io.ByteArrayInputStream;
import java.util.Map;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * پیش‌بینی خرابی روی داده واقعی (گام ۱۹): امتیاز و سطح و عامل‌های
 * شفاف هر دستگاه از داده نمونه، فیلتر و مرتب‌سازی، تنظیم آستانه‌ها
 * فقط برای سرپرست/مدیر، هشدار هم‌مدل‌ها هنگام خرابی و در بررسی
 * الگو با ضدتکرار، لاگ ارسال، اکسل راست‌چین و فرمان چتی. قواعد
 * امتیاز با تست پایتون (test_failure_risk) یکسان‌اند تا fallback
 * جاوا و محاسبه پایتون یک حرف بزنند.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PredictionTest {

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

    private JsonNode getJson(String token, String path) throws Exception {
        String body = mockMvc.perform(get(path)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private JsonNode postJson(String token, String path, String json)
            throws Exception {
        var request = post(path)
                .header("Authorization", "Bearer " + token);
        if (json != null) {
            request = request.contentType(MediaType.APPLICATION_JSON)
                    .content(json);
        }
        String body = mockMvc.perform(request)
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    @Test
    void scoringMatchesPythonRulesAndSparseDataIsHonest() {
        Map<String, Integer> low = FailureRiskScoring.factorPoints(
                new FailureRiskScoring.Features(1L, 0.1, 0, 0, null,
                        null, true, 0, 120, 30, "CLASS_I", 0.0, 0, 0));
        assertEquals(1, FailureRiskScoring.score(low));

        Map<String, Integer> high = FailureRiskScoring.factorPoints(
                new FailureRiskScoring.Features(2L, 1.1, 5, 2, 25.0, 10,
                        true, 100, null, 85, "CLASS_III", 0.5, 3, 2));
        assertEquals(100, FailureRiskScoring.score(high));
        assertEquals(15, high.get("AGE"));
        assertEquals(25, high.get("FAILURES"));
        assertEquals(15, high.get("MTBF"));
        assertEquals(10, high.get("RECENCY"));
        assertEquals(15, high.get("PM"));
        assertEquals(10, high.get("RISK_CLASS"));
        assertEquals(5, high.get("COST"));
        assertEquals(5, high.get("SAME_MODEL"));

        // داده کم: سن و AEM نامشخص صفر، بدون برنامه PM هشت.
        Map<String, Integer> sparse = FailureRiskScoring.factorPoints(
                new FailureRiskScoring.Features(3L, null, 1, 0, null,
                        null, false, null, null, null, null, null, 0, 0));
        assertEquals(13, FailureRiskScoring.score(sparse));

        assertEquals("CRITICAL",
                FailureRiskScoring.levelOf(75, 75, 55, 35));
        assertEquals("HIGH", FailureRiskScoring.levelOf(55, 75, 55, 35));
        assertEquals("MEDIUM",
                FailureRiskScoring.levelOf(35, 75, 55, 35));
        assertEquals("LOW", FailureRiskScoring.levelOf(34, 75, 55, 35));
    }

    @Test
    void reportHasLevelsFactorsReasonsTrendAndPareto()
            throws Exception {
        String supervisor = login("ali.rezaei");
        JsonNode report = getJson(supervisor, "/api/prediction/report");
        JsonNode stats = report.path("stats");
        int total = stats.path("equipmentTotal").asInt();
        assertTrue(total >= 18, "دستگاه‌های قابل پیش‌بینی: " + total);
        assertEquals(total, stats.path("low").asInt()
                + stats.path("medium").asInt()
                + stats.path("high").asInt()
                + stats.path("critical").asInt());
        assertTrue(stats.path("critical").asInt() >= 1,
                "دست‌کم یک دستگاه بحرانی در نمونه هست");
        assertTrue(stats.path("high").asInt() >= 1,
                "دست‌کم یک دستگاه پرخطر در نمونه هست");
        assertTrue(stats.path("medium").asInt() >= 1,
                "دست‌کم یک دستگاه خطر متوسط در نمونه هست");
        assertTrue(stats.path("low").asInt() >= 1,
                "دست‌کم یک دستگاه کم‌خطر در نمونه هست");
        assertEquals(12, report.path("trend").size());
        assertTrue(report.path("pareto").size() >= 1);
        assertTrue(report.path("methodNote").asText()
                .contains("ادعا نمی‌شود"));
        assertTrue(report.path("engine").asText()
                .matches("PYTHON|JAVA_FALLBACK"));

        JsonNode rows = report.path("rows");
        assertEquals(total, rows.size());
        int previous = 101;
        for (JsonNode row : rows) {
            int score = row.path("score").asInt();
            assertTrue(score <= previous, "مرتب‌سازی نزولی امتیاز");
            previous = score;
            int factorSum = 0;
            for (JsonNode factor : row.path("factors")) {
                factorSum += factor.path("points").asInt();
                assertTrue(factor.path("detail").asText().length() > 5);
            }
            assertEquals(Math.min(factorSum, 100), score,
                    "جمع عامل‌ها = امتیاز " + row.path("code").asText());
            assertEquals(8, row.path("factors").size());
            assertTrue(row.path("actions").size() >= 1);
            assertTrue(row.path("dataQualityLabel").asText().length() > 2);
        }

        // فیلتر سطح و جستجو و مرتب‌سازی خرابی.
        JsonNode critical = getJson(supervisor,
                "/api/prediction/report?level=CRITICAL");
        for (JsonNode row : critical.path("rows")) {
            assertEquals("CRITICAL", row.path("level").asText());
        }
        JsonNode searched = getJson(supervisor,
                "/api/prediction/report?q=RES-0012");
        assertEquals(1, searched.path("rows").size());
        assertEquals("RES-0012",
                searched.path("rows").get(0).path("code").asText());
        assertTrue(searched.path("rows").get(0).path("reasons")
                .size() >= 2);
    }

    @Test
    void detailAndSettingsPermissions() throws Exception {
        String supervisor = login("ali.rezaei");
        String technician = login("mohammad.karimi");
        JsonNode detail = getJson(supervisor,
                "/api/prediction/equipment/12");
        assertEquals("RES-0012", detail.path("row").path("code").asText());
        assertTrue(detail.path("row").path("failures12").asInt() >= 2);
        assertTrue(detail.path("recentFailures").size() >= 1);
        assertTrue(detail.path("alerts").size() >= 1,
                "هشدار نمونه دستگاه بیهوشی در پرونده هست");

        String settings = "{\"criticalThreshold\":80,"
                + "\"highThreshold\":60,\"mediumThreshold\":40,"
                + "\"alertsEnabled\":true,"
                + "\"sameModelFailureThreshold\":2,"
                + "\"sameModelWindowDays\":60,"
                + "\"alertCooldownDays\":7}";
        mockMvc.perform(put("/api/prediction/settings")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settings))
                .andExpect(status().isForbidden());
        String body = mockMvc.perform(put("/api/prediction/settings")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settings))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(80, mapper.readTree(body)
                .path("criticalThreshold").asInt());

        // آستانه نامرتب رد می‌شود.
        mockMvc.perform(put("/api/prediction/settings")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settings.replace("80", "50")))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void scanCreatesAlertsOnceWithCooldownAndLogs() throws Exception {
        String supervisor = login("ali.rezaei");
        JsonNode before = getJson(supervisor, "/api/prediction/alerts");
        assertTrue(before.size() >= 3, "هشدارهای نمونه");
        boolean seedLog = false;
        for (JsonNode alert : before) {
            if (alert.path("logs").size() > 0) {
                seedLog = true;
            }
        }
        assertTrue(seedLog, "لاگ ارسال هشدار نمونه");

        JsonNode first = postJson(supervisor,
                "/api/prediction/alerts/scan", null);
        JsonNode second = postJson(supervisor,
                "/api/prediction/alerts/scan", null);
        assertEquals(0, second.path("alertsCreated").asInt(),
                "بررسی دوم در دوره خنک‌سازی هشدار تکراری نمی‌سازد: "
                        + first + " / " + second);
        assertTrue(second.path("skippedCooldown").asInt() >= 1
                || first.path("alertsCreated").asInt() == 0);

        // دیده‌شدن هشدار باز توسط سرپرست.
        JsonNode alerts = getJson(supervisor,
                "/api/prediction/alerts?status=OPEN");
        assertTrue(alerts.size() >= 1);
        long alertId = alerts.get(0).path("id").asLong();
        JsonNode acked = postJson(supervisor,
                "/api/prediction/alerts/" + alertId + "/acknowledge",
                null);
        assertEquals("ACKNOWLEDGED", acked.path("status").asText());
    }

    @Test
    void repairWorkOrderAlertsSameModelDevices() throws Exception {
        String supervisor = login("ali.rezaei");
        // ونتیلاتور سوم (22) هم‌مدل ونتیلاتور ICU (1) است و برای این
        // گروه هشدار نمونه‌ای در دوره خنک‌سازی نیست.
        JsonNode request = postJson(supervisor, "/api/repair-requests",
                "{\"equipmentId\":22,\"requesterId\":4,"
                        + "\"description\":\"آلارم فشار ونتیلاتور\","
                        + "\"severity\":\"DEGRADED\"}");
        long requestId = request.path("id").asLong();
        postJson(supervisor,
                "/api/repair-requests/" + requestId + "/convert", null);
        JsonNode alerts = getJson(supervisor, "/api/prediction/alerts");
        boolean found = false;
        for (JsonNode alert : alerts) {
            if ("SAME_MODEL_FAILURE".equals(
                    alert.path("alertType").asText())
                    && alert.path("sourceEquipmentId").asLong() == 22L
                    && alert.path("equipmentId").asLong() == 1L) {
                found = true;
                assertTrue(alert.path("logs").size() >= 1,
                        "لاگ ارسال هشدار هم‌مدل");
            }
        }
        assertTrue(found, "هشدار هم‌مدل برای ونتیلاتور ICU ساخته شد");
    }

    @Test
    void excelAndChatCommand() throws Exception {
        String supervisor = login("ali.rezaei");
        byte[] excel = mockMvc.perform(get("/api/prediction/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(excel))) {
            assertEquals(6, workbook.getNumberOfSheets());
            assertTrue(workbook.getSheetAt(0).isRightToLeft());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("هشدارها",
                    workbook.getSheetAt(5).getSheetName());
        }

        JsonNode chat = postJson(supervisor, "/api/assistant/chat",
                "{\"message\":\"کدام دستگاه‌ها در خطر خرابی‌اند؟\"}");
        assertTrue(chat.path("reply").asText().contains("خطر خرابی"),
                chat.path("reply").asText());
        assertTrue(chat.path("actions").toString()
                .contains("prediction"));
    }
}
