package ir.negahdar.salamat.modules.field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * رفت‌وبرگشت کامل حالت میدانی: صدور بسته اکسل دو دستگاه، ساخت اکسل نتیجه
 * عملیات میدانی (خرابی، اتمام دستور کار با قطعه، PM، کالیبراسیون،
 * جابه‌جایی، وضعیت نهایی، یادداشت و یک ردیف خطادار)، پیش‌نمایش، ثبت
 * نهایی، درستی سابقه‌ها در دیتابیس اصلی و جلوگیری از ورود دوباره بسته.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FieldModeTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper mapper = new ObjectMapper();
    private String token;

    @BeforeEach
    void login() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ali.rezaei\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        token = mapper.readTree(body).path("token").asText();
    }

    @Test
    void fieldPackageRoundTripWithPreviewCommitAndDuplicateGuard() throws Exception {
        byte[] packageBytes = mockMvc.perform(post("/api/field/packages")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"بیمارستان صحرایی تست\",\"originHospital\":\"بیمارستان مبدأ\","
                                + "\"equipmentIds\":[1,2]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        JsonNode payload = readPayload(packageBytes);
        assertEquals("FIELD_PACKAGE", payload.path("kind").asText());
        String packageCode = payload.path("packageCode").asText();
        assertTrue(packageCode.startsWith("FLD-"), "شناسه بسته باید داشته باشد");
        assertEquals(2, payload.path("devices").size());
        assertEquals("MED-0001", payload.path("devices").get(0).path("code").asText());
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(packageBytes))) {
            assertTrue(wb.getSheet("دستگاه‌ها") != null, "شیت فارسی دستگاه‌ها باید باشد");
            assertTrue(wb.getSheet("راهنما") != null, "شیت راهنمای سه قدم باید باشد");
        }

        int stockBefore = jdbc.queryForObject(
                "SELECT current_stock FROM parts WHERE code = 'PRT-0007'", Integer.class);

        byte[] resultBytes = buildResult(packageCode);
        MockMultipartFile resultFile = new MockMultipartFile(
                "file", "نتیجه.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", resultBytes);

        mockMvc.perform(multipart("/api/field/return/preview").file(resultFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.packageCode").value(packageCode))
                .andExpect(jsonPath("$.packageFound").value(true))
                .andExpect(jsonPath("$.alreadyImported").value(false))
                .andExpect(jsonPath("$.okCount").value(7))
                .andExpect(jsonPath("$.errorCount").value(1));

        // پیش‌نمایش نباید چیزی ثبت کرده باشد.
        assertEquals(0, count("SELECT COUNT(*) FROM field_imported_events WHERE package_code = ?",
                packageCode));

        mockMvc.perform(multipart("/api/field/return/commit").file(resultFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appliedCount").value(7))
                .andExpect(jsonPath("$.skippedCount").value(1));

        assertEquals(1, count("SELECT COUNT(*) FROM repair_requests"
                + " WHERE description LIKE '%خرابی میدانی تست%'"));
        assertEquals(1, count("SELECT COUNT(*) FROM work_orders"
                + " WHERE wo_no LIKE 'WO-FLD-%' AND status = 'DONE'"
                + " AND completion_notes LIKE '%تعمیر میدانی تمام شد%'"));
        assertEquals(stockBefore - 2, jdbc.queryForObject(
                "SELECT current_stock FROM parts WHERE code = 'PRT-0007'", Integer.class));
        assertEquals(1, count("SELECT COUNT(*) FROM work_orders WHERE type = 'PM'"
                + " AND wo_no LIKE 'WO-FLD-PM-%' AND status = 'DONE'"));
        assertEquals(1, count("SELECT COUNT(*) FROM calibrations"
                + " WHERE measured_value LIKE '%12.4%'"));
        assertEquals(1, count("SELECT COUNT(*) FROM equipment_transfers"
                + " WHERE receiver_name = 'گیرنده تست'"));
        assertEquals("ACTIVE", jdbc.queryForObject(
                "SELECT status FROM equipment WHERE code = 'MED-0001'", String.class));
        assertEquals("RETURNED", jdbc.queryForObject(
                "SELECT status FROM field_packages WHERE package_code = ?",
                String.class, packageCode));
        assertEquals(7, count("SELECT COUNT(*) FROM field_imported_events WHERE package_code = ?",
                packageCode));

        // ورود دوباره همان بسته رد می‌شود و پیش‌نمایش آن را نشان می‌دهد.
        mockMvc.perform(multipart("/api/field/return/commit").file(resultFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());
        mockMvc.perform(multipart("/api/field/return/preview").file(resultFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyImported").value(true));

        mockMvc.perform(get("/api/field/packages").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].packageCode").value(packageCode))
                .andExpect(jsonPath("$[0].status").value("RETURNED"));
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private JsonNode readPayload(byte[] xlsx) throws Exception {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheet("_field_data");
            StringBuilder json = new StringBuilder();
            for (Row row : sheet) {
                json.append(row.getCell(0).getStringCellValue());
            }
            return mapper.readTree(json.toString());
        }
    }

    private byte[] buildResult(String packageCode) throws Exception {
        String at = "2027-01-02T10:00:00";
        String json = """
                {"kind":"FIELD_RESULT","version":1,"packageCode":"%s",
                 "exportedAt":"2027-01-02T18:00:00","operatorName":"تکنسین تست","events":[
                  {"uid":"EV-TEST-1","type":"FAILURE","equipmentCode":"MED-0001","at":"%s",
                   "severity":"DEGRADED","description":"خرابی میدانی تست",
                   "summary":"خرابی MED-0001"},
                  {"uid":"EV-TEST-2","type":"WORK_ORDER_DONE","equipmentCode":"MED-0001","at":"%s",
                   "woNo":"FIELD-EV-TEST-2","laborHours":2,"downtimeHours":3,
                   "resultNotes":"تعمیر میدانی تمام شد",
                   "parts":[{"partCode":"PRT-0007","qty":2}],
                   "summary":"اتمام دستور کار MED-0001"},
                  {"uid":"EV-TEST-3","type":"PM_DONE","equipmentCode":"MED-0002","at":"%s",
                   "resultNotes":"سرویس صحرایی","nextPmDue":"2027-04-01",
                   "summary":"سرویس دوره‌ای MED-0002"},
                  {"uid":"EV-TEST-4","type":"CALIBRATION","equipmentCode":"MED-0002","at":"%s",
                   "calibrationResult":"GREEN","measuredValue":"12.4",
                   "nextCalibrationDue":"2028-01-02","summary":"کالیبراسیون MED-0002"},
                  {"uid":"EV-TEST-5","type":"TRANSFER","equipmentCode":"MED-0002","at":"%s",
                   "toLocation":"اورژانس صحرایی تست","receiverName":"گیرنده تست",
                   "summary":"تحویل MED-0002"},
                  {"uid":"EV-TEST-6","type":"STATUS","equipmentCode":"MED-0001","at":"%s",
                   "finalStatus":"ACTIVE","note":"سالم برگشت","summary":"وضعیت نهایی MED-0001"},
                  {"uid":"EV-TEST-7","type":"NOTE","equipmentCode":"MED-0001","at":"%s",
                   "note":"یادداشت میدانی تست","summary":"یادداشت MED-0001"},
                  {"uid":"EV-TEST-8","type":"FAILURE","equipmentCode":"MED-0003","at":"%s",
                   "severity":"TOLERABLE","description":"دستگاه خارج از بسته",
                   "summary":"خرابی MED-0003"}
                 ]}
                """.formatted(packageCode, at, at, at, at, at, at, at, at);
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet info = wb.createSheet("مشخصات بسته");
            info.createRow(0).createCell(0).setCellValue("شناسه بسته");
            info.getRow(0).createCell(1).setCellValue(packageCode);
            Sheet data = wb.createSheet("_field_data");
            for (int i = 0, r = 0; i < json.length(); i += 20000, r++) {
                data.createRow(r).createCell(0)
                        .setCellValue(json.substring(i, Math.min(json.length(), i + 20000)));
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
