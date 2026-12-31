package ir.negahdar.salamat.modules.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.assistant.service.AssistantService;
import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.equipment.service.EquipmentService;
import ir.negahdar.salamat.modules.identity.service.UserService;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.unplanned.service.RepairRequestService;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * گام ۱۸: اقدام‌های مهم دستیار چتی روی داده نمونه H2 با مفسر fallback
 * جاوا (پایتون در تست خاموش است): پیش‌نمایش و تأیید قبل از اجرا،
 * فرمان چندمرحله‌ای، ابهام، نبود مجوز، ارجاع «همون رو»، اعلان داخل
 * برنامه و سابقه تغییر. تفسیر پایتون جدا در
 * ai-service/tests/test_command_parser.py تست می‌شود.
 *
 * کاربران نمونه: ۱ سرپرست نت، ۲ محمد کریمی تکنسین، ۴ درخواست‌کننده،
 * ۵ مدیر سیستم، ۷ زهرا کریمی درخواست‌کننده.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AssistantImportantActionsTest {

    private static final Long SUPERVISOR_ID = 1L;
    private static final Long TECHNICIAN_ID = 2L;
    private static final Long REQUESTER_ID = 4L;
    private static final Long ADMIN_ID = 5L;

    @Autowired
    private AssistantService assistantService;
    @Autowired
    private EquipmentService equipmentService;
    @Autowired
    private UserService userService;
    @Autowired
    private WorkOrderService workOrderService;
    @Autowired
    private RepairRequestService repairRequestService;
    @Autowired
    private InAppNotificationService notificationService;
    @Autowired
    private MockMvc mockMvc;

    private AssistantDtos.ChatResponse chat(Long userId, String message) {
        return assistantService.chat(userId, message);
    }

    private AssistantDtos.ChatResponse confirm(Long userId) {
        return chat(userId, "تایید کن");
    }

    @Test
    void createEquipmentPreviewConfirmAndReferenceEdit() {
        int before = equipmentService.listAll().size();
        AssistantDtos.ChatResponse preview = chat(SUPERVISOR_ID,
                "دستگاه جدید بساز: نام مانیتور تست گام هجده، دسته مانیتورینگ، "
                        + "محل ICU، سازنده Philips، مدل MX500، سریال SN-STEP18-1");
        assertTrue(preview.reply().contains("پیش‌نمایش ساخت دستگاه"), preview.reply());
        assertEquals(before, equipmentService.listAll().size(),
                "قبل از تأیید نباید دستگاه ساخته شود");

        AssistantDtos.ChatResponse created = confirm(SUPERVISOR_ID);
        assertTrue(created.reply().contains("ثبت شد"), created.reply());
        assertEquals(before + 1, equipmentService.listAll().size());
        var equipment = equipmentService.search("مانیتور تست گام هجده").get(0);
        assertNotNull(equipment.code());
        assertEquals("ICU", equipment.locationName());
        assertEquals("Philips", equipment.manufacturerName());
        assertEquals("SN-STEP18-1", equipment.serialNo());

        // ارجاع «همون رو» به دستگاه تازه‌ساخته و ویرایش محل با پیش‌نمایش.
        AssistantDtos.ChatResponse editPreview =
                chat(SUPERVISOR_ID, "محل همون رو CCU کن");
        assertTrue(editPreview.reply().contains("پیش‌نمایش ویرایش دستگاه"),
                editPreview.reply());
        assertEquals("ICU", equipmentService.getById(equipment.id()).locationName());
        AssistantDtos.ChatResponse edited = confirm(SUPERVISOR_ID);
        assertTrue(edited.reply().contains("CCU"), edited.reply());
        assertEquals("CCU", equipmentService.getById(equipment.id()).locationName());

        assertTrue(assistantService.history(SUPERVISOR_ID).stream()
                .anyMatch(h -> h.summary().contains("مانیتور تست گام هجده")));
    }

    @Test
    void multiStepDraftAsksMissingFieldsAndCancelKeepsNothing() {
        int before = equipmentService.listAll().size();
        AssistantDtos.ChatResponse ask = chat(SUPERVISOR_ID, "دستگاه جدید بساز");
        assertTrue(ask.reply().contains("لازم دارم"), ask.reply());

        AssistantDtos.ChatResponse preview = chat(SUPERVISOR_ID,
                "نام پمپ تست چندمرحله‌ای، دسته مانیتورینگ، محل اورژانس");
        assertTrue(preview.reply().contains("پیش‌نمایش ساخت دستگاه"), preview.reply());

        AssistantDtos.ChatResponse cancelled = chat(SUPERVISOR_ID, "لغو کن");
        assertTrue(cancelled.reply().contains("لغو شد"), cancelled.reply());
        assertEquals(before, equipmentService.listAll().size());

        AssistantDtos.ChatResponse confirmAfterCancel = confirm(SUPERVISOR_ID);
        assertTrue(confirmAfterCancel.reply().contains("منتظر تأیید نیست"),
                confirmAfterCancel.reply());
    }

    @Test
    void ambiguousEquipmentAndPersonAreAskedNotGuessed() {
        // چند ونتیلاتور هست؛ ویرایش محل باید بپرسد کدام‌یکی.
        AssistantDtos.ChatResponse ask =
                chat(SUPERVISOR_ID, "محل ونتیلاتور رو CCU کن");
        assertTrue(ask.reply().contains("چند دستگاه"), ask.reply());
        assertTrue(ask.reply().contains("اجرا نکردم"), ask.reply());
        AssistantDtos.ChatResponse preview = chat(SUPERVISOR_ID, "MED-0001");
        assertTrue(preview.reply().contains("پیش‌نمایش ویرایش دستگاه"),
                preview.reply());
        chat(SUPERVISOR_ID, "لغو کن");

        // «کریمی» هم محمد کریمی تکنسین است هم زهرا کریمی؛ تخصیص می‌پرسد.
        WorkOrderDtos.Response wo = createWorkOrderViaChat();
        AssistantDtos.ChatResponse personAsk = chat(SUPERVISOR_ID,
                "دستور کار " + wo.woNo() + " رو به کریمی تخصیص بده");
        assertTrue(personAsk.reply().contains("چند کاربر"), personAsk.reply());
        AssistantDtos.ChatResponse assignPreview =
                chat(SUPERVISOR_ID, "محمد کریمی");
        assertTrue(assignPreview.reply().contains("پیش‌نمایش تخصیص"),
                assignPreview.reply());
        chat(SUPERVISOR_ID, "لغو کن");
        assertEquals(null, workOrderService.getById(wo.id()).assignedToId());
    }

    @Test
    void assignWorkOrderNotifiesTechnicianAndReferenceStartsIt() {
        WorkOrderDtos.Response wo = createWorkOrderViaChat();
        long unreadBefore = notificationService.listMine(TECHNICIAN_ID).unreadCount();

        AssistantDtos.ChatResponse preview = chat(SUPERVISOR_ID,
                "دستور کار " + wo.woNo() + " رو به محمد کریمی تخصیص بده");
        assertTrue(preview.reply().contains("پیش‌نمایش تخصیص"), preview.reply());
        assertEquals(null, workOrderService.getById(wo.id()).assignedToId());

        AssistantDtos.ChatResponse assigned = confirm(SUPERVISOR_ID);
        assertTrue(assigned.reply().contains("تخصیص داده شد"), assigned.reply());
        WorkOrderDtos.Response updated = workOrderService.getById(wo.id());
        assertEquals(TECHNICIAN_ID, updated.assignedToId());
        assertEquals("ASSIGNED", updated.status());
        assertTrue(notificationService.listMine(TECHNICIAN_ID).unreadCount()
                > unreadBefore, "اعلان داخل برنامه باید به تکنسین برسد");

        // «همون رو» به همان دستور کار برمی‌گردد.
        AssistantDtos.ChatResponse startPreview =
                chat(SUPERVISOR_ID, "همون رو شروع کن");
        assertTrue(startPreview.reply().contains("پیش‌نمایش"), startPreview.reply());
        confirm(SUPERVISOR_ID);
        assertEquals("IN_PROGRESS", workOrderService.getById(wo.id()).status());
    }

    @Test
    void convertAndRejectRequestByNumber() {
        RepairRequestDtos.Response request = repairRequestService.create(
                new RepairRequestDtos.Create(4L, REQUESTER_ID, SUPERVISOR_ID,
                        null, null, null, "DEGRADED", "خرابی تست تبدیل گام هجده"));
        AssistantDtos.ChatResponse preview = chat(SUPERVISOR_ID,
                "درخواست " + request.requestNo()
                        + " رو با اولویت فوری به دستور کار تبدیل کن و به محمد کریمی ارجاع بده");
        assertTrue(preview.reply().contains("پیش‌نمایش تبدیل"), preview.reply());
        assertEquals("NEW", repairRequestService.getById(request.id()).status());

        AssistantDtos.ChatResponse converted = confirm(SUPERVISOR_ID);
        assertTrue(converted.reply().contains("تبدیل شد"), converted.reply());
        assertEquals("CONVERTED", repairRequestService.getById(request.id()).status());
        WorkOrderDtos.Response wo = workOrderService.list(4L, null).stream()
                .filter(w -> request.id().equals(w.requestId()))
                .findFirst().orElseThrow();
        assertEquals("URGENT", wo.priority());
        assertEquals(TECHNICIAN_ID, wo.assignedToId());
        assertEquals("ASSIGNED", wo.status());

        // رد بدون دلیل: اول دلیل پرسیده می‌شود، بعد پیش‌نمایش و تأیید.
        RepairRequestDtos.Response second = repairRequestService.create(
                new RepairRequestDtos.Create(4L, REQUESTER_ID, SUPERVISOR_ID,
                        null, null, null, "TOLERABLE", "درخواست تست رد گام هجده"));
        AssistantDtos.ChatResponse askReason = chat(SUPERVISOR_ID,
                "درخواست " + second.requestNo() + " رو رد کن");
        assertTrue(askReason.reply().contains("دلیل رد"), askReason.reply());
        AssistantDtos.ChatResponse rejectPreview =
                chat(SUPERVISOR_ID, "تکراری است");
        assertTrue(rejectPreview.reply().contains("پیش‌نمایش رد"), rejectPreview.reply());
        confirm(SUPERVISOR_ID);
        RepairRequestDtos.Response rejected =
                repairRequestService.getById(second.id());
        assertEquals("REJECTED", rejected.status());
        assertEquals("تکراری است", rejected.rejectionReason());
    }

    @Test
    void editWorkOrderAndRequestFieldsWithHistory() {
        WorkOrderDtos.Response wo = createWorkOrderViaChat();
        AssistantDtos.ChatResponse preview = chat(SUPERVISOR_ID,
                "اولویت دستور کار " + wo.woNo() + " رو بالا کن");
        assertTrue(preview.reply().contains("پیش‌نمایش ویرایش دستور کار"),
                preview.reply());
        assertEquals("MEDIUM", workOrderService.getById(wo.id()).priority());
        confirm(SUPERVISOR_ID);
        assertEquals("HIGH", workOrderService.getById(wo.id()).priority());

        RepairRequestDtos.Response request = repairRequestService.create(
                new RepairRequestDtos.Create(4L, REQUESTER_ID, SUPERVISOR_ID,
                        null, null, null, "TOLERABLE", "درخواست تست ویرایش شدت"));
        chat(SUPERVISOR_ID,
                "شدت درخواست " + request.requestNo() + " رو بحرانی کن");
        confirm(SUPERVISOR_ID);
        assertEquals("FULL_STOP",
                repairRequestService.getById(request.id()).severity());

        chat(SUPERVISOR_ID,
                "شرح درخواست " + request.requestNo() + " رو به آلارم کاذب تغییر بده");
        confirm(SUPERVISOR_ID);
        assertEquals("آلارم کاذب",
                repairRequestService.getById(request.id()).description());

        assertTrue(assistantService.history(SUPERVISOR_ID).stream()
                .anyMatch(h -> "اولویت".equals(h.fieldName())
                        && "متوسط".equals(h.oldValue())
                        && "بالا".equals(h.newValue())));
    }

    @Test
    void createUserByAdminWithForcedPasswordChange() throws Exception {
        AssistantDtos.ChatResponse preview = chat(ADMIN_ID,
                "کاربر جدید بساز: نام رضا احمدی تست، نام کاربری reza.step18، "
                        + "نقش تکنسین، بخش ICU، تلفن 09123456780، "
                        + "ایمیل reza.step18@example.ir");
        assertTrue(preview.reply().contains("پیش‌نمایش ساخت کاربر"), preview.reply());
        assertTrue(userService.findByUsername("reza.step18").isEmpty());

        AssistantDtos.ChatResponse created = confirm(ADMIN_ID);
        assertTrue(created.reply().contains("ساخته شد"), created.reply());
        assertFalse(created.reply().contains("رمز اولیه امن ساخته شد ولی")
                        && created.reply().matches("(?s).*[A-Za-z0-9_-]{24,}.*"),
                "رمز نباید در چت دیده شود: " + created.reply());
        UserDtos.Response user = userService.listAll().stream()
                .filter(u -> "reza.step18".equals(u.username()))
                .findFirst().orElseThrow();
        assertEquals("ICU", user.department());
        assertEquals("تکنسین", user.roleName());
        assertTrue(user.mustChangePassword());

        // مدیر رمز موقت می‌گذارد؛ ورود اول فقط تغییر رمز را اجازه می‌دهد.
        userService.resetPassword(user.id(), "temp-pass-18");
        String loginBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"reza.step18\","
                                + "\"password\":\"temp-pass-18\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andReturn().getResponse().getContentAsString();
        String token = new ObjectMapper().readTree(loginBody).path("token").asText();
        mockMvc.perform(get("/api/equipment")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/auth/change-password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"temp-pass-18\","
                                + "\"newPassword\":\"my-new-pass-18\"}"))
                .andExpect(status().isOk());
        String secondLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"reza.step18\","
                                + "\"password\":\"my-new-pass-18\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn().getResponse().getContentAsString();
        String secondToken =
                new ObjectMapper().readTree(secondLogin).path("token").asText();
        mockMvc.perform(get("/api/equipment")
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isOk());
    }

    @Test
    void permissionsAndPasswordInChatAreRefused() {
        // سرپرست نت کاربر نمی‌سازد؛ فقط مدیر سیستم.
        AssistantDtos.ChatResponse deniedUser = chat(SUPERVISOR_ID,
                "کاربر جدید بساز: نام کاربر غیرمجاز، نام کاربری denied18، "
                        + "نقش تکنسین، تلفن 09123456781");
        assertTrue(deniedUser.reply().contains("مجوز ساخت کاربر نداری"),
                deniedUser.reply());
        assertTrue(userService.findByUsername("denied18").isEmpty());

        // ساخت مدیر سیستم از چت ممنوع است.
        AssistantDtos.ChatResponse deniedAdmin = chat(ADMIN_ID,
                "کاربر جدید بساز: نام مدیر تازه، نام کاربری admin18، "
                        + "نقش مدیر سیستم، تلفن 09123456782");
        assertTrue(deniedAdmin.reply().contains("مدیر سیستم"), deniedAdmin.reply());
        assertTrue(userService.findByUsername("admin18").isEmpty());

        // درخواست‌کننده دستگاه نمی‌سازد و تکنسین تخصیص نمی‌دهد.
        AssistantDtos.ChatResponse deniedEquipment = chat(REQUESTER_ID,
                "دستگاه جدید بساز: نام دستگاه غیرمجاز، دسته مانیتورینگ، محل ICU");
        assertTrue(deniedEquipment.reply().contains("مجوز ساخت دستگاه نداری"),
                deniedEquipment.reply());
        WorkOrderDtos.Response wo = createWorkOrderViaChat();
        AssistantDtos.ChatResponse deniedAssign = chat(TECHNICIAN_ID,
                "دستور کار " + wo.woNo() + " رو به سارا احمدی تخصیص بده");
        assertTrue(deniedAssign.reply().contains("مجوز تخصیص"), deniedAssign.reply());
        assertEquals(null, workOrderService.getById(wo.id()).assignedToId());

        // رمز در چت گرفته نمی‌شود.
        AssistantDtos.ChatResponse password = chat(ADMIN_ID,
                "کاربر جدید بساز: نام تست رمز، نام کاربری pw18، نقش تکنسین، "
                        + "تلفن 09123456783، رمز عبور secret123");
        assertTrue(password.reply().contains("رمز عبور را در چت نفرست"),
                password.reply());
        assertTrue(userService.findByUsername("pw18").isEmpty());
    }

    private WorkOrderDtos.Response createWorkOrderViaChat() {
        AssistantDtos.ChatResponse response =
                chat(SUPERVISOR_ID, "برای چیلر مرکزی حکم کار بزن");
        assertTrue(response.reply().contains("صادر شد"), response.reply());
        Long woId = response.actions().get(0).workOrderId();
        return workOrderService.getById(woId);
    }
}
