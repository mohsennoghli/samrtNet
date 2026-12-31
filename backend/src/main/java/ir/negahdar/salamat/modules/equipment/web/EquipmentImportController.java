package ir.negahdar.salamat.modules.equipment.web;

import ir.negahdar.salamat.modules.equipment.service.EquipmentImportService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * ایمپورت دسته‌ای دستگاه‌ها: دانلود قالب اکسل نمونه، پیش‌نمایش فایل با
 * خطای هر ردیف، ثبت ردیف‌های سالم انتخاب‌شده و دانلود گزارش خطاها.
 */
@RestController
@RequestMapping("/api/equipment/import")
public class EquipmentImportController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final EquipmentImportService importService;

    public EquipmentImportController(EquipmentImportService importService) {
        this.importService = importService;
    }

    /** قالب اکسل نمونه با ستون‌های فارسی، ردیف نمونه و راهنما */
    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        return download(importService.template(), "قالب-ایمپورت-دستگاه‌ها.xlsx");
    }

    /** پیش‌نمایش فایل آپلودشده؛ هنوز چیزی ثبت نمی‌شود */
    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EquipmentImportDtos.Preview preview(@RequestParam("file") MultipartFile file) {
        return importService.preview(file);
    }

    /**
     * ثبت ردیف‌های سالم فایل. rowNumbers شماره ردیف‌های انتخاب‌شده در
     * پیش‌نمایش است (با کاما جدا شده)؛ خالی یعنی همه ردیف‌های سالم.
     */
    @PostMapping(value = "/commit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EquipmentImportDtos.CommitResult commit(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "rowNumbers", required = false) List<Integer> rowNumbers) {
        return importService.commit(file, rowNumbers);
    }

    /** گزارش خطاهای همان فایل به‌صورت اکسل قابل دانلود */
    @PostMapping(value = "/error-report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> errorReport(@RequestParam("file") MultipartFile file) {
        return download(importService.errorReport(file), "گزارش-خطاهای-ایمپورت-دستگاه‌ها.xlsx");
    }

    private ResponseEntity<byte[]> download(byte[] content, String fileName) {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(fileName, StandardCharsets.UTF_8)
                                .build().toString())
                .body(content);
    }
}
