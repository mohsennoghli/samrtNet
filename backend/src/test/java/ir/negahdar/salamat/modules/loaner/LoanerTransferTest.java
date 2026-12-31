package ir.negahdar.salamat.modules.loaner;

import static org.hamcrest.Matchers.containsString;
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
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.repository.UserNotificationRepository;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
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
 * دستگاه جایگزین و جابه‌جایی بین بخش‌ها (گام ۱۱). داده نمونه: استخر
 * چهار دستگاه (الکتروکاردیوگراف در CCU با برگشت دو روز معوق، مانیتور
 * در اتاق عمل، پمپ و ونتیلاتور پرتابل موجود)، دو تحویل برگشته
 * (سالم و آسیب‌دیده) و هشت جابه‌جایی با سابقه.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LoanerTransferTest {

    private static final String SIGNATURE =
            "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII=";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @Autowired
    private UserNotificationRepository userNotificationRepository;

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

    private String deliverBody(long brokenId, long loanerId, long departmentId,
                               LocalDate expectedReturn) {
        return """
                {"brokenEquipmentId":%d,"loanerEquipmentId":%d,
                 "departmentLocationId":%d,"expectedReturnDate":"%s",
                 "receiverUserId":4,"receiverName":"مریم حسینی",
                 "receiverSignature":"%s",
                 "handoverNote":"تحویل آزمایشی با متعلقات کامل"}
                """.formatted(brokenId, loanerId, departmentId,
                expectedReturn, SIGNATURE);
    }

    @Test
    void seededPoolAssignmentsAndTransfersCoverAllStates() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode pool = getJson(supervisor, "/api/loaners/pool");
        assertEquals(4, pool.size());
        JsonNode available = getJson(supervisor,
                "/api/loaners/pool?state=AVAILABLE");
        assertEquals(2, available.size());
        JsonNode inUse = getJson(supervisor, "/api/loaners/pool?state=IN_USE");
        assertEquals(2, inUse.size());

        JsonNode overdue = getJson(supervisor,
                "/api/loaners/assignments?state=OVERDUE");
        assertEquals(1, overdue.size());
        assertEquals("MON-0013",
                overdue.get(0).path("loanerEquipmentCode").asText());
        assertEquals("MED-0002",
                overdue.get(0).path("brokenEquipmentCode").asText());
        assertEquals(-2, overdue.get(0).path("daysLeft").asInt());
        assertEquals("CCU", overdue.get(0).path("departmentName").asText());
        assertTrue(overdue.get(0).path("receiverSignature").asText()
                .startsWith("data:image/png;base64,"));

        assertEquals(2, getJson(supervisor,
                "/api/loaners/assignments?state=OPEN").size());
        JsonNode returned = getJson(supervisor,
                "/api/loaners/assignments?state=RETURNED");
        assertEquals(2, returned.size());
        assertEquals(8, getJson(supervisor, "/api/loaners/transfers").size());
        assertEquals(2, getJson(supervisor,
                "/api/loaners/transfers?reason=LOANER_RETURN").size());

        JsonNode report = getJson(supervisor, "/api/loaners/report");
        assertEquals(4, report.path("poolTotal").asInt());
        assertEquals(2, report.path("available").asInt());
        assertEquals(2, report.path("inUse").asInt());
        assertEquals(0, report.path("outOfService").asInt());
        assertEquals(2, report.path("openAssignments").asInt());
        assertEquals(1, report.path("overdueAssignments").asInt());
        assertEquals(2, report.path("returnedAssignments").asInt());
        assertEquals(1, report.path("damagedReturns").asInt());
        assertEquals(8, report.path("transfersTotal").asInt());
        assertEquals(1, report.path("overdueList").size());

        // پرونده دستگاه اصلی جایگزینش را نشان می‌دهد و پرونده جایگزین
        // سابقه تحویل و جابه‌جایی خودش را دارد.
        JsonNode broken = getJson(supervisor, "/api/loaners/equipment/2");
        assertEquals("MON-0013",
                broken.path("openAsBroken").path("loanerEquipmentCode")
                        .asText());
        assertTrue(broken.path("openAsBroken").path("overdue").asBoolean());
        JsonNode loaner = getJson(supervisor, "/api/loaners/equipment/13");
        assertTrue(loaner.path("loaner").asBoolean());
        assertEquals("IN_USE", loaner.path("state").asText());
        assertEquals("واحد مهندسی پزشکی",
                loaner.path("homeLocationName").asText());
        assertEquals(1, loaner.path("transfers").size());
        assertEquals("LOANER_DELIVERY",
                loaner.path("transfers").get(0).path("reason").asText());

        // نشان کارت دستگاه در فهرست تجهیزات.
        JsonNode equipment = getJson(supervisor, "/api/equipment");
        for (JsonNode item : equipment) {
            if (item.path("id").asLong() == 13) {
                assertTrue(item.path("loaner").asBoolean());
                assertEquals("IN_USE", item.path("loanerState").asText());
                assertTrue(item.path("loanerOverdue").asBoolean());
                assertEquals("MED-0002",
                        item.path("loanerForEquipmentCode").asText());
            }
            if (item.path("id").asLong() == 2) {
                assertEquals("MON-0013",
                        item.path("hasLoanerCode").asText());
                assertTrue(item.path("hasLoanerOverdue").asBoolean());
            }
            if (item.path("id").asLong() == 16) {
                assertEquals("AVAILABLE", item.path("loanerState").asText());
            }
        }
    }

    @Test
    void registerAndRemovePoolDevice() throws Exception {
        String supervisor = login("ali.rezaei");
        String technician = login("mohammad.karimi");

        // آنالایزر آزمایشگاه از گام ۱۲ پیدا‌نشده است؛ ثبت استخر با
        // پمپ انفوزیون ICU سنجیده می‌شود.
        // تکنسین استخر را مدیریت نمی‌کند.
        mockMvc.perform(post("/api/loaners/pool")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipmentId\":14,\"homeLocationId\":13}"))
                .andExpect(status().isForbidden());

        JsonNode registered = postJson(supervisor, "/api/loaners/pool",
                "{\"equipmentId\":14,\"homeLocationId\":13}");
        assertEquals("AVAILABLE", registered.path("state").asText());
        assertEquals("واحد مهندسی پزشکی",
                registered.path("currentLocationName").asText());
        assertEquals(5, getJson(supervisor, "/api/loaners/pool").size());
        // جابه‌جایی ثبت در استخر در سابقه دستگاه ماند.
        JsonNode panel = getJson(supervisor, "/api/loaners/equipment/14");
        assertEquals(1, panel.path("transfers").size());

        // ثبت دوباره همان دستگاه رد می‌شود.
        mockMvc.perform(post("/api/loaners/pool")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipmentId\":14,\"homeLocationId\":13}"))
                .andExpect(status().isConflict());

        // دستگاه در استفاده از استخر خارج نمی‌شود.
        mockMvc.perform(post("/api/loaners/pool/13/remove")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isConflict());

        JsonNode removed = postJson(supervisor, "/api/loaners/pool/14/remove",
                "{}");
        assertTrue(removed.path("state").isNull());
        assertEquals(4, getJson(supervisor, "/api/loaners/pool").size());
    }

    @Test
    void deliverAndReturnLoanerWithSignatureAndHealth() throws Exception {
        String technician = login("mohammad.karimi");
        String supervisor = login("ali.rezaei");
        LocalDate expected = LocalDate.now().plusDays(4);

        // تحویل بدون امضای تحویل‌گیرنده ممکن نیست.
        mockMvc.perform(post("/api/loaners/assignments")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deliverBody(1, 17, 3, expected)
                                .replace(SIGNATURE, "")))
                .andExpect(status().isBadRequest());

        // دستگاهی که در استخر نیست تحویل داده نمی‌شود.
        mockMvc.perform(post("/api/loaners/assignments")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deliverBody(1, 9, 3, expected)))
                .andExpect(status().isConflict());

        // جایگزین در استفاده دوباره تحویل داده نمی‌شود.
        mockMvc.perform(post("/api/loaners/assignments")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deliverBody(1, 13, 3, expected)))
                .andExpect(status().isConflict());

        // تحویل ونتیلاتور پرتابل به ICU هنگام تعمیر ونتیلاتور اصلی.
        JsonNode delivered = postJson(technician, "/api/loaners/assignments",
                deliverBody(1, 17, 3, expected));
        long assignmentId = delivered.path("id").asLong();
        assertEquals("IN_USE", delivered.path("state").asText());
        assertEquals("ICU", delivered.path("departmentName").asText());
        assertEquals(4, delivered.path("daysLeft").asInt());

        JsonNode poolItem = getJson(supervisor,
                "/api/loaners/pool?q=RES-0017").get(0);
        assertEquals("IN_USE", poolItem.path("state").asText());
        assertEquals("ICU", poolItem.path("currentLocationName").asText());
        // جابه‌جایی تحویل خودکار ساخته شد.
        JsonNode panel = getJson(supervisor, "/api/loaners/equipment/17");
        assertEquals(1, panel.path("transfers").size());
        assertEquals("LOANER_DELIVERY",
                panel.path("transfers").get(0).path("reason").asText());
        // تحویل‌گیرنده بخش اعلان داخل برنامه گرفت.
        String maryam = login("maryam.hosseini");
        JsonNode notifications = getJson(maryam, "/api/my-notifications");
        boolean found = false;
        for (JsonNode item : notifications.path("items")) {
            if (item.path("loanerAssignmentId").asLong() == assignmentId) {
                found = true;
            }
        }
        assertTrue(found);

        // تمدید برگشت وقتی تعمیر طول کشید.
        JsonNode extended = postJson(supervisor,
                "/api/loaners/assignments/" + assignmentId + "/extend",
                "{\"expectedReturnDate\":\""
                        + LocalDate.now().plusDays(9)
                        + "\",\"note\":\"قطعه ونتیلاتور دیر رسید\"}");
        assertEquals(9, extended.path("daysLeft").asInt());

        // برگشت آسیب‌دیده: دستگاه به تعمیر می‌رود و خارج از سرویس می‌شود.
        String returnBody = """
                {"returnCondition":"DAMAGED",
                 "returnReceiverName":"علی رضایی",
                 "returnSignature":"%s",
                 "returnNote":"دسته حمل ترک برداشته است"}
                """.formatted(SIGNATURE);
        JsonNode returned = postJson(technician,
                "/api/loaners/assignments/" + assignmentId + "/return",
                returnBody);
        assertEquals("RETURNED", returned.path("state").asText());
        assertEquals("آسیب‌دیده",
                returned.path("returnConditionLabel").asText());

        JsonNode afterReturn = getJson(supervisor,
                "/api/loaners/pool?q=RES-0017").get(0);
        assertEquals("OUT_OF_SERVICE", afterReturn.path("state").asText());
        assertEquals("واحد مهندسی پزشکی",
                afterReturn.path("currentLocationName").asText());
        JsonNode panelAfter = getJson(supervisor,
                "/api/loaners/equipment/17");
        assertEquals(2, panelAfter.path("transfers").size());
        assertEquals("LOANER_RETURN",
                panelAfter.path("transfers").get(0).path("reason").asText());

        // برگشت دوباره همان تحویل ممکن نیست.
        mockMvc.perform(post("/api/loaners/assignments/" + assignmentId
                                + "/return")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(returnBody))
                .andExpect(status().isConflict());
    }

    @Test
    void transferBetweenDepartmentsKeepsHistory() throws Exception {
        String technician = login("mohammad.karimi");
        String requester = login("maryam.hosseini");

        // درخواست‌کننده جابه‌جایی ثبت نمی‌کند.
        String body = """
                {"equipmentId":8,"toLocationId":6,"reason":"NEED_IN_WARD",
                 "reasonNote":"برگشت سونوگرافی به تصویربرداری",
                 "receiverName":"سرپرست تصویربرداری"}
                """;
        mockMvc.perform(post("/api/loaners/transfers")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        JsonNode transfer = postJson(technician, "/api/loaners/transfers",
                body);
        assertEquals("اورژانس", transfer.path("fromLocationName").asText());
        assertEquals("تصویربرداری", transfer.path("toLocationName").asText());
        assertEquals("نیاز بخش", transfer.path("reasonLabel").asText());
        assertEquals("محمد کریمی",
                transfer.path("responsibleUserName").asText());

        // سابقه هر دو جابه‌جایی در پرونده دستگاه است و محل جاری عوض شد.
        String supervisor = login("ali.rezaei");
        JsonNode panel = getJson(supervisor, "/api/loaners/equipment/8");
        assertEquals("تصویربرداری",
                panel.path("currentLocationName").asText());
        assertEquals(2, panel.path("transfers").size());

        // جابه‌جایی به همان محل و دلیل تحویل جایگزین دستی رد می‌شود.
        mockMvc.perform(post("/api/loaners/transfers")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/loaners/transfers")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("NEED_IN_WARD", "LOANER_RETURN")
                                .replace("\"toLocationId\":6",
                                        "\"toLocationId\":8")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void overdueLoanerWarnsThroughReminderRunAndManualNotify()
            throws Exception {
        String supervisor = login("ali.rezaei");

        // هشدار دستی تحویل معوق: اعلان داخل برنامه و لاگ ایمیل/پیامک
        // حالت تست برای تحویل‌گیرنده، مسئول‌ها و سرپرست.
        JsonNode notified = postJson(supervisor,
                "/api/loaners/assignments/1/notify", "{}");
        assertTrue(notified.path("notice").path("logsCreated").asInt() > 0);
        JsonNode detail = getJson(supervisor, "/api/loaners/assignments/1");
        assertTrue(detail.path("noticeLogs").size() >= 2);
        assertTrue(detail.path("noticeLogs").get(0).path("triggerKey")
                .asText().startsWith("LOANER-"));

        // اجرای روزانه یادآوری هم هشدار معوق را می‌سازد و تکراری نمی‌فرستد.
        long logsBefore = notificationLogRepository.count();
        reminderService.runForDate(LocalDate.now());
        long logsAfterFirst = notificationLogRepository.count();
        assertTrue(logsAfterFirst > logsBefore);
        assertTrue(notificationLogRepository
                .findTop50ByLoanerAssignmentIdOrderByCreatedAtDescIdDesc(1L)
                .stream()
                .anyMatch(log -> log.getTriggerKey()
                        .startsWith("LOANER-OVERDUE-")));
        assertTrue(userNotificationRepository
                .existsByUserIdAndLoanerAssignmentIdAndTriggerKey(1L, 1L,
                        "LOANER-OVERDUE-" + LocalDate.now()));
        reminderService.runForDate(LocalDate.now());
        assertEquals(logsAfterFirst, notificationLogRepository.count());
    }

    @Test
    void reportExcelHasPersianRtlSheets() throws Exception {
        String supervisor = login("ali.rezaei");
        byte[] xlsx = mockMvc.perform(get("/api/loaners/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string("Content-Disposition",
                        containsString("loaner-transfer-report.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(xlsx))) {
            assertEquals(5, workbook.getNumberOfSheets());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("استخر جایگزین",
                    workbook.getSheetAt(1).getSheetName());
            assertEquals("تحویل‌های باز و معوق",
                    workbook.getSheetAt(2).getSheetName());
            assertEquals("همه تحویل‌ها", workbook.getSheetAt(3).getSheetName());
            assertEquals("جابه‌جایی‌ها", workbook.getSheetAt(4).getSheetName());
            assertTrue(workbook.getSheetAt(1).isRightToLeft());
            // استخر: سرستون + ۴ دستگاه؛ تحویل باز: سرستون + ۲ تحویل
            assertEquals(4, workbook.getSheetAt(1).getLastRowNum());
            assertEquals(2, workbook.getSheetAt(2).getLastRowNum());
            assertEquals(8, workbook.getSheetAt(4).getLastRowNum());
        }
    }
}
