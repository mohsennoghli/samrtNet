package ir.negahdar.salamat.modules.planned;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * چک‌لیست PM تصویری مرحله‌ای (گام ۷). داده نمونه: سه قالب کامل ونتیلاتور
 * (مدل Hamilton C1)، مانیتور و پمپ انفوزیون؛ سابقه اجرای ونتیلاتور بدون
 * ایراد و مانیتور با مرحله SpO2 خارج از محدوده و دستور کار اصلاحی
 * WO-0010؛ دستور کار PM پمپ WO-0009 ارجاع‌شده به محمد کریمی آماده اجراست.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PmChecklistTest {

    /** PNG یک‌پیکسلی واقعی برای آپلود عکس راهنما/نتیجه. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII=");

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

    private JsonNode startPumpChecklist(String technician) throws Exception {
        String body = mockMvc.perform(post("/api/pm-checklists/executions")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":3,\"equipmentId\":14,\"workOrderId\":9}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.equipmentName").value("پمپ انفوزیون ICU"))
                .andExpect(jsonPath("$.workOrderNo").value("WO-0009"))
                .andExpect(jsonPath("$.totalSteps").value(6))
                .andExpect(jsonPath("$.steps[1].resultType").value("MEASUREMENT"))
                .andExpect(jsonPath("$.steps[1].unit").value("ml/h"))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    @Test
    void seededTemplatesMatchCategoryAndModel() throws Exception {
        String technician = login("mohammad.karimi");
        mockMvc.perform(get("/api/pm-checklists/templates")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[*].name", hasItem("چک‌لیست PM پمپ انفوزیون")))
                .andExpect(jsonPath("$[?(@.id==1)].steps.length()").value(hasItem(6)))
                .andExpect(jsonPath("$[?(@.id==1)].model").value(hasItem("Hamilton C1")));

        // ونتیلاتور Hamilton C1 قالب مدل خاص خودش را می‌گیرد.
        mockMvc.perform(get("/api/pm-checklists/templates/for-equipment/1")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(1)));
        // ونتیلاتور Hamilton C6 قالب مدل C1 را نمی‌گیرد.
        String body = mockMvc.perform(get("/api/pm-checklists/templates/for-equipment/6")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains("\"id\":1"), body);
        // پمپ قالب دسته خودش را می‌گیرد.
        mockMvc.perform(get("/api/pm-checklists/templates/for-equipment/14")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(3)));
    }

    @Test
    void seededHistoryIsInEquipmentRecord() throws Exception {
        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/pm-checklists/executions/by-equipment/2")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("COMPLETED_WITH_ISSUES"))
                .andExpect(jsonPath("$[0].performedByName").value("محمد کریمی"))
                .andExpect(jsonPath("$[0].issueCount").value(1))
                .andExpect(jsonPath("$[0].steps[1].outcome").value("OUT_OF_RANGE"))
                .andExpect(jsonPath("$[0].steps[1].warning").value(true))
                .andExpect(jsonPath("$[0].steps[1].correctiveWorkOrderNo")
                        .value("WO-0010"));
        mockMvc.perform(get("/api/pm-checklists/executions/by-equipment/1")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].performedByName").value("سارا احمدی"))
                .andExpect(jsonPath("$[0].recordedCount").value(6));
    }

    @Test
    void onlySupervisorManagesTemplatesAndValidationIsPersian() throws Exception {
        String technician = login("mohammad.karimi");
        String template = "{\"name\":\"قالب تست\",\"categoryId\":3,\"steps\":["
                + "{\"title\":\"مرحله یک\",\"resultType\":\"PASS_FAIL\"}]}";
        mockMvc.perform(post("/api/pm-checklists/templates")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON).content(template))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("سرپرست نت")));

        String supervisor = login("ali.rezaei");
        // اندازه‌گیری بدون واحد رد می‌شود.
        mockMvc.perform(post("/api/pm-checklists/templates")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"قالب تست\",\"categoryId\":3,\"steps\":["
                                + "{\"title\":\"اندازه‌گیری\",\"resultType\":\"MEASUREMENT\","
                                + "\"minValue\":1,\"maxValue\":2}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("واحد اندازه‌گیری")));
        // حداقل بیشتر از حداکثر رد می‌شود.
        mockMvc.perform(post("/api/pm-checklists/templates")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"قالب تست\",\"categoryId\":3,\"steps\":["
                                + "{\"title\":\"اندازه‌گیری\",\"resultType\":\"MEASUREMENT\","
                                + "\"unit\":\"ml\",\"minValue\":10,\"maxValue\":2}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("حداقل")));
        // قالب سالم ساخته می‌شود.
        mockMvc.perform(post("/api/pm-checklists/templates")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON).content(template))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("قالب تست"))
                .andExpect(jsonPath("$.canManage").value(true));
    }

    @Test
    void fullPumpExecutionWithWarningCorrectivePhotoAndCompletion() throws Exception {
        String technician = login("mohammad.karimi");
        JsonNode execution = startPumpChecklist(technician);
        long executionId = execution.path("id").asLong();
        long step1 = execution.path("steps").get(0).path("id").asLong();
        long step2 = execution.path("steps").get(1).path("id").asLong();
        long step3 = execution.path("steps").get(2).path("id").asLong();
        long step4 = execution.path("steps").get(3).path("id").asLong();
        long step5 = execution.path("steps").get(4).path("id").asLong();
        long step6 = execution.path("steps").get(5).path("id").asLong();

        // شروع دوباره همان اجرای در جریان را برمی‌گرداند، تکراری نمی‌سازد.
        JsonNode resumed = startPumpChecklist(technician);
        assertEquals(executionId, resumed.path("id").asLong());

        // دستور کار PM با شروع چک‌لیست «در حال انجام» شده است.
        mockMvc.perform(get("/api/work-orders/9")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // تکنسین دیگر نمی‌تواند نتیجه مرحله این اجرا را ثبت کند.
        String otherTechnician = login("sara.ahmadi");
        mockMvc.perform(put("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step1)
                        .header("Authorization", "Bearer " + otherTechnician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passed\":true}"))
                .andExpect(status().isForbidden());

        // مرحله ۱ انجام شد.
        mockMvc.perform(put("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step1)
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[0].outcome").value("PASSED"));

        // مرحله ۲ اندازه‌گیری خارج از محدوده: هشدار + اعلان سرپرست.
        mockMvc.perform(put("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step2)
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"measuredValue\":30,\"note\":\"نرخ بالاتر از تنظیم است\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[1].outcome").value("OUT_OF_RANGE"))
                .andExpect(jsonPath("$.steps[1].warning").value(true))
                .andExpect(jsonPath("$.issueCount").value(1));
        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/my-notifications")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", hasItem("هشدار چک‌لیست PM")));

        // دستور کار اصلاحی از همان مرحله ساخته می‌شود و دومی ساخته نمی‌شود.
        String correctiveBody = mockMvc.perform(post(
                        "/api/pm-checklists/executions/" + executionId + "/steps/"
                                + step2 + "/corrective-work-order")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[1].correctiveWorkOrderNo",
                        containsString("WO-")))
                .andReturn().getResponse().getContentAsString();
        long correctiveId = mapper.readTree(correctiveBody)
                .path("steps").get(1).path("correctiveWorkOrderId").asLong();
        mockMvc.perform(get("/api/work-orders/" + correctiveId)
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("REPAIR"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.equipmentId").value(14));
        mockMvc.perform(post("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step2 + "/corrective-work-order")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isConflict());

        // تمام‌کردن با مرحله ثبت‌نشده ممکن نیست.
        mockMvc.perform(post("/api/pm-checklists/executions/" + executionId + "/complete")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("هنوز ثبت نشده")));

        // بقیه مرحله‌ها: انجام شد، انجام شد، اندازه‌گیری داخل محدوده، متن.
        record(technician, executionId, step3, "{\"passed\":true}");
        record(technician, executionId, step4, "{\"passed\":true}");
        mockMvc.perform(put("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step5)
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"measuredValue\":420}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[4].outcome").value("IN_RANGE"));
        record(technician, executionId, step6,
                "{\"textValue\":\"باتری ۹۰٪؛ حدود ۴ ساعت پشتیبانی\"}");

        // عکس مرحله ۱ الزامی است؛ بدون عکس تمام نمی‌شود.
        mockMvc.perform(post("/api/pm-checklists/executions/" + executionId + "/complete")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("عکس نتیجه")));

        // عکس نتیجه مرحله ۱ آپلود می‌شود.
        mockMvc.perform(multipart("/api/attachments")
                        .file(new MockMultipartFile("file", "pump.png", "image/png", PNG))
                        .param("ownerType", "PM_EXECUTION_STEP")
                        .param("ownerId", String.valueOf(step1))
                        .param("docType", "PM_RESULT_PHOTO")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.docType").value("PM_RESULT_PHOTO"));

        // حالا با ایراد تمام می‌شود و سابقه در پرونده دستگاه می‌نشیند.
        mockMvc.perform(post("/api/pm-checklists/executions/" + executionId + "/complete")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"نرخ تزریق تنظیم نشد؛ اصلاحی ساخته شد\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED_WITH_ISSUES"))
                .andExpect(jsonPath("$.recordedCount").value(6))
                .andExpect(jsonPath("$.steps[0].photoIds.length()").value(1))
                .andExpect(jsonPath("$.completedAt").exists());
        mockMvc.perform(get("/api/pm-checklists/executions/by-equipment/14")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].performedByName").value("محمد کریمی"))
                .andExpect(jsonPath("$[0].workOrderNo").value("WO-0009"));

        // بعد از تمام‌شدن نتیجه عوض نمی‌شود.
        mockMvc.perform(put("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step1)
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passed\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void failedStepWarnsAndGuidePhotoNeedsSupervisor() throws Exception {
        String technician = login("sara.ahmadi");
        // اجرای مستقل چک‌لیست مانیتور روی مانیتور CCU (دستگاه ۷)
        String body = mockMvc.perform(post("/api/pm-checklists/executions")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":2,\"equipmentId\":7}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode execution = mapper.readTree(body);
        long executionId = execution.path("id").asLong();
        long step1 = execution.path("steps").get(0).path("id").asLong();
        long templateStep1 = execution.path("steps").get(0)
                .path("templateStepId").asLong();

        // مرحله انجام‌نشده هشدار می‌دهد و دستور کار اصلاحی می‌گیرد.
        mockMvc.perform(put("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step1)
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passed\":false,\"note\":\"کابل بیمار قطعی دارد\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[0].outcome").value("FAILED"))
                .andExpect(jsonPath("$.steps[0].warning").value(true));
        mockMvc.perform(post("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + step1 + "/corrective-work-order")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steps[0].correctiveWorkOrderNo",
                        containsString("WO-")));

        // عکس راهنما را تکنسین نمی‌گذارد، سرپرست می‌گذارد.
        mockMvc.perform(multipart("/api/attachments")
                        .file(new MockMultipartFile("file", "guide.png", "image/png", PNG))
                        .param("ownerType", "PM_TEMPLATE_STEP")
                        .param("ownerId", String.valueOf(templateStep1))
                        .param("docType", "PM_GUIDE_PHOTO")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isForbidden());
        String supervisor = login("ali.rezaei");
        mockMvc.perform(multipart("/api/attachments")
                        .file(new MockMultipartFile("file", "guide.png", "image/png", PNG))
                        .param("ownerType", "PM_TEMPLATE_STEP")
                        .param("ownerId", String.valueOf(templateStep1))
                        .param("docType", "PM_GUIDE_PHOTO")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isCreated());
        // عکس راهنما در اجرای در جریان هم دیده می‌شود.
        String refreshed = mockMvc.perform(get("/api/pm-checklists/executions/"
                        + executionId)
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(mapper.readTree(refreshed).path("steps").get(0)
                .path("guidePhotoIds").size() >= 1, refreshed);
    }

    @Test
    void requesterCannotExecuteAndMismatchedTemplateIsRejected() throws Exception {
        String requester = login("maryam.hosseini");
        mockMvc.perform(post("/api/pm-checklists/executions")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":3,\"equipmentId\":14,\"workOrderId\":9}"))
                .andExpect(status().isForbidden());

        String technician = login("mohammad.karimi");
        // قالب پمپ روی مانیتور اجرا نمی‌شود.
        mockMvc.perform(post("/api/pm-checklists/executions")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":3,\"equipmentId\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("دسته/مدل")));
        // دستور کار تعمیری چک‌لیست PM نمی‌گیرد.
        mockMvc.perform(post("/api/pm-checklists/executions")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":2,\"equipmentId\":2,\"workOrderId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("سرویس دوره‌ای")));
    }

    private void record(String token, long executionId, long stepId, String json)
            throws Exception {
        mockMvc.perform(put("/api/pm-checklists/executions/" + executionId
                        + "/steps/" + stepId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());
    }
}
