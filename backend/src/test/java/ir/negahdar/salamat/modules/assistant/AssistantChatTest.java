package ir.negahdar.salamat.modules.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ir.negahdar.salamat.modules.assistant.service.AssistantService;
import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.unplanned.service.RepairRequestService;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * فرمان‌های متنی چت دستیار روی داده نمونه H2؛ در تست‌ها ai-service
 * پایتون خاموش است (application-test.yml) تا مفسر fallback جاوا سنجیده شود.
 * تفسیر پایتون جداگانه در ai-service/tests/test_command_parser.py تست می‌شود.
 */
@SpringBootTest
@ActiveProfiles("test")
class AssistantChatTest {

    private static final Long ADMIN_ID = 5L;

    @Autowired
    private AssistantService assistantService;

    @Autowired
    private WorkOrderService workOrderService;

    @Autowired
    private RepairRequestService repairRequestService;

    @Test
    void createWorkOrderWithHokmKarPhrase() {
        int before = workOrderService.list(null, null).size();

        AssistantDtos.ChatResponse response =
                assistantService.chat(ADMIN_ID, "برای چیلر مرکزی حکم کار بزن");

        assertTrue(response.reply().contains("صادر شد"), response.reply());
        assertEquals(1, response.actions().size());
        assertEquals("work-order", response.actions().get(0).type());
        assertEquals(before + 1, workOrderService.list(null, null).size());
    }

    @Test
    void wordOrderDoesNotMatter() {
        // جابه‌جایی کلمات در مفسر بدون LLM هم باید کار کند.
        for (String sentence : new String[]{
                "حکم کار برای چیلر مرکزی بزن",
                "چیلر مرکزی رو حکم کار بزن براش",
                "بزن یه دستور کار واسه چیلر مرکزی"}) {
            AssistantDtos.ChatResponse response = assistantService.chat(ADMIN_ID, sentence);
            assertTrue(response.reply().contains("صادر شد"),
                    sentence + " -> " + response.reply());
        }
    }

    @Test
    void createRepairRequestWithoutAutoConvert() {
        int requestsBefore = repairRequestService.listAll().size();
        int ordersBefore = workOrderService.list(null, null).size();

        AssistantDtos.ChatResponse response = assistantService.chat(
                ADMIN_ID, "برای آمبولانس درخواست تعمیر ثبت کن، چراغ هشدار روشن نمی‌شود");

        assertTrue(response.reply().contains("ثبت شد"), response.reply());
        assertTrue(response.reply().contains("هنوز به دستور کار تبدیل نشده"), response.reply());
        assertEquals("repair-request", response.actions().get(0).type());
        assertEquals(requestsBefore + 1, repairRequestService.listAll().size());
        assertEquals(ordersBefore, workOrderService.list(null, null).size());
    }

    @Test
    void updateWorkOrderStatusAndRejectInvalidTransition() {
        // WO-0006 در داده نمونه «ارجاع‌شده» است؛ شروع آن مجاز است ولی
        // گام ۱۸ اول پیش‌نمایش می‌دهد و تا تأیید اجرا نمی‌شود.
        AssistantDtos.ChatResponse preview =
                assistantService.chat(ADMIN_ID, "دستور کار WO-0006 رو شروع کن");
        assertTrue(preview.reply().contains("پیش‌نمایش"), preview.reply());
        assertEquals("ASSIGNED", workOrderService.getById(6L).status());
        AssistantDtos.ChatResponse started =
                assistantService.chat(ADMIN_ID, "تایید کن");
        assertTrue(started.reply().contains("در حال انجام"), started.reply());
        assertEquals("IN_PROGRESS", workOrderService.getById(6L).status());

        AssistantDtos.ChatResponse donePreview = assistantService.chat(
                ADMIN_ID, "WO-0006 رو با ۲ ساعت انجام‌شده کن");
        assertTrue(donePreview.reply().contains("پیش‌نمایش"), donePreview.reply());
        AssistantDtos.ChatResponse done =
                assistantService.chat(ADMIN_ID, "تایید کن");
        assertTrue(done.reply().contains("انجام‌شده"), done.reply());
        assertEquals("DONE", workOrderService.getById(6L).status());
        assertEquals(0, workOrderService.getById(6L).laborHours()
                .compareTo(new java.math.BigDecimal("2")));

        // WO-0007 «جدید» است؛ شروع مستقیم بدون ارجاع مجاز نیست و نباید اجرا شود.
        AssistantDtos.ChatResponse invalid =
                assistantService.chat(ADMIN_ID, "دستور کار WO-0007 رو شروع کن");
        assertTrue(invalid.reply().contains("نمی‌شود"), invalid.reply());
        assertEquals("NEW", workOrderService.getById(7L).status());
    }

    @Test
    void ambiguousEquipmentIsNotExecuted() {
        int before = workOrderService.list(null, null).size();

        AssistantDtos.ChatResponse response =
                assistantService.chat(ADMIN_ID, "برای ونتیلاتور حکم کار بزن");

        assertTrue(response.reply().contains("چند دستگاه"), response.reply());
        assertTrue(response.reply().contains("اجرا نکردم"), response.reply());
        assertEquals(before, workOrderService.list(null, null).size());
    }

    @Test
    void unknownEquipmentAndDeleteAreNotExecuted() {
        AssistantDtos.ChatResponse notFound =
                assistantService.chat(ADMIN_ID, "برای دستگاه ناموجود حکم کار بزن");
        assertTrue(notFound.reply().contains("پیدا نکردم"), notFound.reply());

        AssistantDtos.ChatResponse delete =
                assistantService.chat(ADMIN_ID, "چیلر مرکزی رو حذف کن");
        assertTrue(delete.reply().contains("حذف را از چت انجام نمی‌دهم"), delete.reply());
    }

    @Test
    void listCommands() {
        AssistantDtos.ChatResponse equipment =
                assistantService.chat(ADMIN_ID, "لیست تجهیزات رو بگو");
        assertTrue(equipment.reply().contains("تجهیز داریم"), equipment.reply());
        assertFalse(equipment.actions().isEmpty());

        AssistantDtos.ChatResponse requests =
                assistantService.chat(ADMIN_ID, "درخواست‌های تعمیر رو نشون بده");
        assertTrue(requests.reply().contains("درخواست تعمیر داریم"), requests.reply());

        AssistantDtos.ChatResponse upcoming =
                assistantService.chat(ADMIN_ID, "سرویس‌های نزدیک رو نشون بده");
        assertTrue(upcoming.reply().contains("سرویس"), upcoming.reply());
    }
}
