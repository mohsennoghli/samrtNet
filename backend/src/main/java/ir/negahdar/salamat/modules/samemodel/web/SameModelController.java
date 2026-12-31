package ir.negahdar.salamat.modules.samemodel.web;

import ir.negahdar.salamat.modules.samemodel.service.SameModelService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳): فهرست گروه‌های
 * سازنده+مدل+دسته با تعداد و بخش و وضعیت و PM معوق/نزدیک و
 * خرابی‌های اخیر، برنامه PM گروهی و دستور کار PM گروهی با
 * پیش‌نمایش و جلوگیری از تکراری، هشدار گروهی با متن قابل ویرایش و
 * لاگ ارسال، و گزارش گروهی با خروجی اکسل راست‌چین.
 */
@RestController
@RequestMapping("/api/same-model")
public class SameModelController {

    private final SameModelService sameModelService;

    public SameModelController(SameModelService sameModelService) {
        this.sameModelService = sameModelService;
    }

    @GetMapping("/options")
    public SameModelDtos.Options options() {
        return sameModelService.options();
    }

    @GetMapping("/groups")
    public List<SameModelDtos.GroupSummary> groups(
            @RequestParam(defaultValue = "true") boolean multiOnly,
            @RequestParam(required = false) String q) {
        return sameModelService.groups(multiOnly, q);
    }

    @GetMapping("/group")
    public SameModelDtos.GroupDetail detail(
            @RequestParam(required = false) Long manufacturerId,
            @RequestParam String model,
            @RequestParam(required = false) Long categoryId) {
        return sameModelService.detail(manufacturerId, model, categoryId);
    }

    @GetMapping("/equipment/{equipmentId}")
    public SameModelDtos.EquipmentGroup forEquipment(
            @PathVariable Long equipmentId) {
        return sameModelService.forEquipment(equipmentId);
    }

    @PostMapping("/pm-plan/preview")
    public SameModelDtos.Preview previewPmPlan(
            @Valid @RequestBody SameModelDtos.PmPlanRequest dto) {
        return sameModelService.previewPmPlan(dto);
    }

    @PostMapping("/pm-plan")
    public SameModelDtos.ActionResult applyPmPlan(
            @Valid @RequestBody SameModelDtos.PmPlanRequest dto) {
        return sameModelService.applyPmPlan(dto);
    }

    @PostMapping("/pm-work-orders/preview")
    public SameModelDtos.Preview previewPmWorkOrders(
            @Valid @RequestBody SameModelDtos.PmWorkOrdersRequest dto) {
        return sameModelService.previewPmWorkOrders(dto);
    }

    @PostMapping("/pm-work-orders")
    public SameModelDtos.ActionResult createPmWorkOrders(
            @Valid @RequestBody SameModelDtos.PmWorkOrdersRequest dto) {
        return sameModelService.createPmWorkOrders(dto);
    }

    @PostMapping("/alert/preview")
    public SameModelDtos.AlertPreview previewAlert(
            @Valid @RequestBody SameModelDtos.AlertRequest dto) {
        return sameModelService.previewAlert(dto);
    }

    @PostMapping("/alert")
    public SameModelDtos.AlertResult sendAlert(
            @Valid @RequestBody SameModelDtos.AlertRequest dto) {
        return sameModelService.sendAlert(dto);
    }

    @GetMapping("/report")
    public SameModelDtos.Report report() {
        return sameModelService.report();
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel(
            @RequestParam(required = false) Long manufacturerId,
            @RequestParam(required = false) String model,
            @RequestParam(required = false) Long categoryId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("same-model-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(sameModelService.reportExcel(manufacturerId, model,
                        categoryId));
    }
}
