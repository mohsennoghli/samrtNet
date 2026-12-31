package ir.negahdar.salamat.modules.prediction.web;

import ir.negahdar.salamat.modules.prediction.service.PredictionService;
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
 * پیش‌بینی خرابی روی داده واقعی (گام ۱۹): آمار سطح‌های خطر و روند و
 * پارتو و فهرست پرخرابی و پرخطر با فیلتر بخش/دسته/سطح و جستجو و
 * مرتب‌سازی، جزئیات محاسبه هر دستگاه، تنظیم آستانه‌ها و هشدار
 * هم‌مدل‌ها (فقط سرپرست نت و مدیر) و گزارش اکسل راست‌چین.
 */
@RestController
@RequestMapping("/api/prediction")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @GetMapping("/options")
    public PredictionDtos.Options options() {
        return predictionService.options();
    }

    @GetMapping("/report")
    public PredictionDtos.Report report(
            @RequestParam(required = false) String level,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String sort) {
        return predictionService.report(level, locationId, categoryId,
                q, sort);
    }

    @GetMapping("/equipment/{equipmentId}")
    public PredictionDtos.Detail detail(
            @PathVariable Long equipmentId) {
        return predictionService.detail(equipmentId);
    }

    @GetMapping("/settings")
    public PredictionDtos.Settings settings() {
        return predictionService.settings();
    }

    @PutMapping("/settings")
    public PredictionDtos.Settings updateSettings(
            @Valid @RequestBody PredictionDtos.SettingsRequest dto) {
        return predictionService.updateSettings(dto);
    }

    @GetMapping("/alerts")
    public List<PredictionDtos.AlertItem> alerts(
            @RequestParam(required = false) String status) {
        return predictionService.alerts(status);
    }

    @PostMapping("/alerts/scan")
    public PredictionDtos.ScanResult scanAlerts() {
        return predictionService.scanAlerts(true);
    }

    @PostMapping("/alerts/{alertId}/acknowledge")
    public PredictionDtos.AlertItem acknowledge(
            @PathVariable Long alertId) {
        return predictionService.acknowledge(alertId);
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("failure-prediction-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(predictionService.reportExcel());
    }
}
