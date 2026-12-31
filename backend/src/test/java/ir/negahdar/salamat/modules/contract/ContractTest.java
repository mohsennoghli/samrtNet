package ir.negahdar.salamat.modules.contract;

import static org.hamcrest.Matchers.containsString;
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
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.repository.UserNotificationRepository;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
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
 * قرارداد سرویس و گارانتی (گام ۱۰). داده نمونه: ۹ قرارداد (سی‌تی کامل،
 * ونتیلاتورها، سونوگرافی رو به انقضای ۷ روزه، آنالایزر منقضی معوق،
 * زنجیره تمدید مانیتورها، اتوکلاو فسخ‌شده، گاز طبی ۳۰ روزه و بیهوشی
 * ۹۰ روزه) و گارانتی‌های رو به انقضای ۹۰/۳۰/۷ روزه.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ContractTest {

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

    private void assertMoney(JsonNode node, String field, String expected) {
        assertEquals(0, new BigDecimal(expected)
                .compareTo(node.path(field).decimalValue()),
                field + " = " + node.path(field));
    }

    @Test
    void seededContractsCoverExpiringExpiredRenewedTerminated() throws Exception {
        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/contracts")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9));
        mockMvc.perform(get("/api/contracts?expiry=EXPIRING")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get("/api/contracts?expiry=EXPIRED")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].contractNo").value("CON-1403-014"))
                .andExpect(jsonPath("$[0].daysLeft").value(-10));
        mockMvc.perform(get("/api/contracts?status=TERMINATED")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/contracts?q=CON-1405")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // قرارداد تمدیدی مانیتورها: سهم هزینه هر دستگاه و سابقه تمدید.
        JsonNode renewed = getJson(supervisor, "/api/contracts/6");
        assertEquals("CON-1403-009",
                renewed.path("contract").path("previousContractNo").asText());
        assertEquals("PREMIUM",
                renewed.path("contract").path("serviceLevel").asText());
        assertEquals(12,
                renewed.path("contract").path("responseTimeHours").asInt());
        assertTrue(renewed.path("contract").path("coversParts").asBoolean());
        assertTrue(renewed.path("contract").path("coversLoaner").asBoolean());
        assertEquals(2, renewed.path("equipment").size());
        assertMoney(renewed.path("equipment").get(0), "shareAmount",
                "120000000");
        assertMoney(renewed.path("equipment").get(1), "shareAmount",
                "75000000");
        assertEquals(3, renewed.path("installments").size());
        assertEquals(1, renewed.path("contract")
                .path("paidInstallments").asInt());
        assertEquals("RENEWED_FROM",
                renewed.path("history").get(0).path("action").asText());

        JsonNode previous = getJson(supervisor, "/api/contracts/5");
        assertEquals("RENEWED",
                previous.path("contract").path("status").asText());
        assertEquals("CON-1405-009",
                previous.path("contract").path("nextContractNo").asText());

        // سونوگرافی ۷ روز دیگر منقضی می‌شود و لاگ هشدار نمونه دارد.
        JsonNode expiring = getJson(supervisor, "/api/contracts/3");
        assertEquals("EXPIRING",
                expiring.path("contract").path("expiryState").asText());
        assertEquals(7, expiring.path("contract").path("daysLeft").asInt());
        assertEquals(2, expiring.path("noticeLogs").size());
        assertEquals("CONTRACT-D7",
                expiring.path("noticeLogs").get(0).path("triggerKey").asText());
    }

    @Test
    void reportShowsAnnualCostExpiringAndWarranties() throws Exception {
        String supervisor = login("ali.rezaei");
        JsonNode report = getJson(supervisor, "/api/contracts/report");
        assertEquals(9, report.path("totalContracts").asInt());
        assertEquals(7, report.path("activeContracts").asInt());
        assertEquals(1, report.path("terminatedContracts").asInt());
        assertEquals(1, report.path("renewedContracts").asInt());
        assertEquals(3, report.path("expiringIn90").asInt());
        assertEquals(2, report.path("expiringIn30").asInt());
        assertEquals(1, report.path("expiringIn7").asInt());
        assertEquals(1, report.path("expiredContracts").asInt());
        assertMoney(report, "totalActiveAmount", "2465000000");
        // هزینه سالانه جاری: ۸۵۰+۳۲۰+۲۴۰+۱۹۵+۴۲۰+۲۶۰ میلیون تومان
        assertMoney(report, "annualCostActive", "2285000000");
        assertEquals(9, report.path("unpaidInstallments").asInt());
        assertEquals(3, report.path("overdueInstallments").asInt());
        assertMoney(report, "unpaidAmount", "867500000");
        // سه دستگاه استخر جایگزین گام ۱۱ و چهار دستگاه هم‌مدل گام ۱۳
        // هم گارانتی فعال دارند
        assertEquals(17, report.path("warrantiesTotal").asInt());
        assertEquals(11, report.path("warrantiesActive").asInt());
        assertEquals(3, report.path("warrantiesExpiringIn90").asInt());
        assertEquals(6, report.path("warrantiesExpired").asInt());
        assertEquals(3, report.path("expiringList").size());
        assertEquals(1, report.path("expiredList").size());
        assertEquals(3, report.path("warrantyExpiringList").size());
        // جمع هزینه سالانه به تفکیک سال = جمع مبلغ همه قراردادها
        BigDecimal yearsSum = BigDecimal.ZERO;
        for (JsonNode year : report.path("annualCosts")) {
            yearsSum = yearsSum.add(year.path("amount").decimalValue());
        }
        assertEquals(0, new BigDecimal("2705000000").compareTo(yearsSum));
    }

    private String saveBody(String contractNo, String equipmentJson) {
        LocalDate today = LocalDate.now();
        return """
                {"contractNo":"%s","title":"قرارداد آزمایشی %s",
                 "vendorName":"شرکت آزمایشی","vendorContactName":"آقای تست",
                 "vendorPhone":"09120000009","startDate":"%s","endDate":"%s",
                 "amount":100000000,"serviceLevel":"FULL",
                 "responseTimeHours":4,"coversParts":true,"coversLabor":true,
                 "coversLoaner":true,"coversPm":true,"installmentCount":4,
                 "notes":"توضیح آزمایشی","equipment":%s}
                """.formatted(contractNo, contractNo, today,
                today.plusDays(364), equipmentJson);
    }

    @Test
    void createGroupContractSplitsCostAndInstallments() throws Exception {
        String supervisor = login("ali.rezaei");
        String body = mockMvc.perform(post("/api/contracts")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveBody("CON-TEST-001",
                                "[{\"equipmentId\":4,\"allocatedAmount\":60000000},"
                                        + "{\"equipmentId\":5}]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contract.contractNo")
                        .value("CON-TEST-001"))
                .andExpect(jsonPath("$.contract.equipmentCount").value(2))
                .andExpect(jsonPath("$.installments.length()").value(4))
                .andReturn().getResponse().getContentAsString();
        JsonNode created = mapper.readTree(body);
        // سهم دستی چیلر ۶۰ و باقی‌مانده برای آمبولانس ۴۰ میلیون است
        // (فهرست دستگاه‌ها به ترتیب کد است: آمبولانس قبل از چیلر).
        assertEquals("AMB-0001", created.path("equipment").get(0)
                .path("equipmentCode").asText());
        assertMoney(created.path("equipment").get(0), "shareAmount",
                "40000000");
        assertEquals("FAC-0001", created.path("equipment").get(1)
                .path("equipmentCode").asText());
        assertMoney(created.path("equipment").get(1), "shareAmount",
                "60000000");
        for (JsonNode installment : created.path("installments")) {
            assertMoney(installment, "amount", "25000000");
            assertEquals(false, installment.path("paid").asBoolean());
        }
        assertEquals(LocalDate.now().toString(),
                created.path("installments").get(0).path("dueDate").asText());
        assertEquals(LocalDate.now().plusDays(91).toString(),
                created.path("installments").get(1).path("dueDate").asText());

        // شماره تکراری، بدون دستگاه و سهم بیشتر از مبلغ رد می‌شوند.
        mockMvc.perform(post("/api/contracts")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveBody("CON-TEST-001",
                                "[{\"equipmentId\":4}]")))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/contracts")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveBody("CON-TEST-002", "[]")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/contracts")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveBody("CON-TEST-003",
                                "[{\"equipmentId\":4,\"allocatedAmount\":90000000},"
                                        + "{\"equipmentId\":5,\"allocatedAmount\":20000000}]")))
                .andExpect(status().isBadRequest());

        // تکنسین قرارداد ثبت نمی‌کند.
        String technician = login("reza.mohammadi");
        mockMvc.perform(post("/api/contracts")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveBody("CON-TEST-004",
                                "[{\"equipmentId\":4}]")))
                .andExpect(status().isForbidden());
    }

    @Test
    void installmentPaymentBlocksMoneyChangeOnUpdate() throws Exception {
        String supervisor = login("ali.rezaei");
        JsonNode detail = getJson(supervisor, "/api/contracts/3");
        long installmentId = detail.path("installments").get(3)
                .path("id").asLong();
        mockMvc.perform(put("/api/contracts/3/installments/" + installmentId)
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paid\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contract.paidInstallments").value(4))
                .andExpect(jsonPath("$.installments[3].paid").value(true));

        // با قسط پرداخت‌شده مبلغ قرارداد عوض نمی‌شود.
        String changed = saveBody("CON-1404-003", "[{\"equipmentId\":8}]")
                .replace("100000000", "300000000");
        mockMvc.perform(put("/api/contracts/3")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changed))
                .andExpect(status().isConflict());
    }

    @Test
    void renewCreatesChainAndTerminateReactivateWork() throws Exception {
        String supervisor = login("ali.rezaei");
        LocalDate start = LocalDate.now().plusDays(8);
        String renewBody = """
                {"contractNo":"CON-1405-003","title":"قرارداد سرویس سونوگرافی (تمدید)",
                 "vendorName":"شرکت تصویربرداری پزشکی پارس",
                 "startDate":"%s","endDate":"%s","amount":260000000,
                 "serviceLevel":"PREMIUM","responseTimeHours":12,
                 "coversParts":true,"coversLabor":true,"coversLoaner":true,
                 "coversPm":true,"installmentCount":2,"equipment":[]}
                """.formatted(start, start.plusDays(364));
        String body = mockMvc.perform(post("/api/contracts/3/renew")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renewBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contract.previousContractNo")
                        .value("CON-1404-003"))
                .andExpect(jsonPath("$.contract.equipmentCount").value(1))
                .andExpect(jsonPath("$.equipment[0].equipmentCode")
                        .value("IMG-0008"))
                .andReturn().getResponse().getContentAsString();
        long renewedId = mapper.readTree(body).path("contract")
                .path("id").asLong();

        JsonNode previous = getJson(supervisor, "/api/contracts/3");
        assertEquals("RENEWED",
                previous.path("contract").path("status").asText());
        assertEquals("CON-1405-003",
                previous.path("contract").path("nextContractNo").asText());
        assertTrue(previous.path("history").toString()
                .contains("RENEWED"));

        // تمدید دوباره قرارداد قبلی و تمدید قرارداد فسخ‌شده ممکن نیست.
        mockMvc.perform(post("/api/contracts/3/renew")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renewBody.replace("CON-1405-003",
                                "CON-1405-004")))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/contracts/7/renew")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renewBody.replace("CON-1405-003",
                                "CON-1405-005")))
                .andExpect(status().isConflict());

        // فسخ با دلیل و فعال‌سازی دوباره روی قرارداد تازه.
        mockMvc.perform(post("/api/contracts/" + renewedId + "/terminate")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/contracts/" + renewedId + "/terminate")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"توافق طرفین\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contract.status").value("TERMINATED"))
                .andExpect(jsonPath("$.contract.terminationReason")
                        .value("توافق طرفین"));
        mockMvc.perform(post("/api/contracts/" + renewedId + "/reactivate")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contract.status").value("ACTIVE"));
    }

    @Test
    void equipmentPanelShowsCoverageCostAndWarranty() throws Exception {
        String supervisor = login("ali.rezaei");

        // مانیتور: قرارداد تمدیدی فعال و هزینه سالانه جاری سهم آن.
        JsonNode monitor = getJson(supervisor, "/api/contracts/equipment/2");
        assertEquals("CONTRACT", monitor.path("coverageType").asText());
        assertEquals("ACTIVE", monitor.path("coverageState").asText());
        assertMoney(monitor, "currentAnnualCost", "120000000");
        assertMoney(monitor, "totalContractCost", "210000000");
        assertEquals(2, monitor.path("contracts").size());

        // الکتروکاردیوگراف: گارانتی ۷ روز دیگر تمام می‌شود.
        JsonNode ecg = getJson(supervisor, "/api/contracts/equipment/13");
        assertEquals("WARRANTY", ecg.path("coverageType").asText());
        assertEquals("EXPIRING", ecg.path("coverageState").asText());
        assertEquals(7, ecg.path("daysLeft").asInt());
        assertEquals("نماینده Mindray",
                ecg.path("warranty").path("provider").asText());
        assertTrue(ecg.path("warranty").path("terms").asText()
                .contains("باتری"));

        // آنالایزر: قرارداد منقضی معوق؛ چیلر: بدون پوشش.
        JsonNode analyzer = getJson(supervisor, "/api/contracts/equipment/9");
        assertEquals("EXPIRED", analyzer.path("coverageState").asText());
        JsonNode chiller = getJson(supervisor, "/api/contracts/equipment/4");
        assertEquals("NONE", chiller.path("coverageType").asText());

        // ثبت گارانتی چیلر و رد شدن پایان قبل از شروع.
        LocalDate today = LocalDate.now();
        mockMvc.perform(put("/api/contracts/warranty/4")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"warrantyStart\":\"" + today
                                + "\",\"warrantyEnd\":\"" + today.plusDays(180)
                                + "\",\"warrantyProvider\":\"شرکت تأسیسات مرکزی\""
                                + ",\"warrantyTerms\":\"گارانتی قطعه و اجرت\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverageType").value("WARRANTY"))
                .andExpect(jsonPath("$.warranty.provider")
                        .value("شرکت تأسیسات مرکزی"));
        mockMvc.perform(put("/api/contracts/warranty/4")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"warrantyStart\":\"" + today
                                + "\",\"warrantyEnd\":\"" + today.minusDays(1)
                                + "\"}"))
                .andExpect(status().isBadRequest());

        // نشان پوشش روی کارت دستگاه در فهرست تجهیزات هم هست.
        JsonNode list = getJson(supervisor, "/api/equipment");
        JsonNode ecgCard = null;
        for (JsonNode item : list) {
            if ("MON-0013".equals(item.path("code").asText())) {
                ecgCard = item;
            }
        }
        assertTrue(ecgCard != null);
        assertEquals("WARRANTY", ecgCard.path("coverageType").asText());
        assertEquals("EXPIRING", ecgCard.path("coverageState").asText());
        assertEquals(7, ecgCard.path("coverageDaysLeft").asInt());
    }

    @Test
    void manualExpiryNoticeGoesInAppAndReminderChannel() throws Exception {
        String supervisor = login("ali.rezaei");
        // قرارداد سونوگرافی: مسئول دستگاه همان سرپرست است.
        mockMvc.perform(post("/api/contracts/3/notify")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notice.inAppCount").value(1))
                .andExpect(jsonPath("$.notice.emailSmsLogCount").value(2))
                .andExpect(jsonPath("$.notice.summary",
                        containsString("اعلان داخل برنامه")))
                .andExpect(jsonPath("$.detail.noticeLogs.length()").value(4));

        // گارانتی الکتروکاردیوگراف: مسئول دستگاه و سرپرست.
        mockMvc.perform(post("/api/contracts/warranty/13/notify")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notice.inAppCount").value(2))
                .andExpect(jsonPath("$.notice.emailSmsLogCount").value(4));
    }

    @Test
    void dailyRunAlertsContractAndWarrantyAt90_30_7AndOverdue()
            throws Exception {
        ReminderDtos.RunResult first =
                reminderService.runForDate(LocalDate.now());
        // ۱۴ لاگ PM/فراخوان + ۸ لاگ قرارداد + ۷ لاگ گارانتی
        // + ۵ لاگ هشدار برگشت جایگزین معوق گام ۱۱
        // + ۷ لاگ هشدار پیدا نشد و UTL گام ۱۲
        // + ۸ لاگ هشدار حداقل موجودی انبار گام ۱۴ (المنت زیر حداقل و
        // باتری تمام‌شده؛ مسئول انبار و سرپرست، هر دو کانال)
        // + ۲ لاگ PM معوق دستگاه بیهوشی بحرانی گام ۱۹
        // (۵ لاگ نمونه هشدار امروز از قبل هست و تکراری حساب می‌شود).
        assertEquals(57, first.remindersCreated());
        assertEquals(5, first.duplicatesSkipped());

        var triggers = notificationLogRepository.findAll().stream()
                .map(log -> log.getTriggerKey()).toList();
        assertTrue(triggers.contains("CONTRACT-D90"));
        assertTrue(triggers.contains("CONTRACT-D30"));
        assertTrue(triggers.contains("CONTRACT-D7"));
        assertTrue(triggers.contains(
                "CONTRACT-OVERDUE-" + LocalDate.now()));
        assertTrue(triggers.contains("WARRANTY-D90"));
        assertTrue(triggers.contains("WARRANTY-D30"));
        assertTrue(triggers.contains("WARRANTY-D7"));

        // اعلان داخل برنامه هشدار ۳۰ روزه قرارداد گاز طبی برای سرپرست.
        assertTrue(userNotificationRepository
                .existsByUserIdAndServiceContractIdAndTriggerKey(
                        1L, 8L, "CONTRACT-D30"));
        assertTrue(userNotificationRepository
                .existsByUserIdAndEquipmentIdAndTriggerKey(
                        1L, 1L, "WARRANTY-D30"));

        // اجرای دوباره همان روز هیچ لاگ و اعلان تازه‌ای نمی‌سازد.
        long notificationsBefore = userNotificationRepository.count();
        ReminderDtos.RunResult second =
                reminderService.runForDate(LocalDate.now());
        assertEquals(0, second.remindersCreated());
        assertEquals(notificationsBefore,
                userNotificationRepository.count());
    }

    @Test
    void excelReportHasAllSheets() throws Exception {
        String supervisor = login("ali.rezaei");
        byte[] bytes = mockMvc.perform(get("/api/contracts/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        containsString("contract-warranty-report.xlsx")))
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(bytes))) {
            assertEquals(6, workbook.getNumberOfSheets());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("قراردادها", workbook.getSheetAt(1).getSheetName());
            assertEquals("رو به انقضا و معوق",
                    workbook.getSheetAt(2).getSheetName());
            assertEquals("هزینه سالانه",
                    workbook.getSheetAt(3).getSheetName());
            assertEquals("هزینه هر دستگاه",
                    workbook.getSheetAt(4).getSheetName());
            assertEquals("گارانتی‌ها", workbook.getSheetAt(5).getSheetName());
            // سربرگ + ۹ قرارداد نمونه
            assertEquals(9, workbook.getSheetAt(1).getLastRowNum());
            // سربرگ + ۱ معوق + ۳ رو به انقضا
            assertEquals(4, workbook.getSheetAt(2).getLastRowNum());
            assertTrue(workbook.getSheetAt(1).isRightToLeft());
        }
    }
}
