package ir.negahdar.salamat.modules.pilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * آماده‌سازی پایلوت (گام ۲۰): ماتریس نقش‌ها از داده واقعی، محافظ
 * آخرین مدیر سیستم، سابقه تغییر کاربر/نقش، چک‌لیست راه‌اندازی با
 * وضعیت خودکار و تیک دستی و پشتیبان‌گیری H2 با فهرست و دانلود.
 * بازیابی واقعی در PilotRestoreTest جدا سنجیده می‌شود.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties =
        "app.backup.dir=${java.io.tmpdir}/negahdar-backups-test-pilot")
@Transactional
class PilotTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeAll
    static void cleanBackupDir() throws Exception {
        Path dir = Path.of(System.getProperty("java.io.tmpdir"),
                "negahdar-backups-test-pilot");
        if (Files.isDirectory(dir)) {
            try (Stream<Path> walk = Files.walk(dir)) {
                for (Path file : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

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

    @Test
    void healthIsPublicAndPilotIsAdminOnly() throws Exception {
        String health = mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals("UP", mapper.readTree(health).path("status").asText());

        String supervisor = login("ali.rezaei");
        mockMvc.perform(get("/api/pilot/checklist")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/pilot/backups")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isForbidden());
    }

    @Test
    void rolesMatrixComesFromRealRolePermissions() throws Exception {
        String admin = login("admin");
        JsonNode matrix = getJson(admin, "/api/pilot/roles-matrix");
        assertEquals(5, matrix.path("roles").size());
        assertTrue(matrix.path("permissions").size() >= 14);

        JsonNode supervisor = null;
        JsonNode adminRole = null;
        for (JsonNode role : matrix.path("roles")) {
            if ("سرپرست نت".equals(role.path("name").asText())) {
                supervisor = role;
            }
            if ("مدیر سیستم".equals(role.path("name").asText())) {
                adminRole = role;
            }
        }
        assertTrue(adminRole.path("admin").asBoolean());
        assertEquals(1, adminRole.path("activeUsers").asInt());
        String supervisorPermissions = supervisor.path("permissions").toString();
        assertTrue(supervisorPermissions.contains("pm:manage"));
        assertTrue(supervisorPermissions.contains("prediction:manage"));
        assertTrue(supervisorPermissions.contains("inventory:manage"));
        assertFalse(supervisorPermissions.contains("repair_request:create"));
    }

    @Test
    void lastActiveAdminCannotBeDeactivatedDemotedOrDeleted() throws Exception {
        String admin = login("admin");
        // admin نمونه شناسه ۵ و تنها مدیر سیستم فعال است.
        mockMvc.perform(patch("/api/users/5/active")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/users/5")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"مدیر سیستم\",\"username\":\"admin\","
                                + "\"mobile\":\"09120000000\",\"roleId\":2}"))
                .andExpect(status().isBadRequest());
        // حذف خود مدیر هم ممنوع است.
        mockMvc.perform(delete("/api/users/5")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isBadRequest());

        // با مدیر دوم، غیرفعال‌کردن مدیر اول ممکن می‌شود.
        String created = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"مدیر دوم\",\"username\":\"admin2\","
                                + "\"mobile\":\"09120000099\",\"roleId\":1,"
                                + "\"password\":\"123456\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long secondAdminId = mapper.readTree(created).path("id").asLong();
        mockMvc.perform(patch("/api/users/" + secondAdminId + "/active")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk());
        // حالا دوباره فقط یک مدیر فعال مانده و محافظ برمی‌گردد.
        mockMvc.perform(patch("/api/users/5/active")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userChangesAreAuditedWithoutPasswords() throws Exception {
        String admin = login("admin");
        String created = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"کاربر پایلوت\",\"username\":\"pilot.user\","
                                + "\"mobile\":\"09120000098\",\"roleId\":3,"
                                + "\"password\":\"secret-pass\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long userId = mapper.readTree(created).path("id").asLong();

        mockMvc.perform(patch("/api/users/" + userId)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"کاربر پایلوت\",\"username\":\"pilot.user\","
                                + "\"mobile\":\"09120000098\",\"roleId\":4}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/users/" + userId + "/active")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk());

        String changesBody = mockMvc.perform(get("/api/pilot/user-changes")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(changesBody.contains("secret-pass"));
        JsonNode changes = mapper.readTree(changesBody);
        String actions = changes.toString();
        assertTrue(actions.contains("\"CREATE\""));
        assertTrue(actions.contains("\"ROLE_CHANGE\""));
        assertTrue(actions.contains("\"DEACTIVATE\""));
        assertTrue(actions.contains("pilot.user"));
        assertTrue(actions.contains("تکنسین"));
        assertTrue(actions.contains("درخواست‌کننده"));
    }

    @Test
    void checklistHasAutoStatusAndManualTick() throws Exception {
        String admin = login("admin");
        JsonNode checklist = getJson(admin, "/api/pilot/checklist");
        assertEquals(16, checklist.path("totalCount").asInt());
        JsonNode reminder = null;
        JsonNode equipment = null;
        for (JsonNode item : checklist.path("items")) {
            if ("reminder-live".equals(item.path("key").asText())) {
                reminder = item;
            }
            if ("equipment-import".equals(item.path("key").asText())) {
                equipment = item;
            }
        }
        // حالت تست یادآوری در داده نمونه روشن است؛ خودکار «آماده نیست».
        assertFalse(reminder.path("autoSatisfied").asBoolean());
        assertFalse(reminder.path("done").asBoolean());
        // شمارش دستگاه خودکار دیده می‌شود ولی تیکش دستی است.
        assertTrue(equipment.path("autoDetail").asText().contains("دستگاه"));
        assertTrue(equipment.path("autoSatisfied").isNull());

        int before = checklist.path("doneCount").asInt();
        String updated = mockMvc.perform(put("/api/pilot/checklist/training")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"done\":true,\"note\":\"آموزش انجام شد\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode after = mapper.readTree(updated);
        assertEquals(before + 1, after.path("doneCount").asInt());

        mockMvc.perform(put("/api/pilot/checklist/unknown-key")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"done\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void backupCreateListDownloadAndRestoreGuards() throws Exception {
        String admin = login("admin");
        String created = mockMvc.perform(post("/api/pilot/backups")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode backup = mapper.readTree(created);
        String name = backup.path("name").asText();
        assertTrue(name.startsWith("backup-"));
        assertTrue(backup.path("sizeBytes").asLong() > 0);
        assertFalse(created.contains("123456"));

        JsonNode view = getJson(admin, "/api/pilot/backups");
        assertTrue(view.path("backups").size() >= 1);
        assertEquals("H2", view.path("settings").path("dbType").asText());
        assertTrue(view.path("history").toString().contains("SUCCESS"));

        byte[] zip = mockMvc.perform(get("/api/pilot/backups/" + name + "/download")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(zip.length > 100);
        assertEquals('P', zip[0]);
        assertEquals('K', zip[1]);

        // بازیابی بدون تأیید دقیق انجام نمی‌شود.
        mockMvc.perform(post("/api/pilot/backups/" + name + "/restore")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":\"بله\"}"))
                .andExpect(status().isBadRequest());
        // پشتیبان ناموجود و نام دست‌کاری‌شده پیدا نمی‌شود.
        mockMvc.perform(get("/api/pilot/backups/backup-19990101-000000/download")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNotFound());
    }
}
