package ir.negahdar.salamat.modules.reports.web;

import ir.negahdar.salamat.modules.reports.service.ReportService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * گزارش‌های اعتباربخشی بیمارستان؛ همه خروجی‌ها پشت فیلتر JWT هستند
 * (مسیر /api/**). خلاصه قدیمی و CSV آن مانده‌اند و بسته اسناد گام ۱۷
 * با بازه و فیلتر بخش/دسته، خروجی اکسل/PDF و zip اسناد انتخاب‌شده
 * اینجاست. نام فایل‌های دانلودی لاتین است چون کروم نام فارسی را به
 * «download» بدون پسوند تبدیل می‌کرد (تجربه گام‌های قبل).
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/accreditation")
    public ReportDtos.AccreditationPack getAccreditation() {
        return reportService.getAccreditationPack();
    }

    @GetMapping(value = "/accreditation.csv",
            produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> getAccreditationCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("accreditation-report.csv")
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "text/csv;charset=UTF-8"))
                .body(reportService.getAccreditationCsv());
    }

    @GetMapping("/accreditation/options")
    public ReportDtos.Options options() {
        return reportService.options();
    }

    @PutMapping("/accreditation/settings")
    public ReportDtos.Settings updateSettings(
            @RequestBody ReportDtos.SettingsRequest request) {
        return reportService.updateSettings(request.hospitalName(),
                request.unitName());
    }

    @GetMapping("/accreditation/pack")
    public ReportDtos.Pack pack(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) Long categoryId) {
        return reportService.pack(from, to, locationId, categoryId);
    }

    @GetMapping("/accreditation/pack.xlsx")
    public ResponseEntity<byte[]> packExcel(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) Long categoryId) {
        return download(reportService.packExcel(from, to, locationId,
                        categoryId),
                "accreditation-pack.xlsx",
                "application/vnd.openxmlformats-officedocument"
                        + ".spreadsheetml.sheet");
    }

    @GetMapping("/accreditation/pack.pdf")
    public ResponseEntity<byte[]> packPdf(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) Long categoryId) {
        return download(reportService.packPdf(from, to, locationId,
                categoryId), "accreditation-pack.pdf", "application/pdf");
    }

    @PostMapping("/accreditation/attachments.zip")
    public ResponseEntity<byte[]> attachmentsZip(
            @RequestBody ReportDtos.ZipRequest request) {
        return download(reportService.attachmentsZip(
                request.attachmentIds()),
                "accreditation-documents.zip", "application/zip");
    }

    private ResponseEntity<byte[]> download(byte[] body, String fileName,
                                            String contentType) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(fileName).build().toString())
                .contentType(MediaType.parseMediaType(contentType))
                .body(body);
    }
}
