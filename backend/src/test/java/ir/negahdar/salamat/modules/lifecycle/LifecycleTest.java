package ir.negahdar.salamat.modules.lifecycle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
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
 * تعمیر در برابر تعویض و بازسازی (گام ۱۵). داده نمونه: هر ۲۲ دستگاه
 * قیمت خرید و عمر مفید و قیمت جایگزینی دارند؛ بیهوشی و گاز طبی
 * کاندید تعویض، اتوکلاو کاندید بازسازی، مانیتور اسقاط‌شده و
 * آمبولانس UTL اسقاط و بقیه ادامه تعمیرند و چهار تصمیم مدیر ثبت
 * شده است.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LifecycleTest {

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

    private JsonNode rowByCode(JsonNode report, String code) {
        for (JsonNode row : report.path("rows")) {
            if (code.equals(row.path("code").asText())) {
                return row;
            }
        }
        throw new AssertionError("ردیف دستگاه پیدا نشد: " + code);
    }

    @Test
    void seededRecommendationsStatsAndFilters() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode report = getJson(supervisor, "/api/lifecycle/report");
        assertEquals(22, report.path("stats").path("equipmentTotal").asInt());
        assertEquals(22, report.path("rows").size());
        assertEquals(0,
                report.path("stats").path("withoutPurchasePrice").asInt());
        assertEquals(0,
                report.path("stats").path("withoutReplacementCost").asInt());
        assertEquals(0,
                report.path("stats").path("withoutExpectedLife").asInt());
        assertEquals(4, report.path("stats").path("decisionsTotal").asInt());
        assertTrue(report.path("stats").path("replace").asInt() >= 2);
        assertTrue(report.path("stats").path("overhaul").asInt() >= 1);
        assertTrue(report.path("stats").path("scrap").asInt() >= 2);
        assertTrue(report.path("stats").path("continueRepair").asInt() >= 10);
        assertTrue(report.path("stats").path("replacementBudget")
                .asLong() > 0);

        // بیهوشی: هزینه انباشته از نصف جایگزینی گذشته و خرابی تکراری.
        JsonNode anesthesia = rowByCode(report, "RES-0012");
        assertEquals("REPLACE", anesthesia.path("recommendation").asText());
        assertTrue(anesthesia.path("ratioReplacementPct").asDouble() >= 45);
        assertEquals(5, anesthesia.path("failures12").asInt()); // +۲ خرابی تازه گام ۱۹
        assertEquals("REPLACE",
                anesthesia.path("latestDecision").path("decision").asText());

        // گاز طبی: عمر مفید رو به پایان و هزینه بالا.
        assertEquals("REPLACE",
                rowByCode(report, "GAS-0011").path("recommendation")
                        .asText());

        // اتوکلاو: خرابی تکراری و قطعه زیر حداقل، ولی عمر باقی‌مانده.
        JsonNode autoclave = rowByCode(report, "STR-0010");
        assertEquals("OVERHAUL", autoclave.path("recommendation").asText());
        assertTrue(autoclave.path("failures12").asInt() >= 3);
        assertTrue(autoclave.path("lowStockParts").size() >= 1);
        assertTrue(autoclave.path("downtime12Hours").asDouble() > 0);
        assertEquals("OVERHAUL",
                autoclave.path("latestDecision").path("decision").asText());

        // اسقاط‌شده و UTL هماهنگ با گام ۱۲.
        assertEquals("SCRAP",
                rowByCode(report, "MON-0018").path("recommendation")
                        .asText());
        assertEquals("SCRAP",
                rowByCode(report, "AMB-0001").path("recommendation")
                        .asText());

        // ونتیلاتور جوان تحت قرارداد: ادامه تعمیر.
        JsonNode ventilator = rowByCode(report, "MED-0001");
        assertEquals("CONTINUE_REPAIR",
                ventilator.path("recommendation").asText());
        assertTrue(ventilator.path("activeContract").asBoolean());
        assertTrue(ventilator.path("remainingLifeYears").asDouble() > 5);
        assertEquals(2, ventilator.path("sameModelCount").asInt());

        // فیلترها: پیشنهاد، جستجو و کلاس خطر.
        JsonNode replaceOnly = getJson(supervisor,
                "/api/lifecycle/report?recommendation=REPLACE");
        for (JsonNode row : replaceOnly.path("rows")) {
            assertEquals("REPLACE", row.path("recommendation").asText());
        }
        assertEquals(1, getJson(supervisor,
                "/api/lifecycle/report?q=اتوکلاو").path("rows").size());
        JsonNode classThree = getJson(supervisor,
                "/api/lifecycle/report?riskClass=CLASS_III");
        assertTrue(classThree.path("rows").size() >= 1);
        for (JsonNode row : classThree.path("rows")) {
            assertEquals("CLASS_III", row.path("riskClass").asText());
        }
        // آمار با فیلتر عوض نمی‌شود.
        assertEquals(22, replaceOnly.path("stats")
                .path("equipmentTotal").asInt());
    }

    @Test
    void accumulatedCostBreakdownIsConsistent() throws Exception {
        String supervisor = login("ali.rezaei");
        JsonNode detail = getJson(supervisor, "/api/lifecycle/equipment/12");
        JsonNode row = detail.path("row");
        long parts = row.path("partsCost").asLong();
        long labor = row.path("laborCost").asLong();
        long contract = row.path("contractCost").asLong();
        assertEquals(parts + labor + contract,
                row.path("accumulatedCost").asLong());
        // اجرت شش تعمیر بیهوشی ۳٫۲۳ میلیارد تومان است (چهار تاریخی
        // گام ۱۵ و دو خرابی تازه گام ۱۹).
        assertEquals(3230000000L, labor);
        assertEquals(260000000L, contract);
        assertEquals(1, detail.path("contractShares").size());
        assertEquals(6, detail.path("repairCosts").size());
        assertEquals(1, detail.path("decisions").size());
        assertTrue(row.path("reasons").size() >= 4);
        assertTrue(row.path("explanation").asText()
                .contains("شاخص تعمیر/تعویض"));

        // مانیتور: هزینه قطعات خالص از برگشت و سهم دو قرارداد.
        JsonNode monitor = getJson(supervisor,
                "/api/lifecycle/equipment/2").path("row");
        assertEquals(210000000L, monitor.path("contractCost").asLong());
        assertTrue(monitor.path("partsCost").asLong() > 0);
        assertEquals(3, monitor.path("sameModelCount").asInt());
    }

    @Test
    void settingsAndDecisionWithPermissions() throws Exception {
        String supervisor = login("ali.rezaei");
        String technician = login("mohammad.karimi");

        // تکنسین نه ویرایش می‌کند نه تصمیم ثبت می‌کند.
        mockMvc.perform(put("/api/lifecycle/equipment/1/settings")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purchasePrice\":1000,"
                                + "\"expectedLifeYears\":5,"
                                + "\"replacementCost\":2000}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/lifecycle/equipment/1/decisions")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REPLACE\","
                                + "\"reason\":\"تست\"}"))
                .andExpect(status().isForbidden());

        // سرپرست عمر مفید و قیمت جایگزینی را ویرایش می‌کند.
        String updated = mockMvc.perform(
                        put("/api/lifecycle/equipment/1/settings")
                                .header("Authorization",
                                        "Bearer " + supervisor)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"purchasePrice\":2500000000,"
                                        + "\"expectedLifeYears\":12,"
                                        + "\"replacementCost\":4500000000}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode updatedRow = mapper.readTree(updated).path("row");
        assertEquals(12, updatedRow.path("expectedLifeYears").asInt());
        assertEquals(4500000000L,
                updatedRow.path("replacementCost").asLong());

        // تصمیم مدیر با دلیل ثبت و پیشنهاد همان لحظه کنارش نگه داشته
        // می‌شود؛ پیشنهاد خودکار تصمیم جعلی نمی‌سازد.
        String decided = mockMvc.perform(
                        post("/api/lifecycle/equipment/1/decisions")
                                .header("Authorization",
                                        "Bearer " + supervisor)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"decision\":\"OVERHAUL\","
                                        + "\"reason\":\"در بازبینی سالانه "
                                        + "اورهال پیشگیرانه تصویب شد.\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode detail = mapper.readTree(decided);
        assertEquals(1, detail.path("decisions").size());
        JsonNode decision = detail.path("decisions").get(0);
        assertEquals("OVERHAUL", decision.path("decision").asText());
        assertEquals("CONTINUE_REPAIR",
                decision.path("suggestedDecision").asText());
        assertEquals("علی رضایی", decision.path("decidedByName").asText());

        // دلیل خالی و تصمیم نامعتبر رد می‌شوند.
        mockMvc.perform(post("/api/lifecycle/equipment/1/decisions")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REPLACE\","
                                + "\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/lifecycle/equipment/1/decisions")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"MAYBE\","
                                + "\"reason\":\"تست\"}"))
                .andExpect(status().isBadRequest());
        // عمر مفید صفر رد می‌شود.
        mockMvc.perform(put("/api/lifecycle/equipment/1/settings")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedLifeYears\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void excelReportHasFiveRtlSheets() throws Exception {
        String supervisor = login("ali.rezaei");
        byte[] bytes = mockMvc.perform(get("/api/lifecycle/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(bytes))) {
            assertEquals(5, workbook.getNumberOfSheets());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("همه دستگاه‌ها",
                    workbook.getSheetAt(1).getSheetName());
            assertEquals("کاندیدهای تعویض",
                    workbook.getSheetAt(2).getSheetName());
            assertEquals("کاندیدهای بازسازی",
                    workbook.getSheetAt(3).getSheetName());
            assertEquals("تصمیم‌های ثبت‌شده",
                    workbook.getSheetAt(4).getSheetName());
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                assertTrue(workbook.getSheetAt(i).isRightToLeft());
            }
            // همه دستگاه‌ها: سربرگ + ۲۲ ردیف؛ تصمیم‌ها: سربرگ + ۴ ردیف.
            assertEquals(22, workbook.getSheetAt(1).getLastRowNum());
            assertEquals(4, workbook.getSheetAt(4).getLastRowNum());
            assertTrue(workbook.getSheetAt(2).getLastRowNum() >= 2);
            assertTrue(workbook.getSheetAt(3).getLastRowNum() >= 1);
        }
    }
}
