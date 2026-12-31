package ir.negahdar.salamat.modules.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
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
 * داشبورد مدیر (گام ۱۶). داده نمونه V28 سابقه تعمیر و PM بسته‌شده
 * ۱۲ ماه گذشته را بین بخش‌ها و دسته‌ها پخش می‌کند تا KPI، پارتو،
 * MTBF/MTTR، آپ‌تایم، هزینه هر بخش و روند ماهانه داده داشته باشند.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ManagerDashboardTest {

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

    private String lastYear() {
        LocalDate to = LocalDate.now();
        return "/api/dashboard/manager?from=" + to.minusDays(364)
                + "&to=" + to;
    }

    @Test
    void optionsAndKpisParetoReliabilityCostsAndTrend() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode options = getJson(supervisor,
                "/api/dashboard/manager/options");
        boolean icuFound = false;
        for (JsonNode location : options.path("locations")) {
            if ("ICU".equals(location.path("name").asText())) {
                icuFound = true;
                assertTrue(location.path("equipmentCount").asInt() >= 5);
            }
        }
        assertTrue(icuFound, "ICU باید در گزینه‌های بخش باشد");
        assertTrue(options.path("categories").size() >= 5);

        JsonNode data = getJson(supervisor, lastYear());
        JsonNode kpis = data.path("kpis");
        assertEquals(365, data.path("periodDays").asInt());
        assertEquals(22, kpis.path("equipmentTotal").asInt());
        assertEquals(22, kpis.path("activeEquipment").asInt()
                + kpis.path("inRepairEquipment").asInt()
                + kpis.path("outOfServiceEquipment").asInt()
                + kpis.path("scrappedEquipment").asInt());
        assertTrue(kpis.path("openWorkOrders").asInt() > 0);
        assertTrue(kpis.path("pendingRepairRequests").asInt() > 0);
        assertTrue(kpis.path("failures").asInt() >= 20,
                "خرابی ۱۲ ماه نمونه باید دست‌کم ۲۰ باشد: " + kpis);
        assertTrue(kpis.path("downtimeHours").asDouble() > 0);
        assertTrue(kpis.path("pmCompleted").asInt() >= 6);
        assertTrue(kpis.path("pmOnTime").asInt()
                < kpis.path("pmCompleted").asInt());
        assertTrue(kpis.path("pmOnTimePct").asDouble() > 0
                && kpis.path("pmOnTimePct").asDouble() < 100);
        assertTrue(kpis.path("responseSamples").asInt() >= 8);
        assertTrue(kpis.path("avgResponseHours").asDouble() > 0);
        assertTrue(kpis.path("completionSamples").asInt() >= 20);
        assertTrue(kpis.path("avgCompletionHours").asDouble() > 0);
        assertTrue(kpis.path("uptimePct").asDouble() > 99
                && kpis.path("uptimePct").asDouble() <= 100);
        assertTrue(kpis.path("partsCost").asLong() > 0);
        assertTrue(kpis.path("laborCost").asLong() > 0);
        assertTrue(kpis.path("contractCost").asLong() > 0);
        assertEquals(kpis.path("partsCost").asLong()
                        + kpis.path("laborCost").asLong()
                        + kpis.path("contractCost").asLong(),
                kpis.path("totalCost").asLong(), 2);

        // پارتو علت: نزولی، جمع درصدها و تجمعی پایانی ۱۰۰
        JsonNode pareto = data.path("paretoByCause");
        assertTrue(pareto.size() >= 8);
        long paretoTotal = 0;
        int previous = Integer.MAX_VALUE;
        for (JsonNode row : pareto) {
            assertTrue(row.path("count").asInt() <= previous);
            previous = row.path("count").asInt();
            paretoTotal += row.path("count").asInt();
        }
        assertEquals(kpis.path("failures").asInt(), paretoTotal);
        assertEquals(100.0, pareto.get(pareto.size() - 1)
                .path("cumulativePct").asDouble(), 0.11);
        assertTrue(data.path("paretoByMode").size() >= 5);
        assertTrue(data.path("paretoBySystem").size() >= 4);
        // فهرست مرتبط پارتو هم‌اندازه خرابی‌هاست
        assertEquals(kpis.path("failures").asInt(),
                data.path("failureWorkOrders").size());

        // MTBF/MTTR کلی و به تفکیک دسته/بخش/دستگاه پرخرابی
        JsonNode overall = data.path("reliabilityOverall");
        assertTrue(overall.path("sufficientData").asBoolean());
        assertTrue(overall.path("mtbfHours").asDouble() > 0);
        assertTrue(overall.path("mttrHours").asDouble() > 0);
        assertTrue(overall.path("mttrSamples").asInt() >= 10);
        // MTBF = (دستگاه×روز×۲۴ − خواب) ÷ خرابی
        double expectedMtbf = (22 * 365 * 24.0
                - overall.path("downtimeHours").asDouble())
                / overall.path("failures").asInt();
        assertEquals(expectedMtbf, overall.path("mtbfHours").asDouble(),
                1.0);
        assertTrue(data.path("reliabilityByCategory").size() >= 5);
        assertTrue(data.path("reliabilityByLocation").size() >= 5);
        JsonNode top = data.path("topFailureDevices");
        assertTrue(top.size() >= 5 && top.size() <= 10);
        assertTrue(top.get(0).path("failures").asInt()
                >= top.get(top.size() - 1).path("failures").asInt());

        // هزینه هر بخش و دسته با جمع کل دوره می‌خواند
        for (String field : new String[]{"costByLocation",
                "costByCategory"}) {
            long sum = 0;
            for (JsonNode row : data.path(field)) {
                assertEquals(row.path("partsCost").asLong()
                                + row.path("laborCost").asLong()
                                + row.path("contractCost").asLong(),
                        row.path("totalCost").asLong(), 2);
                sum += row.path("totalCost").asLong();
            }
            assertEquals(kpis.path("totalCost").asLong(), sum, 5,
                    field + " باید با هزینه کل دوره بخواند");
        }

        // روند ماهانه شمسی: ۱۲ یا ۱۳ ماه و جمع خرابی برابر KPI
        JsonNode trend = data.path("trend");
        assertTrue(trend.size() == 12 || trend.size() == 13,
                "روند ۱۲ ماه باید ۱۲ یا ۱۳ سطل ماه شمسی باشد: "
                        + trend.size());
        long trendFailures = 0;
        long trendCost = 0;
        for (JsonNode row : trend) {
            trendFailures += row.path("failures").asInt();
            trendCost += row.path("totalCost").asLong();
            assertTrue(!row.path("label").asText().isBlank());
        }
        assertEquals(kpis.path("failures").asInt(), trendFailures);
        assertEquals(kpis.path("totalCost").asLong(), trendCost, 50);
        assertTrue(data.path("notes").size() >= 4);
    }

    @Test
    void locationAndCategoryFiltersAndInsufficientData() throws Exception {
        String supervisor = login("ali.rezaei");
        LocalDate to = LocalDate.now();
        String range = "from=" + to.minusDays(364) + "&to=" + to;

        // فیلتر بخش ICU (شناسه ۳ در داده نمونه)
        JsonNode icu = getJson(supervisor,
                "/api/dashboard/manager?" + range + "&locationId=3");
        assertTrue(icu.path("kpis").path("equipmentTotal").asInt() >= 5);
        assertTrue(icu.path("kpis").path("equipmentTotal").asInt() < 22);
        assertTrue(icu.path("kpis").path("failures").asInt() > 0);
        assertEquals(1, icu.path("costByLocation").size());
        assertEquals("ICU", icu.path("costByLocation").get(0)
                .path("label").asText());
        for (JsonNode wo : icu.path("failureWorkOrders")) {
            assertEquals("ICU", wo.path("locationName").asText());
        }

        // فیلتر دسته مانیتورینگ (شناسه ۳)
        JsonNode monitors = getJson(supervisor,
                "/api/dashboard/manager?" + range + "&categoryId=3");
        assertTrue(monitors.path("kpis").path("equipmentTotal").asInt()
                >= 5);
        assertEquals(1, monitors.path("costByCategory").size());
        assertEquals("مانیتورینگ", monitors.path("costByCategory").get(0)
                .path("label").asText());

        // بازه بدون داده: عدد جعلی ساخته نمی‌شود
        JsonNode empty = getJson(supervisor,
                "/api/dashboard/manager?from=2020-01-01&to=2020-01-31");
        assertEquals(0, empty.path("kpis").path("failures").asInt());
        assertTrue(empty.path("kpis").path("pmOnTimePct").isNull());
        assertTrue(empty.path("kpis").path("avgResponseHours").isNull());
        assertEquals(0, empty.path("paretoByCause").size());
        JsonNode overall = empty.path("reliabilityOverall");
        assertTrue(overall.path("mtbfHours").isNull());
        assertTrue(overall.path("mttrHours").isNull());
        assertTrue(!overall.path("sufficientData").asBoolean());

        // بازه وارونه خطای فارسی ۴۰۰ می‌دهد
        String body = mockMvc.perform(get(
                        "/api/dashboard/manager?from=2026-02-01&to=2026-01-01")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertTrue(mapper.readTree(body).path("message").asText()
                .contains("پایان"));
    }

    @Test
    void managerExcelIsRtlMultiSheet() throws Exception {
        String supervisor = login("ali.rezaei");
        LocalDate to = LocalDate.now();
        byte[] bytes = mockMvc.perform(get("/api/dashboard/manager.xlsx"
                        + "?from=" + to.minusDays(364) + "&to=" + to)
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(bytes))) {
            assertEquals(10, workbook.getNumberOfSheets());
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                assertTrue(workbook.getSheetAt(i).isRightToLeft(),
                        "شیت " + workbook.getSheetAt(i).getSheetName()
                                + " باید راست‌چین باشد");
            }
            assertEquals("خلاصه KPI", workbook.getSheetAt(0).getSheetName());
            assertEquals("تعریف شاخص‌ها",
                    workbook.getSheetAt(1).getSheetName());
            boolean mtbfDefined = false;
            for (int r = 0; r <= workbook.getSheetAt(1).getLastRowNum();
                    r++) {
                if (workbook.getSheetAt(1).getRow(r) != null
                        && workbook.getSheetAt(1).getRow(r).getCell(0)
                                != null
                        && workbook.getSheetAt(1).getRow(r).getCell(0)
                                .getStringCellValue().contains("MTBF")) {
                    mtbfDefined = true;
                }
            }
            assertTrue(mtbfDefined, "تعریف MTBF باید در اکسل باشد");
            assertTrue(workbook.getSheet("پارتو علت خرابی").getLastRowNum()
                    >= 8);
            assertTrue(workbook.getSheet("هزینه هر بخش").getLastRowNum()
                    >= 5);
            assertTrue(workbook.getSheet("روند ماهانه").getLastRowNum()
                    >= 12);
        }
    }
}
