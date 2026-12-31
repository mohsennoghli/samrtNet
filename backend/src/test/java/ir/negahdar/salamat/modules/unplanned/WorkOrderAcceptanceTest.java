package ir.negahdar.salamat.modules.unplanned;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * امضای دیجیتال تحویل و تأیید انجام کار توسط بخش درخواست‌کننده (گام ۶).
 * داده نمونه: WO-0008 انجام‌شده و در انتظار تأیید مریم حسینی (درخواست‌کننده
 * ICU) است و تکنسین آن محمد کریمی است؛ WO-0005 یک سابقه رد تحویل دارد و
 * WO-0004 با تأیید تحویل بسته شده است.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WorkOrderAcceptanceTest {

    /** امضای PNG نمونه (همان تصویر کوچک داده نمونه). */
    private static final String SIGNATURE =
            "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAWgAAAB4CAIAAABQJv+tAAAD20lEQVR42u3d0W0bOxBA0ZhQCykiJbqClJgiUoTyFxiQsZKWHJI7c87nQxLbFPd6uNKTPu73+w+AdzRLAAgHIByAcADCAQgHgHAAwgEIByAcgHAACAcgHIBwAMIBCAeAcADCAUx0swTL/fz1+fgf//75bWXY1of3HN2qFwqCcNCVDPlAOHhSjf9pePoHQDiqJ+MgB+59IByq8XkuAaf/IsTxdOzW1fj2T564RQImjmtX4/S8MOrfARNHlWo8/l1zB8JRQv+MoB0IR61xY9TJQjsQDtXQDoSDWRezdiAcyasR9PSHdiAcaYU+aeoZWYQj4bgx4cL++iUMHQiHamgHwlGsGr4NhIOuKWD+l9MOhMMhRTsQDtXQDoSDykckhINrjxvffg+GDoRDNbQD4WBF3UA4jBsvDR3agXCohnYgHGgHwmHc0A4q8C7nmatx0Auv+MDEsfIKvOKZxeiBcGx0NWoHjipkOKQ4tiAcqhF44Br1EXM5BjSEY/yVluAaOLjan/50nWccBREO40bafESTD+FQDfk4Wpme6YagR7xz5YWjejVOF+TEaoy9t0Lno9yz8sLxxka3xYPyZGEvt6WFQzUsr14Lh21t9CB+qYVDNbSj1goPWWThUA3t2OiSPvbWyoTeihYO1dhu5T17dTolx//ywIUVDjOzdlwyGXGjinCohnbsnowXf8zTxQlaxn3D8e5KnVsgL0lyVFy1mTt/urWvx90xHP3j3CsLJxnaYZ5NEo61by2jGtohGS+6JTgBzplQmFnwBO9OlvvG2RYTx8BTw5w7I0zeFZd7mNLfbl8cDjcayNeOCq8Guu2zvpJBstgl3tJtk/VVDY5nz0vc9ajzyuO2yfqqBjnaUeQX4YJw+P9BGDio7vm9pd/Vbe0Drxrk+NVdqhqzw6EapDywFPxMvLZqcVWDHO2oubGbxQUbe8dwqAYph47KG7tZXLRj7DcmHKrBlU4Kq750wY3dpj2oqkGa3+3FqxEYDtUg64Gl4JOvs48qqkGydviNGBgOgxwVpoDKe7uFPoSqQabr1t6OCofjH1kPLKoRFQ7HP7K2w2/EqHCoBjuIuMLt7ahwWFk2GTqGt2Pzvb1qFBrwZsWqwYaXUNznpG3ezWuEQzUocrPA3v7qNnATWFkX5PIrcNSetLcDJ44KT1C5IAueWVRjUjj6HxsXJDu0w6d2zAhH50PrIWHmqPh0v6nGBcIBS46Zjy3o+cBz4YAq7XA4FQ4YnA/VEA54NR96IRxArGYJAOEAhAMQDkA4AOEAEA5AOADhAIQDEA4A4QCEAxAOQDgA4QAQDkA4gIn+AdzYvoOEAax/AAAAAElFTkSuQmCC";

    @Autowired
    private MockMvc mockMvc;

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readTree(body).path("token").asText();
    }

    private String acceptanceBody(String decision, String signer, String reason,
                                  String signature) {
        return "{\"decision\":\"" + decision + "\",\"signerName\":\"" + signer + "\""
                + (reason == null ? "" : ",\"reason\":\"" + reason + "\"")
                + (signature == null ? "" : ",\"signatureImage\":\"" + signature + "\"")
                + "}";
    }

    @Test
    void requesterApprovesWithSignatureAndWorkOrderCloses() throws Exception {
        String requester = login("maryam.hosseini");
        mockMvc.perform(post("/api/work-orders/8/acceptance")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptanceBody("APPROVED", "مریم حسینی",
                                "مانیتور تحویل گرفته شد و سالم است", SIGNATURE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").exists())
                .andExpect(jsonPath("$.acceptances[0].decision").value("APPROVED"))
                .andExpect(jsonPath("$.acceptances[0].signerName").value("مریم حسینی"))
                .andExpect(jsonPath("$.acceptances[0].decidedByName").value("مریم حسینی"))
                .andExpect(jsonPath("$.acceptances[0].signatureImage")
                        .value(containsString("data:image/png;base64,")));

        // تکنسین از تأیید تحویل اعلان داخل برنامه می‌گیرد.
        String technician = login("mohammad.karimi");
        mockMvc.perform(get("/api/my-notifications")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", hasItem("تحویل تأیید شد")))
                .andExpect(jsonPath("$.items[*].workOrderId", hasItem(8)));
    }

    @Test
    void technicianCannotApproveOwnWork() throws Exception {
        String technician = login("mohammad.karimi");
        mockMvc.perform(post("/api/work-orders/8/acceptance")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptanceBody("APPROVED", "محمد کریمی", null, SIGNATURE)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("کار خودش")));
    }

    @Test
    void otherRequesterCannotApproveSomeoneElsesWorkOrder() throws Exception {
        // زهرا کریمی درخواست‌کننده بخش دیگری است؛ WO-0008 درخواست مریم است.
        String otherRequester = login("zahra.karimi");
        mockMvc.perform(post("/api/work-orders/8/acceptance")
                        .header("Authorization", "Bearer " + otherRequester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptanceBody("APPROVED", "زهرا کریمی", null, SIGNATURE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void approvalWithoutSignatureIsRejected() throws Exception {
        String requester = login("maryam.hosseini");
        mockMvc.perform(post("/api/work-orders/8/acceptance")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptanceBody("APPROVED", "مریم حسینی", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("امضای دستی")));
    }

    @Test
    void rejectionNeedsReasonAndReturnsWorkForFixThenSupervisorApproves() throws Exception {
        String requester = login("maryam.hosseini");
        // رد بدون دلیل قبول نیست.
        mockMvc.perform(post("/api/work-orders/8/acceptance")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptanceBody("REJECTED", "مریم حسینی", null, SIGNATURE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("دلیل رد")));

        // رد با دلیل و امضا: برگشت برای اصلاح.
        mockMvc.perform(post("/api/work-orders/8/acceptance")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptanceBody("REJECTED", "مریم حسینی",
                                "سنسور هنوز گاهی قطع می‌شود", SIGNATURE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"))
                .andExpect(jsonPath("$.acceptances[0].decision").value("REJECTED"))
                .andExpect(jsonPath("$.acceptances[0].reason")
                        .value("سنسور هنوز گاهی قطع می‌شود"));

        // تکنسین از برگشت برای اصلاح اعلان می‌گیرد.
        String technician = login("mohammad.karimi");
        mockMvc.perform(get("/api/my-notifications")
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", hasItem("برگشت برای اصلاح")));

        // تکنسین اصلاح می‌کند و نتیجه را دوباره ثبت می‌کند.
        mockMvc.perform(post("/api/work-orders/8/complete")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"laborHours\":1,\"completedAt\":\"2026-12-31T09:00:00\","
                                + "\"completionNotes\":\"کانکتور سنسور تعویض و تست شد\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        // این بار سرپرست نت تأیید می‌کند و سابقه هر دو تصمیم می‌ماند.
        String supervisor = login("ali.rezaei");
        mockMvc.perform(post("/api/work-orders/8/acceptance")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptanceBody("APPROVED", "علی رضایی", null, SIGNATURE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.acceptances.length()").value(2))
                .andExpect(jsonPath("$.acceptances[0].decision").value("REJECTED"))
                .andExpect(jsonPath("$.acceptances[1].decision").value("APPROVED"));
    }

    @Test
    void doneWorkOrderCannotBeClosedByPlainStatusChange() throws Exception {
        String supervisor = login("ali.rezaei");
        mockMvc.perform(patch("/api/work-orders/8/status")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("تأیید تحویل")));
    }

    @Test
    void acceptanceHistoryIsVisibleInEquipmentRecordAndNotifications() throws Exception {
        String requester = login("maryam.hosseini");
        // اعلان نمونه «در انتظار تأیید بخش» برای درخواست‌کننده هست و خوانده می‌شود.
        String body = mockMvc.perform(get("/api/my-notifications")
                        .header("Authorization", "Bearer " + requester))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.items[*].title", hasItem("در انتظار تأیید بخش")))
                .andReturn().getResponse().getContentAsString();
        long notificationId = -1;
        for (com.fasterxml.jackson.databind.JsonNode item
                : new ObjectMapper().readTree(body).path("items")) {
            if (item.path("workOrderId").asLong() == 8L) {
                notificationId = item.path("id").asLong();
                break;
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(notificationId > 0);
        mockMvc.perform(post("/api/my-notifications/" + notificationId + "/read")
                        .header("Authorization", "Bearer " + requester))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        // پرونده دستگاه مانیتور (۲): سابقه رد تحویل WO-0005 دیده می‌شود.
        mockMvc.perform(get("/api/equipment/2/complete-record")
                        .header("Authorization", "Bearer " + requester))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workOrders[*].acceptances[*].decision",
                        hasItem("REJECTED")))
                .andExpect(jsonPath("$.workOrders[*].acceptances[*].signerName",
                        hasItem("علی رضایی")));
        // پرونده سی‌تی‌اسکن (۳): سابقه تأیید تحویل WO-0004 با امضا دیده می‌شود.
        mockMvc.perform(get("/api/equipment/3/complete-record")
                        .header("Authorization", "Bearer " + requester))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workOrders[*].acceptances[*].decision",
                        hasItem("APPROVED")))
                .andExpect(jsonPath("$.workOrders[*].acceptances[*].signatureImage",
                        hasItem(containsString("data:image/png;base64,"))));
    }
}
