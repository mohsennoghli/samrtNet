package ir.negahdar.salamat.modules.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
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
 * انبار قطعات کامل (گام ۱۴). داده نمونه: ده قطعه، المنت اتوکلاو زیر
 * حداقل و باتری مانیتور تمام‌شده با سفارش باز، تحویل جزئی معوق المنت،
 * مصرف و برگشت روی دستور کارها و هشدار نمونه اتمام باتری.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InventoryTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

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

    private JsonNode putJson(String token, String path, String body)
            throws Exception {
        String response = mockMvc.perform(put(path)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response);
    }

    @Test
    void seededPartsLowStockDetailAndFilters() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode parts = getJson(supervisor, "/api/inventory/parts");
        assertEquals(10, parts.size());
        // تمام‌شده و زیر حداقل اول فهرست می‌آیند.
        assertEquals("PRT-0006", parts.get(0).path("code").asText());
        assertEquals("OUT", parts.get(0).path("stockState").asText());
        assertEquals("PRT-0003", parts.get(1).path("code").asText());
        assertEquals("LOW", parts.get(1).path("stockState").asText());

        assertEquals(2, getJson(supervisor,
                "/api/inventory/parts?stock=LOW_OR_OUT").size());
        assertEquals(1, getJson(supervisor,
                "/api/inventory/parts?stock=OUT").size());
        assertEquals(1, getJson(supervisor,
                "/api/inventory/parts?q=باتری").size());
        assertEquals(2, getJson(supervisor,
                "/api/inventory/parts?category=فیلتر").size());

        // جزئیات باتری تمام‌شده: دستگاه مرتبط، سفارش باز، گردش و لاگ هشدار.
        JsonNode battery = getJson(supervisor, "/api/inventory/parts/6");
        assertEquals(0, battery.path("part").path("currentStock").asInt());
        assertEquals(1, battery.path("part").path("minStock").asInt());
        assertEquals(4, battery.path("part").path("openOrderQty").asInt());
        assertEquals(3, battery.path("equipment").size());
        assertEquals("PO-0001",
                battery.path("orders").get(0).path("orderNo").asText());
        assertEquals("ORDERED",
                battery.path("orders").get(0).path("status").asText());
        assertTrue(battery.path("movements").size() >= 3);
        assertTrue(battery.path("noticeLogs").size() >= 1);
        assertEquals("LOW-SEED", battery.path("noticeLogs").get(0)
                .path("triggerKey").asText());

        // المنت: تحویل جزئی معوق و گردش با موجودی پس از هر حرکت.
        JsonNode element = getJson(supervisor, "/api/inventory/parts/3");
        JsonNode order = element.path("orders").get(0);
        assertEquals("PARTIAL", order.path("status").asText());
        assertTrue(order.path("overdue").asBoolean());
        assertEquals(2, order.path("remainingQty").asInt());
        assertEquals(1, element.path("movements").get(0)
                .path("balanceAfter").asInt());
    }

    @Test
    void createPartAutoCodeInitialStockAndDuplicateCode()
            throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode created = postJson(supervisor, "/api/inventory/parts",
                "{\"name\":\"فیوز منبع تغذیه\",\"category\":\"الکترونیکی\","
                        + "\"compatibleManufacturer\":\"Philips\","
                        + "\"compatibleModel\":\"IntelliVue MX750\","
                        + "\"unit\":\"عدد\",\"storageLocation\":\"قفسه ۳\","
                        + "\"purchasePrice\":250000,\"minStock\":2,"
                        + "\"initialStock\":3,\"supplierName\":\"پارس\","
                        + "\"warehouseResponsibleId\":6,"
                        + "\"equipmentIds\":[2,19]}");
        assertEquals("PRT-0011", created.path("part").path("code").asText());
        assertEquals(3, created.path("part").path("currentStock").asInt());
        assertEquals(250000,
                created.path("part").path("averagePrice").asLong());
        assertEquals(2, created.path("equipment").size());
        assertEquals(1, created.path("movements").size());
        assertEquals("PURCHASE",
                created.path("movements").get(0).path("type").asText());
        assertEquals(3, created.path("movements").get(0)
                .path("balanceAfter").asInt());

        // کد تکراری رد می‌شود.
        mockMvc.perform(post("/api/inventory/parts")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"prt-0001\",\"name\":\"تکراری\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("یکتا")));
    }

    @Test
    void purchaseInWeightedAverageAndAdjustWithReason() throws Exception {
        String supervisor = login("ali.rezaei");

        // منبع تغذیه: موجودی ۲ با میانگین ۱۷٫۵ میلیون؛ ورود ۲ تا با
        // ۱۹٫۵ میلیون میانگین را ۱۸٫۵ میلیون می‌کند.
        JsonNode afterPurchase = postJson(supervisor,
                "/api/inventory/parts/9/purchase",
                "{\"qty\":2,\"unitPrice\":19500000,"
                        + "\"reason\":\"خرید با فاکتور ۴۵۶\"}");
        assertEquals(4,
                afterPurchase.path("part").path("currentStock").asInt());
        assertEquals(18500000,
                afterPurchase.path("part").path("averagePrice").asLong());
        assertEquals(19500000,
                afterPurchase.path("part").path("purchasePrice").asLong());

        JsonNode afterAdjust = postJson(supervisor,
                "/api/inventory/parts/9/adjust",
                "{\"targetStock\":3,"
                        + "\"reason\":\"کسری انبارگردانی؛ یک برد آسیب دیده بود\"}");
        assertEquals(3, afterAdjust.path("part").path("currentStock").asInt());
        assertEquals("ADJUST",
                afterAdjust.path("movements").get(0).path("type").asText());
        assertEquals(-1,
                afterAdjust.path("movements").get(0).path("qty").asInt());

        // تعدیل به همان موجودی و تعدیل بدون دلیل رد می‌شود.
        mockMvc.perform(post("/api/inventory/parts/9/adjust")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStock\":3,\"reason\":\"تست\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/inventory/parts/9/adjust")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStock\":2,\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());
        // موجودی منفی ممکن نیست.
        mockMvc.perform(post("/api/inventory/parts/9/adjust")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStock\":-1,\"reason\":\"تست\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void orderLifecyclePartialFulfilledCancelAndGuards() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode order = postJson(supervisor, "/api/inventory/orders",
                "{\"partId\":4,\"supplierName\":\"شرکت تجهیزات پزشکی پارس\","
                        + "\"qty\":3,\"unitPrice\":2000000,"
                        + "\"expectedDate\":\"" + LocalDate.now().plusDays(7)
                        + "\"}");
        long orderId = order.path("id").asLong();
        assertEquals("PO-0007", order.path("orderNo").asText());
        assertEquals("REGISTERED", order.path("status").asText());

        JsonNode ordered = postJson(supervisor,
                "/api/inventory/orders/" + orderId + "/status",
                "{\"status\":\"ORDERED\"}");
        assertEquals("ORDERED", ordered.path("status").asText());

        // تحویل جزئی موجودی کابل ECG را از ۴ به ۵ می‌رساند.
        JsonNode partial = postJson(supervisor,
                "/api/inventory/orders/" + orderId + "/receive",
                "{\"qty\":1}");
        assertEquals("PARTIAL", partial.path("status").asText());
        assertEquals(2, partial.path("remainingQty").asInt());
        assertEquals(5, getJson(supervisor, "/api/inventory/parts/4")
                .path("part").path("currentStock").asInt());

        // تحویل بیش از باقی‌مانده رد می‌شود.
        mockMvc.perform(post("/api/inventory/orders/" + orderId + "/receive")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qty\":3}"))
                .andExpect(status().isConflict());

        JsonNode fulfilled = postJson(supervisor,
                "/api/inventory/orders/" + orderId + "/receive",
                "{\"qty\":2,\"unitPrice\":2100000}");
        assertEquals("FULFILLED", fulfilled.path("status").asText());
        assertEquals(7, getJson(supervisor, "/api/inventory/parts/4")
                .path("part").path("currentStock").asInt());

        // سفارش تحویل کامل ویرایش و تغییر وضعیت نمی‌شود.
        mockMvc.perform(post("/api/inventory/orders/" + orderId + "/status")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isConflict());

        // لغو سفارش باز و رد ساخت سفارش با وضعیت تحویل کامل.
        JsonNode toCancel = postJson(supervisor, "/api/inventory/orders",
                "{\"partId\":4,\"supplierName\":\"پارس\",\"qty\":1,"
                        + "\"status\":\"ORDERED\"}");
        JsonNode cancelled = postJson(supervisor,
                "/api/inventory/orders/" + toCancel.path("id").asLong()
                        + "/status",
                "{\"status\":\"CANCELLED\",\"reason\":\"نیاز برطرف شد\"}");
        assertEquals("CANCELLED", cancelled.path("status").asText());
        mockMvc.perform(post("/api/inventory/orders")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partId\":4,\"supplierName\":\"پارس\","
                                + "\"qty\":1,\"status\":\"FULFILLED\"}"))
                .andExpect(status().isConflict());

        // ویرایش سفارش باز.
        JsonNode editable = postJson(supervisor, "/api/inventory/orders",
                "{\"partId\":8,\"supplierName\":\"نماینده Getinge\","
                        + "\"qty\":2,\"unitPrice\":2400000}");
        JsonNode edited = putJson(supervisor,
                "/api/inventory/orders/" + editable.path("id").asLong(),
                "{\"partId\":8,\"supplierName\":\"نماینده Getinge\","
                        + "\"qty\":5,\"unitPrice\":2350000}");
        assertEquals(5, edited.path("orderedQty").asInt());
        assertEquals(2350000, edited.path("unitPrice").asLong());
    }

    @Test
    void consumeReturnOverStockAndCrossingAlert() throws Exception {
        String technician = login("mohammad.karimi");
        String supervisor = login("ali.rezaei");

        // واشر درب: موجودی ۳، حداقل ۲؛ مصرف ۲ روی دستور کار اتوکلاو
        // (WO-0002) موجودی را زیر حداقل می‌برد و هشدار می‌فرستد.
        JsonNode consumed = postJson(technician,
                "/api/inventory/work-orders/2/parts",
                "{\"partId\":8,\"qty\":2,\"note\":\"تعویض واشر دوم\"}");
        assertTrue(consumed.path("totalCost").asLong() >= 2_300_000L * 3);
        JsonNode gasket = getJson(supervisor, "/api/inventory/parts/8");
        assertEquals(1, gasket.path("part").path("currentStock").asInt());
        assertEquals("LOW", gasket.path("part").path("stockState").asText());
        assertTrue(gasket.path("noticeLogs").size() >= 4);
        assertTrue(gasket.path("noticeLogs").get(0).path("triggerKey")
                .asText().startsWith("LOW-TX-"));

        // اعلان داخل برنامه برای سرپرست با لینک قطعه آمده است.
        JsonNode notifications = getJson(supervisor, "/api/my-notifications");
        boolean partNotification = false;
        for (JsonNode item : notifications.path("items")) {
            if (item.path("partId").asLong() == 8L) {
                partNotification = true;
            }
        }
        assertTrue(partNotification);

        // مصرف بیش از موجودی رد می‌شود و موجودی منفی نمی‌شود.
        mockMvc.perform(post("/api/inventory/work-orders/2/parts")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partId\":8,\"qty\":2}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("موجودی")));
        assertEquals(1, getJson(supervisor, "/api/inventory/parts/8")
                .path("part").path("currentStock").asInt());

        // برگشت یک واشر مصرف‌نشده: موجودی و هزینه خالص برمی‌گردد.
        long consumptionId = 0;
        for (JsonNode item : consumed.path("items")) {
            if (item.path("partId").asLong() == 8L
                    && item.path("qty").asInt() == 2) {
                consumptionId = item.path("id").asLong();
            }
        }
        assertTrue(consumptionId > 0);
        JsonNode returned = postJson(technician,
                "/api/inventory/work-order-parts/" + consumptionId
                        + "/return",
                "{\"qty\":1,\"reason\":\"یک واشر مصرف نشد\"}");
        assertEquals(2, getJson(supervisor, "/api/inventory/parts/8")
                .path("part").path("currentStock").asInt());
        for (JsonNode item : returned.path("items")) {
            if (item.path("id").asLong() == consumptionId) {
                assertEquals(1, item.path("returnedQty").asInt());
                assertEquals(1, item.path("netQty").asInt());
                assertEquals(2300000, item.path("netCost").asLong());
            }
        }
        // برگشت بیش از مصرف خالص رد می‌شود.
        mockMvc.perform(post("/api/inventory/work-order-parts/"
                        + consumptionId + "/return")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qty\":2}"))
                .andExpect(status().isConflict());

        // درخواست‌کننده بخش مصرف قطعه ثبت نمی‌کند.
        String requester = login("maryam.hosseini");
        mockMvc.perform(post("/api/inventory/work-orders/2/parts")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partId\":8,\"qty\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void manualAlertAndDailyReminderWithoutDuplicates() throws Exception {
        String supervisor = login("ali.rezaei");

        // هشدار دستی باتری تمام‌شده: مسئول انبار و سرپرست، هر دو کانال.
        JsonNode alert = postJson(supervisor, "/api/inventory/parts/6/alert",
                "{}");
        assertEquals(2, alert.path("inAppCount").asInt());
        assertEquals(4, alert.path("logs").size());

        // قطعه با موجودی کافی هشدار نمی‌گیرد.
        mockMvc.perform(post("/api/inventory/parts/1/alert")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());

        // اجرای روزانه: المنت زیر حداقل هشدار می‌گیرد ولی باتری که
        // همین امروز هشدار دستی گرفته دوباره فرستاده نمی‌شود و اجرای
        // دوم هیچ لاگ قطعه تازه‌ای نمی‌سازد.
        long partLogsBefore = notificationLogRepository.findAll().stream()
                .filter(log -> log.getPart() != null).count();
        reminderService.runForDate(LocalDate.now());
        long partLogsAfterFirst = notificationLogRepository.findAll()
                .stream().filter(log -> log.getPart() != null).count();
        assertEquals(partLogsBefore + 4, partLogsAfterFirst);
        reminderService.runForDate(LocalDate.now());
        long partLogsAfterSecond = notificationLogRepository.findAll()
                .stream().filter(log -> log.getPart() != null).count();
        assertEquals(partLogsAfterFirst, partLogsAfterSecond);
    }

    @Test
    void reportValuesAndExcel() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode report = getJson(supervisor, "/api/inventory/report");
        assertEquals(10, report.path("partCount").asInt());
        assertEquals(2, report.path("lowCount").asInt());
        assertEquals(1, report.path("outCount").asInt());
        assertEquals(215920000, report.path("stockValue").asLong());
        assertEquals(4, report.path("openOrderCount").asInt());
        assertEquals(46, report.path("openOrderQty").asInt());
        assertEquals(98700000, report.path("openOrderAmount").asLong());
        assertEquals(13, report.path("periodConsumedQty").asInt());
        assertEquals(1, report.path("periodReturnedQty").asInt());
        assertEquals(12, report.path("periodNetQty").asInt());
        assertEquals(34180000, report.path("periodNetCost").asLong());
        assertEquals(2, report.path("lowStock").size());
        assertTrue(report.path("topConsumed").size() >= 1);
        assertEquals("PRT-0007", report.path("topConsumed").get(0)
                .path("partCode").asText());
        assertTrue(report.path("costByEquipment").size() >= 3);
        assertTrue(report.path("costByLocation").size() >= 2);
        assertTrue(report.path("valueByCategory").size() >= 4);

        byte[] excel = mockMvc.perform(get("/api/inventory/report.xlsx")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(excel))) {
            assertEquals(7, workbook.getNumberOfSheets());
            assertEquals("خلاصه", workbook.getSheetAt(0).getSheetName());
            assertEquals("موجودی قطعات",
                    workbook.getSheetAt(1).getSheetName());
            assertEquals("زیر حداقل موجودی",
                    workbook.getSheetAt(2).getSheetName());
            assertEquals("مصرف دوره", workbook.getSheetAt(3).getSheetName());
            assertEquals("هزینه هر دستگاه",
                    workbook.getSheetAt(4).getSheetName());
            assertEquals("هزینه هر بخش",
                    workbook.getSheetAt(5).getSheetName());
            assertEquals("سفارش‌های باز",
                    workbook.getSheetAt(6).getSheetName());
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                assertTrue(workbook.getSheetAt(i).isRightToLeft(),
                        "شیت " + i + " باید راست‌چین باشد");
            }
        }
    }

    @Test
    void equipmentAndWorkOrderPanelsData() throws Exception {
        String supervisor = login("ali.rezaei");

        // پرونده اتوکلاو: المنت و واشر مرتبط و هزینه هر دو مصرف.
        JsonNode autoclave = getJson(supervisor,
                "/api/inventory/equipment/10/parts");
        assertEquals(2, autoclave.path("relatedParts").size());
        assertEquals(14300000, autoclave.path("totalCost").asLong());
        assertEquals(2, autoclave.path("consumptions").size());

        // دستور کار ونتیلاتور سوم: فیلتر هوا و لوله مدار با یک برگشت.
        JsonNode wo13 = getJson(supervisor,
                "/api/inventory/work-orders/13/parts");
        assertEquals(2, wo13.path("items").size());
        assertEquals(5680000, wo13.path("totalCost").asLong());
    }

    @Test
    void technicianCannotManageInventory() throws Exception {
        String technician = login("mohammad.karimi");
        mockMvc.perform(post("/api/inventory/parts")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"قطعه تست\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/inventory/orders")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partId\":1,\"supplierName\":\"پارس\","
                                + "\"qty\":1}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/inventory/parts/1/purchase")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qty\":1}"))
                .andExpect(status().isForbidden());
        // ولی فهرست قطعات را برای انتخاب هنگام مصرف می‌بیند.
        assertEquals(10, getJson(technician, "/api/inventory/parts").size());
    }

    @Test
    void raisingMinStockAboveCurrentSendsAlert() throws Exception {
        String supervisor = login("ali.rezaei");
        // کابل ECG موجودی ۴ دارد؛ حداقل را ۵ می‌کنیم تا زیر حداقل شود.
        JsonNode updated = putJson(supervisor, "/api/inventory/parts/4",
                "{\"code\":\"PRT-0004\",\"name\":\"کابل بیمار ECG\","
                        + "\"category\":\"سنسور و کابل\",\"unit\":\"عدد\","
                        + "\"minStock\":5,\"warehouseResponsibleId\":6,"
                        + "\"equipmentIds\":[13]}");
        assertEquals("LOW", updated.path("part").path("stockState").asText());
        assertTrue(updated.path("noticeLogs").size() >= 4);
        assertTrue(updated.path("noticeLogs").get(0).path("triggerKey")
                .asText().startsWith("LOW-EDIT-"));
    }
}
