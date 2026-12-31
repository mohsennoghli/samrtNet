package ir.negahdar.salamat.modules.lifecycle.web;

import ir.negahdar.salamat.modules.lifecycle.service.LifecycleService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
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
 * تعمیر در برابر تعویض و بازسازی (گام ۱۵): آمار پیشنهادها و فهرست
 * اولویت‌دار دستگاه‌ها با فیلتر پیشنهاد/بخش/کلاس خطر و جستجو،
 * جزئیات محاسبه هر دستگاه، ویرایش قیمت خرید/عمر مفید/قیمت جایگزینی
 * و ثبت تصمیم مدیر (فقط سرپرست و مدیر) و گزارش اکسل راست‌چین.
 */
@RestController
@RequestMapping("/api/lifecycle")
public class LifecycleController {

    private final LifecycleService lifecycleService;

    public LifecycleController(LifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @GetMapping("/options")
    public LifecycleDtos.Options options() {
        return lifecycleService.options();
    }

    @GetMapping("/report")
    public LifecycleDtos.Report report(
            @RequestParam(required = false) String recommendation,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) String riskClass,
            @RequestParam(required = false) String q) {
        return lifecycleService.report(recommendation, locationId,
                riskClass, q);
    }

    @GetMapping("/equipment/{equipmentId}")
    public LifecycleDtos.Detail detail(@PathVariable Long equipmentId) {
        return lifecycleService.detail(equipmentId);
    }

    @PutMapping("/equipment/{equipmentId}/settings")
    public LifecycleDtos.Detail updateSettings(
            @PathVariable Long equipmentId,
            @Valid @RequestBody LifecycleDtos.SettingsRequest dto) {
        return lifecycleService.updateSettings(equipmentId, dto);
    }

    @PostMapping("/equipment/{equipmentId}/decisions")
    public LifecycleDtos.Detail addDecision(
            @PathVariable Long equipmentId,
            @Valid @RequestBody LifecycleDtos.DecisionRequest dto) {
        return lifecycleService.addDecision(equipmentId, dto);
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("repair-vs-replace-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(lifecycleService.reportExcel());
    }
}
