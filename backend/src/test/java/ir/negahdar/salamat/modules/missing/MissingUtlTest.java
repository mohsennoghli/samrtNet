package ir.negahdar.salamat.modules.missing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
 * «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲).
 * داده نمونه: آنالایزر آزمایشگاه در حال جستجو با مهلت دو روز معوق،
 * آمبولانس UTL با درخواست اسقاط در انتظار تأیید، مانیتور CCU
 * پیدا‌شده و سالم، مانیتور قدیمی اسقاط‌شده و درخواست اسقاط ردشده بیهوشی.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MissingUtlTest {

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

    @Test
    void seededCasesDisposalsDashboardAndCardCoverAllStates()
            throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode open = getJson(supervisor, "/api/missing/cases?state=OPEN");
        assertEquals(2, open.size());
        JsonNode overdue = getJson(supervisor,
                "/api/missing/cases?state=OVERDUE");
        assertEquals(1, overdue.size());
        assertEquals("LAB-0009",
                overdue.get(0).path("equipmentCode").asText());
        assertEquals(-2, overdue.get(0).path("daysLeft").asInt());
        assertEquals(2, overdue.get(0).path("attemptCount").asInt());
        assertEquals("آزمایشگاه",
                overdue.get(0).path("lastKnownLocationName").asText());
        assertEquals("مریم حسینی",
                overdue.get(0).path("reportedByName").asText());
        assertEquals("سارا احمدی",
                overdue.get(0).path("searchResponsibleName").asText());

        JsonNode utl = getJson(supervisor, "/api/missing/cases?state=UTL");
        assertEquals(1, utl.size());
        assertEquals("AMB-0001", utl.get(0).path("equipmentCode").asText());
        assertEquals("علی رضایی",
                utl.get(0).path("utlApprovedByName").asText());
        assertEquals(3, utl.get(0).path("attemptCount").asInt());

        JsonNode found = getJson(supervisor,
                "/api/missing/cases?state=FOUND");
        assertEquals(1, found.size());
        assertEquals("MON-0007",
                found.get(0).path("equipmentCode").asText());
        assertEquals("HEALTHY",
                found.get(0).path("foundCondition").asText());

        JsonNode detail = getJson(supervisor, "/api/missing/cases/2");
        assertEquals(3, detail.path("attempts").size());
        assertEquals(5, detail.path("history").size());

        JsonNode pending = getJson(supervisor,
                "/api/missing/disposals?state=PENDING");
        assertEquals(1, pending.size());
        assertEquals("AMB-0001",
                pending.get(0).path("equipmentCode").asText());
        assertEquals("LOST_UTL", pending.get(0).path("reason").asText());
        assertEquals(1, getJson(supervisor,
                "/api/missing/disposals?state=APPROVED").size());
        assertEquals(1, getJson(supervisor,
                "/api/missing/disposals?state=REJECTED").size());

        JsonNode report = getJson(supervisor, "/api/missing/report");
        assertEquals(1, report.path("searching").asInt());
        assertEquals(1, report.path("overdueSearches").asInt());
        assertEquals(1, report.path("utl").asInt());
        assertEquals(1, report.path("found").asInt());
        assertEquals(1, report.path("pendingDisposals").asInt());
        assertEquals(1, report.path("approvedDisposals").asInt());
        assertEquals(2, report.path("alertList").size());

        JsonNode stats = getJson(supervisor, "/api/dashboard/stats");
        assertEquals(1, stats.path("missingSearching").asInt());
        assertEquals(1, stats.path("missingOverdueSearches").asInt());
        assertEquals(1, stats.path("utlEquipment").asInt());
        assertEquals(1, stats.path("pendingDisposals").asInt());

        // نشان کارت دستگاه و پنل پرونده.
        JsonNode equipment = getJson(supervisor, "/api/equipment");
        for (JsonNode item : equipment) {
            if (item.path("id").asLong() == 9) {
                assertEquals("MISSING", item.path("status").asText());
                assertEquals("SEARCHING",
                        item.path("missingState").asText());
                assertTrue(item.path("searchOverdue").asBoolean());
            }
            if (item.path("id").asLong() == 5) {
                assertEquals("UNABLE_TO_LOCATE",
                        item.path("status").asText());
                assertEquals("UTL", item.path("missingState").asText());
                assertTrue(item.path("pendingDisposal").asBoolean());
            }
            if (item.path("id").asLong() == 18) {
                assertEquals("SCRAPPED", item.path("status").asText());
            }
        }
        JsonNode panel = getJson(supervisor, "/api/missing/equipment/5");
        assertEquals("UTL", panel.path("openCase").path("state").asText());
        assertEquals(1, panel.path("disposals").size());
    }

    @Test
    void reportSearchAndFoundHealthyReturnsToService() throws Exception {
        String nurse = login("maryam.hosseini");
        String technician = login("mohammad.karimi");
        String supervisor = login("ali.rezaei");

        // دستگاه اسقاط‌شده گزارش پیدا نشد نمی‌گیرد.
        mockMvc.perform(post("/api/missing/cases")
                        .header("Authorization", "Bearer " + nurse)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":18,"description":"مانیتور قدیمی نیست"}
                                """))
                .andExpect(status().isConflict());

        LocalDate deadline = LocalDate.now().plusDays(5);
        JsonNode created = postJson(nurse, "/api/missing/cases", """
                {"equipmentId":16,"lastKnownLocationId":13,
                 "lastSeenDate":"%s",
                 "description":"پمپ جایگزین در واحد مهندسی پزشکی نیست",
                 "searchResponsibleUserId":2,"searchDeadline":"%s"}
                """.formatted(LocalDate.now(), deadline));
        long caseId = created.path("id").asLong();
        assertEquals("SEARCHING", created.path("state").asText());
        assertEquals("مریم حسینی", created.path("reportedByName").asText());
        assertEquals("MISSING", getJson(supervisor, "/api/equipment/16")
                .path("status").asText());

        // گزارش دوباره برای همان دستگاه و جابه‌جایی دستگاه پیدا‌نشده رد است.
        mockMvc.perform(post("/api/missing/cases")
                        .header("Authorization", "Bearer " + nurse)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":16,"description":"دوباره"}
                                """))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/loaners/transfers")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":16,"toLocationId":3,
                                 "reason":"NEED_IN_WARD"}
                                """))
                .andExpect(status().isConflict());

        // UTL قبل از مهلت جستجو ممکن نیست.
        mockMvc.perform(post("/api/missing/cases/" + caseId + "/utl")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"پیدا نشد\"}"))
                .andExpect(status().isConflict());

        JsonNode attempt = postJson(technician,
                "/api/missing/cases/" + caseId + "/attempts", """
                        {"method":"WARD_CHECK","searchedLocationId":13,
                         "resultNote":"واحد مهندسی پزشکی و انبار گشته شد؛ پمپ نبود"}
                        """);
        assertEquals(1, attempt.path("attemptCount").asInt());

        // پیدا شدن سالم: دستگاه جایگزین به استخر (رزرو) برمی‌گردد.
        JsonNode found = postJson(technician,
                "/api/missing/cases/" + caseId + "/found", """
                        {"foundLocationId":13,"foundCondition":"HEALTHY",
                         "foundNote":"پشت قفسه قطعات پیدا شد؛ تست نرخ تزریق سالم بود"}
                        """);
        assertEquals("FOUND", found.path("state").asText());
        assertEquals("RESERVED", getJson(supervisor, "/api/equipment/16")
                .path("status").asText());
        JsonNode detail = getJson(supervisor,
                "/api/missing/cases/" + caseId);
        assertEquals(3, detail.path("history").size());
    }

    @Test
    void utlNeedsDeadlineAttemptsAndSupervisorThenReopenAndFoundDamaged()
            throws Exception {
        String technician = login("mohammad.karimi");
        String supervisor = login("ali.rezaei");

        // تکنسین UTL تأیید نمی‌کند.
        mockMvc.perform(post("/api/missing/cases/1/utl")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"پیدا نشد\"}"))
                .andExpect(status().isForbidden());

        // پرونده نمونه مهلتش گذشته و تلاش دارد؛ سرپرست UTL می‌کند.
        JsonNode utl = postJson(supervisor, "/api/missing/cases/1/utl",
                "{\"note\":\"دو تلاش جستجو نتیجه نداد؛ UTL تأیید می‌شود\"}");
        assertEquals("UTL", utl.path("state").asText());
        assertEquals("UNABLE_TO_LOCATE",
                getJson(supervisor, "/api/equipment/9")
                        .path("status").asText());

        // بازگشایی جستجو با مهلت تازه و پیدا شدن آسیب‌دیده.
        JsonNode reopened = postJson(supervisor,
                "/api/missing/cases/1/reopen", """
                        {"searchDeadline":"%s",
                         "note":"سرنخ تازه از بخش داخلی رسید"}
                        """.formatted(LocalDate.now().plusDays(3)));
        assertEquals("SEARCHING", reopened.path("state").asText());
        JsonNode found = postJson(technician, "/api/missing/cases/1/found",
                """
                        {"foundLocationId":9,"foundCondition":"DAMAGED",
                         "foundNote":"در بخش داخلی پیدا شد؛ صفحه نمایش ترک دارد"}
                        """);
        assertEquals("FOUND", found.path("state").asText());
        // آسیب‌دیده به سرویس برنمی‌گردد و در تعمیر می‌ماند.
        JsonNode equipment = getJson(supervisor, "/api/equipment/9");
        assertEquals("IN_REPAIR", equipment.path("status").asText());
        assertEquals("بخش داخلی", equipment.path("locationName").asText());
    }

    @Test
    void disposalRequestApproveRejectAndSelfApprovalGuard()
            throws Exception {
        String technician = login("mohammad.karimi");
        String supervisor = login("ali.rezaei");
        String admin = login("admin");

        // اسقاط دستگاه در حال جستجو ممکن نیست.
        mockMvc.perform(post("/api/missing/disposals")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":9,"reason":"LOST_UTL",
                                 "reasonNote":"پیدا نشد"}
                                """))
                .andExpect(status().isConflict());

        JsonNode request = postJson(technician, "/api/missing/disposals",
                """
                        {"equipmentId":8,"reason":"END_OF_LIFE",
                         "reasonNote":"سونوگرافی به پایان عمر رسیده و پروبش دیگر تأمین نمی‌شود"}
                        """);
        long disposalId = request.path("id").asLong();
        assertEquals("PENDING", request.path("state").asText());

        // تکنسین تأیید نمی‌کند؛ رد بدون دلیل هم ممکن نیست.
        mockMvc.perform(post("/api/missing/disposals/" + disposalId
                        + "/approve")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/missing/disposals/" + disposalId
                        + "/reject")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        JsonNode approved = postJson(supervisor,
                "/api/missing/disposals/" + disposalId + "/approve",
                "{\"note\":\"اسقاط تأیید می‌شود\"}");
        assertEquals("APPROVED", approved.path("state").asText());
        assertEquals("SCRAPPED", getJson(supervisor, "/api/equipment/8")
                .path("status").asText());
        // سابقه دستگاه پاک نشده است.
        JsonNode record = getJson(supervisor,
                "/api/equipment/8/complete-record");
        assertTrue(record.path("statusHistory").size() >= 2);
        // درخواست دوباره برای دستگاه اسقاط‌شده رد است.
        mockMvc.perform(post("/api/missing/disposals")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":8,"reason":"END_OF_LIFE",
                                 "reasonNote":"دوباره"}
                                """))
                .andExpect(status().isConflict());

        // سرپرست درخواست خودش را تأیید نمی‌کند؛ مدیر سیستم تأیید می‌کند.
        JsonNode own = postJson(supervisor, "/api/missing/disposals", """
                {"equipmentId":3,"reason":"OBSOLETE",
                 "reasonNote":"سی‌تی‌اسکن تازه نصب شده است"}
                """);
        long ownId = own.path("id").asLong();
        mockMvc.perform(post("/api/missing/disposals/" + ownId + "/approve")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        JsonNode rejected = postJson(admin,
                "/api/missing/disposals/" + ownId + "/reject",
                "{\"note\":\"سی‌تی‌اسکن هنوز در تصویربرداری لازم است\"}");
        assertEquals("REJECTED", rejected.path("state").asText());
        assertEquals("ACTIVE", getJson(supervisor, "/api/equipment/3")
                .path("status").asText());
    }

    @Test
    void approveSeededUtlDisposalScrapsAndKeepsHistory()
            throws Exception {
        String supervisor = login("ali.rezaei");
        JsonNode approved = postJson(supervisor,
                "/api/missing/disposals/2/approve",
                "{\"note\":\"حذف آمبولانس UTL از دارایی تأیید می‌شود\"}");
        assertEquals("APPROVED", approved.path("state").asText());
        assertEquals("SCRAPPED", getJson(supervisor, "/api/equipment/5")
                .path("status").asText());
        JsonNode detail = getJson(supervisor, "/api/missing/cases/2");
        assertEquals("SCRAPPED",
                detail.path("missingCase").path("state").asText());
        assertEquals(6, detail.path("history").size());
        assertEquals(3, detail.path("attempts").size());
    }

    @Test
    void foundFromUtlAutoRejectsPendingDisposal() throws Exception {
        String technician = login("mohammad.karimi");
        String supervisor = login("ali.rezaei");
        JsonNode found = postJson(technician, "/api/missing/cases/2/found",
                """
                        {"foundLocationId":8,"foundCondition":"HEALTHY",
                         "foundNote":"آمبولانس در پارکینگ اورژانس پیدا شد و سالم است"}
                        """);
        assertEquals("FOUND", found.path("state").asText());
        assertEquals("ACTIVE", getJson(supervisor, "/api/equipment/5")
                .path("status").asText());
        JsonNode disposals = getJson(supervisor,
                "/api/missing/disposals?state=REJECTED");
        boolean autoRejected = false;
        for (JsonNode item : disposals) {
            if (item.path("id").asLong() == 2) {
                autoRejected = item.path("decisionNote").asText()
                        .contains("پیدا شد");
            }
        }
        assertTrue(autoRejected);
    }

    @Test
    void manualStatusChangeAndNotifyAndExcel() throws Exception {
        String supervisor = login("ali.rezaei");
        String technician = login("mohammad.karimi");

        // وضعیت پیدا نشد/اسقاط از فرم ویرایش دستی گذاشته نمی‌شود.
        JsonNode equipment = getJson(supervisor, "/api/equipment/6");
        String update = """
                {"code":"%s","name":"%s","categoryId":%d,
                 "manufacturerId":%d,"model":"%s","serialNo":"%s",
                 "locationId":%d,"responsibleUserId":%d,
                 "status":"MISSING","purchaseDate":"%s",
                 "warrantyEnd":"%s"}
                """.formatted(equipment.path("code").asText(),
                equipment.path("name").asText(),
                equipment.path("categoryId").asLong(),
                equipment.path("manufacturerId").asLong(),
                equipment.path("model").asText(),
                equipment.path("serialNo").asText(),
                equipment.path("locationId").asLong(),
                equipment.path("responsibleUserId").asLong(),
                equipment.path("purchaseDate").asText(),
                equipment.path("warrantyEnd").asText());
        mockMvc.perform(put("/api/equipment/6")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isConflict());

        // ارسال دستی هشدار پرونده معوق: اعلان و لاگ حالت تست.
        mockMvc.perform(post("/api/missing/cases/1/notify")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isForbidden());
        JsonNode notified = postJson(supervisor,
                "/api/missing/cases/1/notify", "{}");
        assertTrue(notified.path("notice").path("logsCreated").asInt() > 0);
        JsonNode detail = getJson(supervisor, "/api/missing/cases/1");
        assertTrue(detail.path("noticeLogs").size() >= 2);

        byte[] excel = mockMvc.perform(get("/api/missing/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString(
                                "missing-utl-report.xlsx")))
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(excel))) {
            assertEquals(5, workbook.getNumberOfSheets());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("هشدارها", workbook.getSheetAt(1).getSheetName());
            assertEquals("اسقاط‌ها", workbook.getSheetAt(4).getSheetName());
            assertTrue(workbook.getSheetAt(1).isRightToLeft());
        }
    }
}
