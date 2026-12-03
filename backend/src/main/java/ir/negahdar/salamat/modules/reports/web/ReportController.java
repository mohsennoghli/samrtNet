package ir.negahdar.salamat.modules.reports.web;

import ir.negahdar.salamat.modules.reports.service.ReportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** گزارش‌های اعتباربخشی بیمارستان؛ هر دو خروجی پشت فیلتر JWT هستند (مسیر /api/**). */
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

    @GetMapping(value = "/accreditation.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> getAccreditationCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("accreditation-report.csv")
                                .build().toString())
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(reportService.getAccreditationCsv());
    }
}
