package ir.negahdar.salamat.modules.pilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * بازیابی واقعی پشتیبان روی H2 (گام ۲۰) و نگهداری چند نسخه آخر.
 * این تست تراکنشی نیست و دیتابیس جدا دارد، چون بازیابی واقعاً
 * داده را برمی‌گرداند: کاربری که بعد از پشتیبان ساخته شده باید
 * بعد از بازیابی نباشد و پشتیبان پیش از بازیابی ساخته شده باشد.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:negahdar-pilot-restore;"
                + "MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.backup.dir=${java.io.tmpdir}/negahdar-backups-test-restore",
        "app.backup.retention=3"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PilotRestoreTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeAll
    static void cleanBackupDir() throws Exception {
        Path dir = Path.of(System.getProperty("java.io.tmpdir"),
                "negahdar-backups-test-restore");
        if (Files.isDirectory(dir)) {
            try (Stream<Path> walk = Files.walk(dir)) {
                for (Path file : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

    private String login() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).path("token").asText();
    }

    private void createUser(String token, String username, String mobile)
            throws Exception {
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"کاربر " + username
                                + "\",\"username\":\"" + username
                                + "\",\"mobile\":\"" + mobile
                                + "\",\"roleId\":3,\"password\":\"123456\"}"))
                .andExpect(status().isCreated());
    }

    private String usernames(String token) throws Exception {
        return mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void restoreBringsBackBackupStateAndKeepsPreRestoreBackup()
            throws Exception {
        String admin = login();
        createUser(admin, "before.backup", "09120000081");

        String created = mockMvc.perform(post("/api/pilot/backups")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String backupName = mapper.readTree(created).path("name").asText();

        createUser(admin, "after.backup", "09120000082");
        assertTrue(usernames(admin).contains("after.backup"));

        String restored = mockMvc.perform(
                        post("/api/pilot/backups/" + backupName + "/restore")
                                .header("Authorization", "Bearer " + admin)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirm\":\"بازیابی\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode result = mapper.readTree(restored);
        assertEquals(backupName, result.path("restoredBackup").asText());
        assertTrue(result.path("preRestoreBackup").asText()
                .contains("pre-restore"));

        String adminAgain = login();
        String users = usernames(adminAgain);
        assertTrue(users.contains("before.backup"));
        assertFalse(users.contains("after.backup"));

        String view = mockMvc.perform(get("/api/pilot/backups")
                        .header("Authorization", "Bearer " + adminAgain))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(view.contains("pre-restore"));
    }

    @Test
    void retentionKeepsOnlyLastBackups() throws Exception {
        String admin = login();
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/pilot/backups")
                            .header("Authorization", "Bearer " + admin))
                    .andExpect(status().isOk());
        }
        String view = mockMvc.perform(get("/api/pilot/backups")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode backups = mapper.readTree(view).path("backups");
        assertEquals(3, backups.size());
    }
}
