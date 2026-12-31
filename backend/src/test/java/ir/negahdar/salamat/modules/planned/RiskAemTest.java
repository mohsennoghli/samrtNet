package ir.negahdar.salamat.modules.planned;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
 * کلاس خطر و AEM دستگاه‌ها (گام ۸). داده نمونه: هر ۱۴ دستگاه ارزیابی
 * جاری کامل دارند (کلاس I یک، IIa چهار، IIb شش، III سه؛ AEM بالا شش،
 * متوسط شش، کم دو) و PM سی‌تی‌اسکن و گاز طبی مرکزی (هر دو پرخطر) معوق است.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RiskAemTest {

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

    @Test
    void seededAssessmentsCoverAllEquipmentWithTransparentScores() throws Exception {
        String supervisor = login("ali.rezaei");
        String body = mockMvc.perform(get("/api/risk/assessments")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(22))
                // مرتب‌سازی پیش‌فرض AEM نزولی: ونتیلاتور ICU با ۸۵ اول است.
                .andExpect(jsonPath("$[0].equipmentId").value(1))
                .andExpect(jsonPath("$[0].assessment.deviceRiskClass").value("CLASS_III"))
                .andExpect(jsonPath("$[0].assessment.aemScore").value(85))
                .andExpect(jsonPath("$[0].assessment.functionScore").value(30))
                .andExpect(jsonPath("$[0].assessment.physicalRiskScore").value(20))
                .andExpect(jsonPath("$[0].assessment.maintenanceNeedScore").value(20))
                .andExpect(jsonPath("$[0].assessment.failureHistoryScore").value(15))
                .andExpect(jsonPath("$[0].assessment.riskClass").value("HIGH"))
                .andExpect(jsonPath("$[0].assessment.aemDecision").value("FULL_PM"))
                .andExpect(jsonPath("$[0].assessment.suggestedPmIntervalDays").value(30))
                .andExpect(jsonPath("$[0].highRisk").value(true))
                .andReturn().getResponse().getContentAsString();

        // امتیاز AEM هر دستگاه دقیقاً جمع چهار عامل آن است.
        for (JsonNode row : mapper.readTree(body)) {
            JsonNode a = row.path("assessment");
            assertTrue(row.path("assessed").asBoolean(), row.path("equipmentCode").asText());
            assertEquals(a.path("aemScore").asInt(),
                    a.path("functionScore").asInt() + a.path("physicalRiskScore").asInt()
                            + a.path("maintenanceNeedScore").asInt()
                            + a.path("failureHistoryScore").asInt(),
                    row.path("equipmentCode").asText());
        }
    }

    @Test
    void filterByDeviceClassAndSortByAem() throws Exception {
        String technician = login("mohammad.karimi");
        // کلاس III: دو ونتیلاتور، بیهوشی، ونتیلاتور پرتابل جایگزین گام ۱۱
        // و ونتیلاتور سوم هم‌مدل گام ۱۳
        mockMvc.perform(get("/api/risk/assessments?deviceClass=CLASS_III")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[*].equipmentId", hasItem(12)));
        mockMvc.perform(get("/api/risk/assessments?deviceClass=CLASS_I")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].equipmentName").value("چیلر مرکزی"));
        // AEM صعودی: چیلر با ۲۰ اول و ونتیلاتور با ۸۵ آخر است.
        mockMvc.perform(get("/api/risk/assessments?sort=aemAsc")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assessment.aemScore").value(20))
                .andExpect(jsonPath("$[21].assessment.aemScore").value(85));
        // کلاس نامعتبر خطای فارسی می‌دهد.
        mockMvc.perform(get("/api/risk/assessments?deviceClass=CLASS_IV")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("کلاس خطر نامعتبر")));
    }

    @Test
    void supervisorEditRecomputesAemAndKeepsHistory() throws Exception {
        String supervisor = login("ali.rezaei");
        // سونوگرافی (۸): از IIa/AEM سی به IIb با عامل‌های تازه؛
        // جمع ۲۰+۱۵+۱۵+۱۰=۶۰، متوسط، PM کامل، فاصله پایه ۱۸۰ و سقف IIb هم ۱۸۰.
        mockMvc.perform(put("/api/risk/equipment/8")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceRiskClass\":\"CLASS_IIB\",\"functionScore\":20,"
                                + "\"physicalRiskScore\":15,\"maintenanceNeedScore\":15,"
                                + "\"failureHistoryScore\":10,\"note\":\"بازبینی سالانه\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(true))
                .andExpect(jsonPath("$.current.assessment.deviceRiskClass").value("CLASS_IIB"))
                .andExpect(jsonPath("$.current.assessment.aemScore").value(60))
                .andExpect(jsonPath("$.current.assessment.riskClass").value("MEDIUM"))
                .andExpect(jsonPath("$.current.assessment.aemDecision").value("FULL_PM"))
                .andExpect(jsonPath("$.current.assessment.suggestedPmIntervalDays").value(180))
                .andExpect(jsonPath("$.current.assessment.assessedByName").value("علی رضایی"))
                .andExpect(jsonPath("$.history.length()").value(2))
                .andExpect(jsonPath("$.history[1].aemScore").value(30));

        // سقف کلاس III: حتی با AEM پایین، فاصله از ۹۰ روز بیشتر پیشنهاد نمی‌شود
        // و تصمیم AEM برای کلاس III همیشه PM کامل است.
        mockMvc.perform(put("/api/risk/equipment/8")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceRiskClass\":\"CLASS_III\",\"functionScore\":5,"
                                + "\"physicalRiskScore\":5,\"maintenanceNeedScore\":5,"
                                + "\"failureHistoryScore\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.assessment.aemScore").value(15))
                .andExpect(jsonPath("$.current.assessment.riskClass").value("LOW"))
                .andExpect(jsonPath("$.current.assessment.aemDecision").value("FULL_PM"))
                .andExpect(jsonPath("$.current.assessment.suggestedPmIntervalDays").value(90))
                .andExpect(jsonPath("$.history.length()").value(3));
    }

    @Test
    void onlySupervisorCanEditAndFactorsAreValidated() throws Exception {
        String technician = login("mohammad.karimi");
        mockMvc.perform(get("/api/risk/equipment/1")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false));
        mockMvc.perform(put("/api/risk/equipment/1")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceRiskClass\":\"CLASS_III\",\"functionScore\":30,"
                                + "\"physicalRiskScore\":20,\"maintenanceNeedScore\":20,"
                                + "\"failureHistoryScore\":15}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("سرپرست نت")));

        String supervisor = login("ali.rezaei");
        // عامل بالاتر از سقفش با پیام فارسی رد می‌شود.
        mockMvc.perform(put("/api/risk/equipment/1")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceRiskClass\":\"CLASS_III\",\"functionScore\":31,"
                                + "\"physicalRiskScore\":20,\"maintenanceNeedScore\":20,"
                                + "\"failureHistoryScore\":15}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("حداکثر ۳۰")));
        // دستگاه ناموجود.
        mockMvc.perform(get("/api/risk/equipment/9999")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isNotFound());
    }

    @Test
    void failureHistorySuggestionCountsRepairWorkOrders() throws Exception {
        String supervisor = login("ali.rezaei");
        // مانیتور علائم حیاتی (۲) سه دستور کار تعمیری در ۱۲ ماه گذشته دارد
        // (WO-0001 و WO-0008 و WO-0010)؛ پیشنهاد عامل سابقه خرابی ۱۵ است.
        mockMvc.perform(get("/api/risk/equipment/2")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repairWorkOrdersLast12Months").value(3))
                .andExpect(jsonPath("$.suggestedFailureHistoryScore").value(15));
    }

    @Test
    void applySuggestedIntervalUpdatesAndCreatesPmPlan() throws Exception {
        String supervisor = login("ali.rezaei");
        // سی‌تی‌اسکن (۳) برنامه PM نودروزه دارد و پیشنهاد AEM آن ۳۰ روز است.
        mockMvc.perform(post("/api/risk/equipment/3/apply-pm-interval")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(false))
                .andExpect(jsonPath("$.previousIntervalDays").value(90))
                .andExpect(jsonPath("$.appliedIntervalDays").value(30));
        // ونتیلاتور دوم (۶) برنامه PM ندارد؛ برنامه تازه با فاصله ۹۰ روز ساخته می‌شود.
        mockMvc.perform(post("/api/risk/equipment/6/apply-pm-interval")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(true))
                .andExpect(jsonPath("$.appliedIntervalDays").value(90))
                .andExpect(jsonPath("$.nextDueDate").isNotEmpty());

        String technician = login("mohammad.karimi");
        mockMvc.perform(post("/api/risk/equipment/3/apply-pm-interval")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isForbidden());
    }

    @Test
    void reportShowsDistributionHighRiskAndOverduePm() throws Exception {
        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/risk/report")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipmentTotal").value(22))
                .andExpect(jsonPath("$.assessedTotal").value(22))
                .andExpect(jsonPath("$.unassessedTotal").value(0))
                .andExpect(jsonPath("$.deviceClassCounts.CLASS_I").value(1))
                .andExpect(jsonPath("$.deviceClassCounts.CLASS_IIA").value(4))
                .andExpect(jsonPath("$.deviceClassCounts.CLASS_IIB").value(12))
                .andExpect(jsonPath("$.deviceClassCounts.CLASS_III").value(5))
                .andExpect(jsonPath("$.riskClassCounts.HIGH").value(9))
                .andExpect(jsonPath("$.riskClassCounts.MEDIUM").value(10))
                .andExpect(jsonPath("$.riskClassCounts.LOW").value(3))
                .andExpect(jsonPath("$.aemDecisionCounts.FULL_PM").value(18))
                .andExpect(jsonPath("$.aemDecisionCounts.ALTERNATIVE").value(4))
                // پرخطرها: AEM هفتاد به بالا (۹ دستگاه با ونتیلاتور پرتابل جایگزین گام ۱۱
                // و مانیتور اورژانس و ونتیلاتور سوم هم‌مدل گام ۱۳؛ کلاس IIIها هم داخل همین‌اند)
                .andExpect(jsonPath("$.highRiskDevices.length()").value(9))
                .andExpect(jsonPath("$.highRiskDevices[*].equipmentId", hasItem(11)))
                // PM معوق پرخطرها: سی‌تی‌اسکن و گاز طبی مرکزی و دستگاه
                // بیهوشی بحرانی گام ۱۹
                .andExpect(jsonPath("$.overduePmHighRiskDevices.length()").value(3))
                .andExpect(jsonPath("$.overduePmHighRiskDevices[*].equipmentId", hasItem(3)))
                .andExpect(jsonPath("$.overduePmHighRiskDevices[*].equipmentId", hasItem(11)));

        // گزارش اعتباربخشی هم توزیع کلاس خطر را دارد و سابقه را دوبار نمی‌شمارد.
        mockMvc.perform(get("/api/reports/accreditation")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deviceRiskClassCounts.CLASS_III").value(5))
                .andExpect(jsonPath("$.riskClassCounts.HIGH").value(9));
    }

    @Test
    void reportExcelHasPersianRtlSheets() throws Exception {
        String supervisor = login("ali.rezaei");
        byte[] xlsx = mockMvc.perform(get("/api/risk/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string("Content-Disposition",
                        containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertEquals(4, workbook.getNumberOfSheets());
            assertEquals("خلاصه گزارش", workbook.getSheetAt(0).getSheetName());
            assertEquals("همه دستگاه‌ها", workbook.getSheetAt(1).getSheetName());
            assertEquals("دستگاه‌های پرخطر", workbook.getSheetAt(2).getSheetName());
            assertEquals("PM معوق پرخطرها", workbook.getSheetAt(3).getSheetName());
            assertTrue(workbook.getSheetAt(1).isRightToLeft());
            // شیت همه دستگاه‌ها: سرستون + ۲۲ دستگاه، اول ونتیلاتور ICU
            assertEquals(22, workbook.getSheetAt(1).getLastRowNum());
            assertEquals("ونتیلاتور ICU",
                    workbook.getSheetAt(1).getRow(1).getCell(1).getStringCellValue());
            assertEquals(85.0,
                    workbook.getSheetAt(1).getRow(1).getCell(10).getNumericCellValue());
            // شیت PM معوق پرخطرها: سرستون + ۳ دستگاه (با بیهوشی گام ۱۹)
            assertEquals(3, workbook.getSheetAt(3).getLastRowNum());
        }
    }

    @Test
    void equipmentListAndCardDataCarryRiskSummary() throws Exception {
        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/equipment")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==1)].deviceRiskClass", hasItem("CLASS_III")))
                .andExpect(jsonPath("$[?(@.id==1)].aemScore", hasItem(85)))
                .andExpect(jsonPath("$[?(@.id==1)].suggestedPmIntervalDays", hasItem(30)))
                .andExpect(jsonPath("$[?(@.id==4)].deviceRiskClass", hasItem("CLASS_I")));
    }
}
