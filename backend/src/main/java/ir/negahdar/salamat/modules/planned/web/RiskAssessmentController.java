package ir.negahdar.salamat.modules.planned.web;

import ir.negahdar.salamat.modules.planned.service.RiskAssessmentService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * کلاس خطر و AEM دستگاه‌ها (گام ۸): فهرست با فیلتر کلاس خطر و
 * مرتب‌سازی AEM، پرونده خطر هر دستگاه، ویرایش توسط سرپرست، اعمال
 * فاصله PM پیشنهادی و گزارش کامل با خروجی اکسل.
 */
@RestController
@RequestMapping("/api/risk")
public class RiskAssessmentController {

    private final RiskAssessmentService riskAssessmentService;

    public RiskAssessmentController(RiskAssessmentService riskAssessmentService) {
        this.riskAssessmentService = riskAssessmentService;
    }

    @GetMapping("/assessments")
    public List<RiskDtos.Row> list(
            @RequestParam(required = false) String deviceClass,
            @RequestParam(required = false) String sort) {
        return riskAssessmentService.list(deviceClass, sort);
    }

    @GetMapping("/equipment/{equipmentId}")
    public RiskDtos.EquipmentRisk getForEquipment(@PathVariable Long equipmentId) {
        return riskAssessmentService.getForEquipment(equipmentId);
    }

    @PutMapping("/equipment/{equipmentId}")
    public RiskDtos.EquipmentRisk update(@PathVariable Long equipmentId,
                                         @Valid @RequestBody RiskDtos.Update dto) {
        return riskAssessmentService.update(equipmentId, dto);
    }

    @PostMapping("/equipment/{equipmentId}/apply-pm-interval")
    public RiskDtos.ApplyPmIntervalResult applyPmInterval(@PathVariable Long equipmentId) {
        return riskAssessmentService.applySuggestedPmInterval(equipmentId);
    }

    @GetMapping("/report")
    public RiskDtos.Report report() {
        return riskAssessmentService.report();
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("risk-aem-report.xlsx", StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(riskAssessmentService.reportExcel());
    }
}
