package ir.negahdar.salamat.modules.unplanned;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * دستور کار موبایل آفلاین (گام ۵): «کارهای من» تکنسین، همگام‌سازی
 * شروع/اتمام ثبت‌شده آفلاین، تکرارناپذیری با clientOpId، تعارض وقتی
 * دستور کار در سرور بسته/انجام شده یا به تکنسین دیگری ارجاع شده است.
 * داده نمونه: محمد کریمی (تکنسین) دستورهای ۱ و ۲ «در حال انجام» و
 * دستور ۵ «انجام شده» دارد؛ دستور ۶ به سارا احمدی ارجاع شده است.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WorkOrderSyncTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readTree(body).path("token").asText();
    }

    @Test
    void mineReturnsOnlyTechniciansOwnWorkOrders() throws Exception {
        String technician = login("mohammad.karimi");
        mockMvc.perform(get("/api/work-orders/mine")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].woNo", hasItem("WO-0001")))
                .andExpect(jsonPath("$[*].woNo", hasItem("WO-0002")))
                .andExpect(jsonPath("$[*].assignedToId", hasItem(2)));
    }

    @Test
    void offlineCompleteAppliesAndRepeatIsAlreadyApplied() throws Exception {
        String technician = login("mohammad.karimi");
        String op = "{\"clientOpId\":\"test-complete-1\",\"workOrderId\":1,"
                + "\"action\":\"COMPLETE\",\"baseStatus\":\"IN_PROGRESS\","
                + "\"laborHours\":2.5,\"completedAt\":\"2026-12-31T10:30:00\","
                + "\"completionNotes\":\"سنسور تعویض و تست شد\"}";
        mockMvc.perform(post("/api/work-orders/sync")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operations\":[" + op + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("APPLIED"))
                .andExpect(jsonPath("$.results[0].serverStatus").value("DONE"))
                .andExpect(jsonPath("$.results[0].workOrder.laborHours").value(2.5))
                .andExpect(jsonPath("$.results[0].workOrder.completionNotes")
                        .value("سنسور تعویض و تست شد"));

        // ارسال دوباره همان عملیات (مثلاً قطع وسط همگام‌سازی) دوباره اعمال نمی‌شود.
        mockMvc.perform(post("/api/work-orders/sync")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operations\":[" + op + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("ALREADY_APPLIED"))
                .andExpect(jsonPath("$.results[0].serverStatus").value("DONE"));
    }

    @Test
    void offlineStartThenCompleteInOneBatch() throws Exception {
        // تست چت دستیار همین دستور را انجام‌شده می‌کند و برنمی‌گرداند؛
        // اینجا در تراکنش تست به «ارجاع شده» برش می‌گردانیم.
        var order6 = workOrderRepository.findById(6L).orElseThrow();
        order6.setStatus(WorkOrderStatus.ASSIGNED);
        order6.setLaborHours(null);
        order6.setCompletedAt(null);
        workOrderRepository.saveAndFlush(order6);
        String technician = login("sara.ahmadi"); // دستور ۶: ارجاع شده به او
        String ops = "{\"clientOpId\":\"test-start-6\",\"workOrderId\":6,\"action\":\"START\"},"
                + "{\"clientOpId\":\"test-complete-6\",\"workOrderId\":6,\"action\":\"COMPLETE\","
                + "\"laborHours\":1,\"completedAt\":\"2026-12-31T11:00:00\","
                + "\"completionNotes\":\"کنترل کیفی انجام شد\"}";
        mockMvc.perform(post("/api/work-orders/sync")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operations\":[" + ops + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("APPLIED"))
                .andExpect(jsonPath("$.results[1].outcome").value("APPLIED"))
                .andExpect(jsonPath("$.results[1].serverStatus").value("DONE"));
    }

    @Test
    void completeOnAlreadyDoneWorkOrderIsConflictAndServerUnchanged() throws Exception {
        String technician = login("mohammad.karimi");
        // دستور ۵ در سرور «انجام شده» است؛ ثبت آفلاین دوم باید تعارض شود.
        String op = "{\"clientOpId\":\"test-conflict-5\",\"workOrderId\":5,"
                + "\"action\":\"COMPLETE\",\"laborHours\":9,"
                + "\"completedAt\":\"2026-12-31T12:00:00\","
                + "\"completionNotes\":\"ثبت آفلاین دوم\"}";
        mockMvc.perform(post("/api/work-orders/sync")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operations\":[" + op + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("CONFLICT"))
                .andExpect(jsonPath("$.results[0].message", containsString("قبلاً")))
                .andExpect(jsonPath("$.results[0].message", containsString("نگه داشته شد")))
                .andExpect(jsonPath("$.results[0].workOrder.laborHours").value(1.5));
    }

    @Test
    void startOnClosedWorkOrderIsConflict() throws Exception {
        String supervisor = login("ali.rezaei");
        // دستور ۴ در داده نمونه «بسته شده» است.
        String op = "{\"clientOpId\":\"test-start-closed\",\"workOrderId\":4,\"action\":\"START\"}";
        mockMvc.perform(post("/api/work-orders/sync")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operations\":[" + op + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("CONFLICT"))
                .andExpect(jsonPath("$.results[0].message", containsString("بسته شده")));
    }

    @Test
    void technicianCannotSyncWorkOrderAssignedToAnother() throws Exception {
        String technician = login("mohammad.karimi");
        // دستور ۶ به سارا احمدی ارجاع شده است.
        String op = "{\"clientOpId\":\"test-other-6\",\"workOrderId\":6,\"action\":\"START\"}";
        mockMvc.perform(post("/api/work-orders/sync")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operations\":[" + op + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("CONFLICT"))
                .andExpect(jsonPath("$.results[0].message", containsString("سارا احمدی")));
    }

    @Test
    void unknownWorkOrderAndInvalidCompleteAreRejectedNotLost() throws Exception {
        String technician = login("mohammad.karimi");
        String ops = "{\"clientOpId\":\"test-missing\",\"workOrderId\":99999,\"action\":\"START\"},"
                + "{\"clientOpId\":\"test-invalid\",\"workOrderId\":2,\"action\":\"COMPLETE\"}";
        mockMvc.perform(post("/api/work-orders/sync")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operations\":[" + ops + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("REJECTED"))
                .andExpect(jsonPath("$.results[0].message", containsString("پیدا نشد")))
                .andExpect(jsonPath("$.results[1].outcome").value("REJECTED"))
                .andExpect(jsonPath("$.results[1].message", containsString("ناقص")));
    }
}
