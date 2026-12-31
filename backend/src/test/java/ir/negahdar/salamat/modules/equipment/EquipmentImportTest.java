package ir.negahdar.salamat.modules.equipment;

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
import java.nio.charset.StandardCharsets;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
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
 * ایمپورت دسته‌ای دستگاه‌ها روی داده نمونه H2:
 * قالب اکسل فارسی، پیش‌نمایش با خطای فارسی هر ردیف (نام/دسته خالی،
 * کد و سریال تکراری داخل فایل و دیتابیس، دسته/مکان/سازنده/مسئول ناموجود،
 * تاریخ و وضعیت نامعتبر)، ثبت فقط ردیف‌های سالم با کد خودکار،
 * انتخاب ردیف‌های مشخص، CSV، تاریخ شمسی و گزارش خطای اکسل.
 * داده نمونه: دسته مانیتورینگ (MON) و تصویربرداری، سازنده Philips،
 * مکان ICU، مسئول علی رضایی، کد موجود MED-0001 و سریال HM-2024-0117.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EquipmentImportTest {

    private static final String[] HEADER = {
            "کد دستگاه", "نام دستگاه", "دسته‌بندی", "سازنده", "مدل", "شماره سریال",
            "UDI", "محل استقرار", "مسئول دستگاه", "وضعیت", "تاریخ خرید", "تاریخ پایان گارانتی"};

    @Autowired
    private MockMvc mockMvc;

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
    void templateHasPersianHeadersSamplesGuideAndDropdowns() throws Exception {
        byte[] content = mockMvc.perform(get("/api/equipment/import/template")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            Sheet sheet = workbook.getSheet("دستگاه‌ها");
            assertTrue(sheet != null, "شیت دستگاه‌ها باید باشد");
            assertEquals("کد دستگاه", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("نام دستگاه", sheet.getRow(0).getCell(1).getStringCellValue());
            assertEquals("دسته‌بندی", sheet.getRow(0).getCell(2).getStringCellValue());
            assertTrue(sheet.getRow(1).getCell(1).getStringCellValue().contains("نمونه"),
                    "ردیف نمونه باید در قالب باشد");
            assertTrue(workbook.getSheet("راهنما") != null, "شیت راهنما باید باشد");
            assertTrue(!sheet.getDataValidations().isEmpty(),
                    "فهرست کشویی دسته/سازنده/مکان/مسئول/وضعیت باید در قالب باشد");
        }
    }

    @Test
    void previewReportsValidAndEveryErrorKindInPersian() throws Exception {
        String[][] rows = {
                {"", "مانیتور ایمپورت یک", "مانیتورینگ", "Philips", "MX1", "IMP-SN-001", "",
                        "ساختمان اصلی / طبقه ۲ / ICU", "علی رضایی", "فعال", "1403/01/15", "1406/01/15"},
                {"IMP-100", "سونوگرافی ایمپورت", "تصویربرداری", "", "", "IMP-SN-002", "",
                        "ICU", "", "", "2024-04-03", ""},
                {"", "", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
                {"", "بدون دسته", "", "", "", "", "", "", "", "", "", ""},
                {"", "دسته ناموجود", "دسته‌ای که نیست", "", "", "", "", "", "", "", "", ""},
                {"", "مرجع ناموجود", "مانیتورینگ", "سازنده نیست", "", "", "",
                        "بخش نیست", "کاربر نیست", "", "", ""},
                {"IMP-100", "کد تکراری فایل", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
                {"MED-0001", "کد تکراری دیتابیس", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
                {"", "سریال تکراری دیتابیس", "مانیتورینگ", "", "", "HM-2024-0117", "", "", "", "", "", ""},
                {"", "سریال تکراری فایل", "مانیتورینگ", "", "", "IMP-SN-001", "", "", "", "", "", ""},
                {"", "تاریخ خراب", "مانیتورینگ", "", "", "", "", "", "", "", "1403/13/40", ""},
                {"", "وضعیت خراب", "مانیتورینگ", "", "", "", "", "", "", "خراب", "", ""},
                {"کد فارسی", "کد نامعتبر", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
        };
        JsonNode preview = preview(xlsx(rows), "devices.xlsx");

        assertEquals(13, preview.path("totalRows").asInt());
        assertEquals(2, preview.path("validCount").asInt());
        assertEquals(11, preview.path("errorCount").asInt());
        assertTrue(row(preview, 2).path("valid").asBoolean());
        assertTrue(row(preview, 3).path("valid").asBoolean());
        assertErrorContains(preview, 4, "نام دستگاه خالی است");
        assertErrorContains(preview, 5, "دسته‌بندی خالی است");
        assertErrorContains(preview, 6, "در سامانه وجود ندارد");
        assertErrorContains(preview, 7, "سازنده «سازنده نیست»");
        assertErrorContains(preview, 7, "محل استقرار «بخش نیست»");
        assertErrorContains(preview, 7, "مسئول دستگاه «کاربر نیست»");
        assertErrorContains(preview, 8, "داخل همین فایل تکراری است (ردیف 3)");
        assertErrorContains(preview, 9, "قبلاً در سامانه ثبت شده است");
        assertErrorContains(preview, 10, "شماره سریال «HM-2024-0117» قبلاً");
        assertErrorContains(preview, 11, "داخل همین فایل تکراری است (ردیف 2)");
        assertErrorContains(preview, 12, "تاریخ خرید «1403/13/40» نامعتبر است");
        assertErrorContains(preview, 13, "وضعیت «خراب» شناخته نشد");
        assertErrorContains(preview, 14, "کد دستگاه «کد فارسی» درست نیست");
    }

    @Test
    void commitRegistersOnlyValidRowsWithAutoCodeAndJalaliDate() throws Exception {
        String[][] rows = {
                {"", "مانیتور ثبت ایمپورت", "مانیتورینگ", "Philips", "MX9", "IMP-SN-101", "",
                        "ICU", "علی رضایی", "فعال", "1403/01/15", "1406/01/15"},
                {"IMP-200", "دستگاه با کد دستی ایمپورت", "تصویربرداری", "", "", "", "",
                        "", "", "در حال تعمیر", "", ""},
                {"", "ردیف خطادار", "دسته‌ای که نیست", "", "", "", "", "", "", "", "", ""},
        };
        JsonNode result = commit(xlsx(rows), "devices.xlsx", null);

        assertEquals(2, result.path("createdCount").asInt());
        assertEquals(1, result.path("errorCount").asInt());
        String autoCode = result.path("created").get(0).path("code").asText();
        assertTrue(autoCode.startsWith("MON-"), "کد خودکار باید با پیشوند دسته باشد: " + autoCode);
        assertEquals("IMP-200", result.path("created").get(1).path("code").asText());
        assertEquals(4, result.path("skipped").get(0).path("rowNumber").asInt());

        // تاریخ شمسی 1403/01/15 باید میلادی 2024-04-03 ذخیره شده باشد
        long id = result.path("created").get(0).path("id").asLong();
        mockMvc.perform(get("/api/equipment/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purchaseDate").value("2024-04-03"))
                .andExpect(jsonPath("$.warrantyEnd").value("2027-04-04"))
                .andExpect(jsonPath("$.locationName").value("ICU"))
                .andExpect(jsonPath("$.responsibleUserName").value("علی رضایی"));

        // همان فایل دوباره: ردیف‌های ثبت‌شده حالا تکراری‌اند و چیزی دوباره ثبت نمی‌شود
        JsonNode second = commit(xlsx(rows), "devices.xlsx", null);
        assertEquals(0, second.path("createdCount").asInt());
        assertEquals(3, second.path("errorCount").asInt());
    }

    @Test
    void commitRegistersOnlySelectedValidRows() throws Exception {
        String[][] rows = {
                {"IMP-301", "انتخاب یک", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
                {"IMP-302", "انتخاب دو", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
                {"IMP-303", "انتخاب سه", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
        };
        JsonNode result = commit(xlsx(rows), "devices.xlsx", "2,4");
        assertEquals(2, result.path("createdCount").asInt());
        assertEquals(1, result.path("notSelectedCount").asInt());
        assertEquals(0, result.path("errorCount").asInt());
    }

    @Test
    void csvWithQuotedFieldAndJalaliDateIsImported() throws Exception {
        String csv = "کد دستگاه,نام دستگاه,دسته‌بندی,شماره سریال,تاریخ خرید\n"
                + ",\"مانیتور, مدل ویژه\",مانیتورینگ,IMP-CSV-001,1402/10/01\n";
        MockMultipartFile file = new MockMultipartFile("file", "devices.csv",
                "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        String body = mockMvc.perform(multipart("/api/equipment/import/commit")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode result = mapper.readTree(body);
        assertEquals(1, result.path("createdCount").asInt());
        assertEquals("مانیتور, مدل ویژه", result.path("created").get(0).path("name").asText());
    }

    @Test
    void missingRequiredColumnAndOldXlsAreRejectedInPersian() throws Exception {
        byte[] noName = xlsx(new String[]{"دسته‌بندی", "مدل"},
                new String[][]{{"مانیتورینگ", "X1"}});
        mockMvc.perform(multipart("/api/equipment/import/preview")
                        .file(new MockMultipartFile("file", "devices.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", noName))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("«نام دستگاه»")));

        mockMvc.perform(multipart("/api/equipment/import/preview")
                        .file(new MockMultipartFile("file", "devices.xls",
                                "application/vnd.ms-excel", new byte[]{1, 2, 3}))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("xlsx")));
    }

    @Test
    void errorReportDownloadsErrorRowsWithReasons() throws Exception {
        String[][] rows = {
                {"", "سالم", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
                {"", "", "مانیتورینگ", "", "", "", "", "", "", "", "", ""},
                {"", "دسته خراب", "نیست", "", "", "", "", "", "", "", "", ""},
        };
        byte[] content = mockMvc.perform(multipart("/api/equipment/import/error-report")
                        .file(new MockMultipartFile("file", "devices.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                xlsx(rows)))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            Sheet sheet = workbook.getSheet("گزارش خطاها");
            assertTrue(sheet != null);
            assertEquals("دلیل خطا", sheet.getRow(0).getCell(13).getStringCellValue());
            assertEquals(2, sheet.getLastRowNum(), "فقط دو ردیف خطادار باید در گزارش باشد");
            assertTrue(sheet.getRow(1).getCell(13).getStringCellValue().contains("نام دستگاه خالی است"));
            assertTrue(sheet.getRow(2).getCell(13).getStringCellValue().contains("وجود ندارد"));
        }
    }

    // ---------- کمکی‌ها ----------

    private JsonNode preview(byte[] content, String fileName) throws Exception {
        String body = mockMvc.perform(multipart("/api/equipment/import/preview")
                        .file(new MockMultipartFile("file", fileName,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private JsonNode commit(byte[] content, String fileName, String rowNumbers) throws Exception {
        var request = multipart("/api/equipment/import/commit")
                .file(new MockMultipartFile("file", fileName,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content))
                .header("Authorization", "Bearer " + token);
        if (rowNumbers != null) {
            request.param("rowNumbers", rowNumbers);
        }
        String body = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private JsonNode row(JsonNode preview, int rowNumber) {
        for (JsonNode row : preview.path("rows")) {
            if (row.path("rowNumber").asInt() == rowNumber) {
                return row;
            }
        }
        throw new AssertionError("ردیف " + rowNumber + " در پیش‌نمایش نیست");
    }

    private void assertErrorContains(JsonNode preview, int rowNumber, String expected) {
        String errors = row(preview, rowNumber).path("errors").toString();
        assertTrue(errors.contains(expected),
                "ردیف " + rowNumber + " باید خطای «" + expected + "» داشته باشد؛ دارد: " + errors);
    }

    private byte[] xlsx(String[][] rows) throws Exception {
        return xlsx(HEADER, rows);
    }

    private byte[] xlsx(String[] header, String[][] rows) throws Exception {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("دستگاه‌ها");
            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < header.length; c++) {
                headerRow.createCell(c).setCellValue(header[c]);
            }
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }
}
