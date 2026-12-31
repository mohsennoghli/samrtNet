package ir.negahdar.salamat.modules.reports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
 * بسته اسناد اعتباربخشی (گام ۱۷): چک‌لیست آمادگی ده‌موردی با وضعیت
 * کامل/ناقص/معوق روی داده نمونه، شاخص‌های بازرس با تعریف، فیلتر
 * بخش/دسته، تنظیم سربرگ بیمارستان با مجوز، اکسل راست‌چین چندشیتی،
 * PDF فارسی و دانلود یکجای اسناد انتخاب‌شده به صورت zip.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AccreditationPackTest {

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

    private JsonNode getJson(String token, String path) throws Exception {
        String body = mockMvc.perform(get(path)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private String lastYear() {
        LocalDate to = LocalDate.now();
        return "/api/reports/accreditation/pack?from=" + to.minusDays(364)
                + "&to=" + to;
    }

    @Test
    void packChecklistIndicatorsAndFilters() throws Exception {
        String supervisor = login("ali.rezaei");

        JsonNode options = getJson(supervisor,
                "/api/reports/accreditation/options");
        assertTrue(options.path("locations").size() >= 3);
        assertTrue(options.path("categories").size() >= 3);
        assertTrue(options.path("settings").path("canEdit").asBoolean());
        assertTrue(!options.path("settings").path("hospitalName")
                .asText().isBlank());

        JsonNode pack = getJson(supervisor, lastYear());
        assertTrue(pack.path("generatedJalali").asText().matches(
                "\\d{4}/\\d{2}/\\d{2}"));
        assertTrue(pack.path("readinessPct").asDouble() >= 0
                && pack.path("readinessPct").asDouble() <= 100);

        JsonNode checklist = pack.path("checklist");
        assertEquals(10, checklist.size());
        Set<String> keys = new HashSet<>();
        Set<String> statuses = Set.of("COMPLETE", "INCOMPLETE", "OVERDUE");
        for (JsonNode item : checklist) {
            keys.add(item.path("key").asText());
            assertTrue(statuses.contains(item.path("status").asText()),
                    item.toString());
            assertTrue(item.path("total").asLong() >= 1, item.toString());
            assertTrue(item.path("okCount").asLong()
                    + item.path("issueCount").asLong()
                    == item.path("total").asLong(), item.toString());
            assertTrue(!item.path("fixRoute").asText().isBlank());
            assertTrue(!item.path("detail").asText().isBlank());
        }
        assertEquals(Set.of("identity", "pm", "calibration", "risk",
                "recall", "contract", "workorder", "attachments",
                "missing", "users"), keys);

        // داده نمونه هر سه وضعیت را نشان می‌دهد: معوق (PM/کالیبراسیون/
        // فراخوان/پیدا‌نشده) و ناقص (اسناد/پوشش) دست‌کم هست.
        boolean anyOverdue = false;
        boolean anyIncomplete = false;
        for (JsonNode item : checklist) {
            anyOverdue |= "OVERDUE".equals(item.path("status").asText());
            anyIncomplete |= "INCOMPLETE".equals(
                    item.path("status").asText());
        }
        assertTrue(anyOverdue, checklist.toString());
        assertTrue(anyIncomplete, checklist.toString());

        JsonNode indicators = pack.path("indicators");
        assertEquals(10, indicators.size());
        for (JsonNode indicator : indicators) {
            assertTrue(!indicator.path("definition").asText().isBlank());
            assertTrue(!indicator.path("value").asText().isBlank());
        }
        assertTrue(pack.path("notes").size() >= 4);

        // فیلتر بخش: دستگاه کمتر از کل و نام بخش در بسته
        long locationId = options.path("locations").get(0).path("id")
                .asLong();
        JsonNode filtered = getJson(supervisor,
                lastYear() + "&locationId=" + locationId);
        assertTrue(!filtered.path("locationName").asText().isBlank());
        int totalAll = Integer.parseInt(
                pack.path("indicators").get(0).path("value").asText());
        int totalFiltered = Integer.parseInt(filtered.path("indicators")
                .get(0).path("value").asText());
        assertTrue(totalFiltered >= 1 && totalFiltered < totalAll,
                totalFiltered + " از " + totalAll);

        // بازه نامعتبر خطای فارسی می‌دهد
        mockMvc.perform(get("/api/reports/accreditation/pack?from="
                        + LocalDate.now() + "&to="
                        + LocalDate.now().minusDays(1))
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isBadRequest());
    }

    @Test
    void settingsEditNeedsPermission() throws Exception {
        String supervisor = login("ali.rezaei");
        String body = mockMvc.perform(put(
                        "/api/reports/accreditation/settings")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hospitalName\":\"بیمارستان آزمایشی\","
                                + "\"unitName\":\"واحد مهندسی پزشکی\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals("بیمارستان آزمایشی",
                mapper.readTree(body).path("hospitalName").asText());

        JsonNode pack = getJson(supervisor, lastYear());
        assertEquals("بیمارستان آزمایشی",
                pack.path("settings").path("hospitalName").asText());

        String technician = login("mohammad.karimi");
        mockMvc.perform(put("/api/reports/accreditation/settings")
                        .header("Authorization", "Bearer " + technician)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hospitalName\":\"x\",\"unitName\":\"y\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void excelPdfAndDocumentsZip() throws Exception {
        String supervisor = login("ali.rezaei");
        LocalDate to = LocalDate.now();
        String range = "?from=" + to.minusDays(364) + "&to=" + to;

        byte[] xlsx = mockMvc.perform(get(
                        "/api/reports/accreditation/pack.xlsx" + range)
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/vnd.openxmlformats-officedocument"
                                + ".spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(xlsx))) {
            assertEquals(13, workbook.getNumberOfSheets());
            assertEquals("خلاصه و شاخص‌ها",
                    workbook.getSheetAt(0).getSheetName());
            assertEquals("چک‌لیست آمادگی",
                    workbook.getSheetAt(1).getSheetName());
            assertEquals("تعریف شاخص‌ها",
                    workbook.getSheetAt(2).getSheetName());
            assertEquals("شناسنامه دستگاه‌ها",
                    workbook.getSheetAt(3).getSheetName());
            assertEquals("اسناد پیوست",
                    workbook.getSheetAt(10).getSheetName());
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                assertTrue(workbook.getSheetAt(i).isRightToLeft(),
                        workbook.getSheetAt(i).getSheetName());
            }
            // شناسنامه: سرستون + ۲۲ دستگاه نمونه
            assertEquals(23, workbook.getSheetAt(3).getLastRowNum() + 1);
        }

        byte[] pdf = mockMvc.perform(get(
                        "/api/reports/accreditation/pack.pdf" + range)
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(pdf.length > 20_000, "PDF خیلی کوچک است: " + pdf.length);
        assertEquals("%PDF", new String(pdf, 0, 4,
                StandardCharsets.US_ASCII));

        // سند تازه روی دستگاه ۱، بعد دانلود یکجا با یک شناسه ناموجود
        String uploaded = mockMvc.perform(multipart("/api/attachments")
                        .file(new MockMultipartFile("file",
                                "گواهی-آزمایشی.pdf", "application/pdf",
                                "%PDF-1.4\n% demo\n".getBytes(
                                        StandardCharsets.US_ASCII)))
                        .param("ownerType", "EQUIPMENT")
                        .param("ownerId", "1")
                        .param("docType", "CERTIFICATE")
                        .param("description", "گواهی آزمایشی بسته")
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long attachmentId = mapper.readTree(uploaded).path("id").asLong();

        JsonNode pack = getJson(supervisor, lastYear());
        boolean listed = false;
        for (JsonNode attachment : pack.path("attachments")) {
            listed |= attachment.path("id").asLong() == attachmentId;
        }
        assertTrue(listed, "سند تازه باید در فهرست اسناد بسته باشد");

        byte[] zipBytes = mockMvc.perform(post(
                        "/api/reports/accreditation/attachments.zip")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attachmentIds\":[" + attachmentId
                                + ",999999]}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/zip"))
                .andReturn().getResponse().getContentAsByteArray();
        Set<String> entries = new HashSet<>();
        String manifest = "";
        try (ZipInputStream zip = new ZipInputStream(
                new ByteArrayInputStream(zipBytes),
                StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.add(entry.getName());
                if (entry.getName().endsWith("فهرست-اسناد.txt")) {
                    manifest = new String(zip.readAllBytes(),
                            StandardCharsets.UTF_8);
                }
            }
        }
        assertTrue(entries.stream().anyMatch(
                n -> n.contains("گواهی-آزمایشی.pdf")), entries.toString());
        assertTrue(manifest.contains("آمد:"), manifest);
        assertTrue(manifest.contains("999999"), manifest);

        // انتخاب خالی خطای فارسی می‌دهد
        mockMvc.perform(post("/api/reports/accreditation/attachments.zip")
                        .header("Authorization", "Bearer " + supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attachmentIds\":[]}"))
                .andExpect(status().isBadRequest());
    }
}
