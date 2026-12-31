package ir.negahdar.salamat.modules.contract;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
 * فراخوان (Recall) دستگاه و قطعه (گام ۹). داده نمونه: ۴ فراخوان
 * (Philips معوق با مانیتور شناسایی‌شده، وزارت بحرانی با بازه سریال و دو
 * ونتیلاتور، قطعه المنت اتوکلاو، داخلی بسته‌شده با سابقه کامل).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecallTest {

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

    private String createBody(String referenceNo, String criteriaJson) {
        return """
                {"referenceNo":"%s","sourceType":"MANUFACTURER",
                 "source":"اطلاعیه سازنده","title":"فراخوان آزمایشی %s",
                 "description":"توضیح آزمایشی","severity":"HIGH",
                 "requiredAction":"دستگاه بررسی و قطعه تعویض شود",
                 "deadline":"%s","criteria":%s}
                """.formatted(referenceNo, referenceNo,
                LocalDate.now().plusDays(10), criteriaJson);
    }

    @Test
    void seededRecallsCoverOpenOverduePartAndClosed() throws Exception {
        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/recalls")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        // فراخوان وزارت: بازه سریال هر دو ونتیلاتور Hamilton را گرفته است.
        mockMvc.perform(get("/api/recalls/2")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recall.sourceType").value("MINISTRY"))
                .andExpect(jsonPath("$.recall.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.recall.status").value("OPEN"))
                .andExpect(jsonPath("$.recall.equipmentCount").value(2))
                .andExpect(jsonPath("$.recall.identifiedCount").value(1))
                .andExpect(jsonPath("$.recall.correctedCount").value(1))
                .andExpect(jsonPath("$.equipment[0].equipmentCode")
                        .value("MED-0001"))
                .andExpect(jsonPath("$.equipment[0].matchReason",
                        containsString("بازه")))
                .andExpect(jsonPath("$.equipment[1].actionStatus")
                        .value("CORRECTED"))
                .andExpect(jsonPath("$.equipment[1].history.length()")
                        .value(3))
                .andExpect(jsonPath("$.noticeLogs.length()").value(2));

        // فراخوان Philips مهلتش گذشته و هنوز تمام نشده است.
        mockMvc.perform(get("/api/recalls?status=OPEN")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get("/api/recalls/report")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecalls").value(4))
                .andExpect(jsonPath("$.openRecalls").value(3))
                .andExpect(jsonPath("$.closedRecalls").value(1))
                .andExpect(jsonPath("$.overdueOpenRecalls").value(1))
                .andExpect(jsonPath("$.pendingEquipment").value(3))
                .andExpect(jsonPath("$.openBySeverity.CRITICAL").value(1))
                .andExpect(jsonPath("$.openBySource.MINISTRY").value(1))
                .andExpect(jsonPath("$.equipmentByActionStatus.IDENTIFIED")
                        .value(3));
    }

    @Test
    void previewMatchesModelSerialRangeListAndPart() throws Exception {
        String supervisor = login("ali.rezaei");

        // مدل: چهار مانیتور IntelliVue (دو مانیتور هم‌مدل گام ۱۳ هم هست؛
        // مانیتور اسقاط‌شده MP5 در تطبیق نمی‌آید)
        mockMvc.perform(post("/api/recalls/preview")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"model\":\"IntelliVue\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches.length()").value(4));

        // بازه سریال با ارقام فارسی هم کار می‌کند.
        mockMvc.perform(post("/api/recalls/preview")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serialFrom\":\"HM-۲۰۲۴-۰۱۰۰\","
                                + "\"serialTo\":\"HM-2024-0210\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches.length()").value(2));

        // سریال‌های مشخص جدا شده با کاما
        mockMvc.perform(post("/api/recalls/preview")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serialNos\":\"PH-2023-0842, MR-2024-0519\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches.length()").value(2));

        // قطعه المنت اتوکلاو (۳) روی دستور کار اتوکلاو مصرف شده است.
        mockMvc.perform(post("/api/recalls/preview")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches.length()").value(1))
                .andExpect(jsonPath("$.matches[0].equipmentCode")
                        .value("STR-0010"));

        // بدون معیار و بازه ناقص رد می‌شود.
        mockMvc.perform(post("/api/recalls/preview")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/recalls/preview")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serialFrom\":\"HM-2024-0100\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createMatchesNotifiesAndRejectsDuplicateNotice() throws Exception {
        String supervisor = login("ali.rezaei");
        String body = createBody("TEST-REC-1",
                "{\"manufacturerId\":2,\"model\":\"IntelliVue\"}");
        String created = mockMvc.perform(post("/api/recalls")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detail.recall.equipmentCount").value(4))
                .andExpect(jsonPath("$.detail.equipment[0].actionStatus")
                        .value("IDENTIFIED"))
                // مسئولان چهار مانیتور محمد کریمی، سارا احمدی و سرپرست
                // علی رضایی‌اند: اعلان داخل برنامه ۳ نفر و لاگ
                // ایمیل/پیامک ۳×۲ در حالت تست.
                .andExpect(jsonPath("$.notice.inAppCount").value(3))
                .andExpect(jsonPath("$.notice.emailSmsLogCount").value(6))
                .andExpect(jsonPath("$.notice.logStatusCounts.DRY_RUN")
                        .value(6))
                .andReturn().getResponse().getContentAsString();
        long recallId = mapper.readTree(created).path("detail")
                .path("recall").path("id").asLong();

        // اعلان داخل برنامه مسئول دستگاه با پیوند فراخوان ساخته شده است.
        String technician = login("mohammad.karimi");
        mockMvc.perform(get("/api/my-notifications")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].recallId").value(recallId));

        // شماره اطلاعیه تکراری رد می‌شود.
        mockMvc.perform(post("/api/recalls")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());

        // تکنسین و درخواست‌کننده فراخوان ثبت نمی‌کنند.
        mockMvc.perform(post("/api/recalls")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("TEST-REC-2",
                                "{\"model\":\"IntelliVue\"}")))
                .andExpect(status().isForbidden());
    }

    @Test
    void actionFlowStopsAndReturnsEquipmentAndCloseNeedsAllDone()
            throws Exception {
        String supervisor = login("ali.rezaei");
        String created = mockMvc.perform(post("/api/recalls")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("TEST-REC-FLOW",
                                "{\"serialNos\":\"GE-2022-0451\"}")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode detail = mapper.readTree(created).path("detail");
        long recallId = detail.path("recall").path("id").asLong();
        long itemId = detail.path("equipment").get(0).path("id").asLong();

        // بستن با اقدام تمام‌نشده ممکن نیست.
        mockMvc.perform(post("/api/recalls/" + recallId + "/close")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());

        // برگشت به سرویس قبل از اصلاح ممکن نیست.
        mockMvc.perform(put("/api/recalls/" + recallId + "/equipment/"
                        + itemId)
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionStatus\":\"RETURNED_TO_SERVICE\"}"))
                .andExpect(status().isConflict());

        // خارج از سرویس: خود دستگاه هم متوقف می‌شود.
        mockMvc.perform(put("/api/recalls/" + recallId + "/equipment/"
                        + itemId)
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionStatus\":\"OUT_OF_SERVICE\","
                                + "\"note\":\"از بخش خارج شد\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipment[0].equipmentStatus")
                        .value("STOPPED"));
        mockMvc.perform(get("/api/equipment/8")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("STOPPED"))
                .andExpect(jsonPath("$.openRecallCount").value(1))
                .andExpect(jsonPath("$.openRecallPendingCount").value(1))
                .andExpect(jsonPath("$.openRecallSeverity").value("HIGH"));

        // اصلاح و برگشت به سرویس: دستگاه دوباره فعال می‌شود.
        mockMvc.perform(put("/api/recalls/" + recallId + "/equipment/"
                        + itemId)
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionStatus\":\"CORRECTED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/recalls/" + recallId + "/equipment/"
                        + itemId)
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionStatus\":\"RETURNED_TO_SERVICE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipment[0].equipmentStatus")
                        .value("ACTIVE"))
                .andExpect(jsonPath("$.equipment[0].history.length()")
                        .value(4));

        // حالا فراخوان بسته می‌شود و هشدار کارت برداشته می‌شود.
        mockMvc.perform(post("/api/recalls/" + recallId + "/close")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"اقدام تمام شد\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recall.status").value("CLOSED"));
        mockMvc.perform(get("/api/equipment/8")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openRecallCount").value(0));
    }

    @Test
    void responsibleTechnicianUpdatesOwnItemOnly() throws Exception {
        // مانیتور فراخوان Philips مسئولش محمد کریمی (تکنسین) است.
        String technician = login("mohammad.karimi");
        mockMvc.perform(put("/api/recalls/1/equipment/1")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionStatus\":\"CORRECTED\","
                                + "\"note\":\"نرم‌افزار به‌روز شد\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipment[0].actionStatus")
                        .value("CORRECTED"));

        // ولی دستگاه ونتیلاتور فراخوان وزارت مسئولش او نیست.
        mockMvc.perform(put("/api/recalls/2/equipment/2")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionStatus\":\"OUT_OF_SERVICE\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void addRemoveRematchAndNotifyAgain() throws Exception {
        String supervisor = login("ali.rezaei");
        // افزودن دستی دستگاه به فراخوان Philips و حذفش
        String added = mockMvc.perform(post("/api/recalls/1/equipment")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipmentId\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recall.equipmentCount").value(2))
                .andReturn().getResponse().getContentAsString();
        long itemId = mapper.readTree(added).path("equipment").get(1)
                .path("id").asLong();
        mockMvc.perform(delete("/api/recalls/1/equipment/" + itemId)
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recall.equipmentCount").value(1));

        // تطبیق دوباره فراخوان وزارت دستگاه تازه‌ای پیدا نمی‌کند.
        mockMvc.perform(post("/api/recalls/2/rematch")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detail.recall.equipmentCount").value(2))
                .andExpect(jsonPath("$.notice.inAppCount").value(0));

        // اطلاع‌رسانی دوباره به مسئولان تمام‌نشده و سرپرست
        mockMvc.perform(post("/api/recalls/1/notify")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notice.inAppCount").value(2))
                .andExpect(jsonPath("$.notice.emailSmsLogCount").value(4));
    }

    @Test
    void equipmentRecallsAndExcelReport() throws Exception {
        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/recalls/equipment/1")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCount").value(1))
                .andExpect(jsonPath("$.openPendingCount").value(1))
                .andExpect(jsonPath("$.highestOpenSeverity")
                        .value("CRITICAL"))
                .andExpect(jsonPath("$.items[0].referenceNo")
                        .value("MOH-1405-031"));

        byte[] excel = mockMvc.perform(get("/api/recalls/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        containsString("recall-report.xlsx")))
                .andExpect(content().contentTypeCompatibleWith(
                        "application/vnd.openxmlformats-officedocument"
                                + ".spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(excel))) {
            assertEquals(4, workbook.getNumberOfSheets());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("فراخوان‌های باز",
                    workbook.getSheetAt(1).getSheetName());
            // ۳ فراخوان باز + سطر عنوان
            assertEquals(4, workbook.getSheetAt(1).getLastRowNum() + 1);
            // ۵ دستگاه مشمول نمونه + سطر عنوان
            assertEquals(6, workbook.getSheetAt(3).getLastRowNum() + 1);
            assertTrue(workbook.getSheetAt(0).isRightToLeft());
        }
    }
}
