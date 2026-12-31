package ir.negahdar.salamat.modules.contract.web;

import ir.negahdar.salamat.modules.contract.service.RecallService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * فراخوان (Recall) دستگاه و قطعه (گام ۹): ثبت با تطبیق خودکار و
 * اطلاع‌رسانی، وضعیت اقدام هر دستگاه مشمول، گزارش فراخوان‌های باز و
 * خروجی اکسل.
 */
@RestController
@RequestMapping("/api/recalls")
public class RecallController {

    private final RecallService recallService;

    public RecallController(RecallService recallService) {
        this.recallService = recallService;
    }

    @GetMapping
    public List<RecallDtos.Summary> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) String q) {
        return recallService.list(status, severity, sourceType, q);
    }

    @GetMapping("/options")
    public RecallDtos.Options options() {
        return recallService.options();
    }

    @GetMapping("/report")
    public RecallDtos.Report report() {
        return recallService.report();
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("recall-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(recallService.reportExcel());
    }

    @GetMapping("/equipment/{equipmentId}")
    public RecallDtos.EquipmentRecalls forEquipment(
            @PathVariable Long equipmentId) {
        return recallService.forEquipment(equipmentId);
    }

    @GetMapping("/{recallId}")
    public RecallDtos.Detail get(@PathVariable Long recallId) {
        return recallService.get(recallId);
    }

    /** پیش‌نمایش تطبیق خودکار معیار با دستگاه‌های موجود، بدون ثبت. */
    @PostMapping("/preview")
    public RecallDtos.Preview preview(
            @Valid @RequestBody RecallDtos.Criteria criteria) {
        return recallService.preview(criteria);
    }

    @PostMapping
    public RecallDtos.CreateResult create(
            @Valid @RequestBody RecallDtos.Create dto) {
        return recallService.create(dto);
    }

    @PutMapping("/{recallId}")
    public RecallDtos.Detail update(@PathVariable Long recallId,
                                    @Valid @RequestBody RecallDtos.Update dto) {
        return recallService.update(recallId, dto);
    }

    @PostMapping("/{recallId}/rematch")
    public RecallDtos.CreateResult rematch(@PathVariable Long recallId) {
        return recallService.rematch(recallId);
    }

    @PostMapping("/{recallId}/equipment")
    public RecallDtos.Detail addEquipment(
            @PathVariable Long recallId,
            @Valid @RequestBody RecallDtos.AddEquipment dto) {
        return recallService.addEquipment(recallId, dto);
    }

    @DeleteMapping("/{recallId}/equipment/{itemId}")
    public RecallDtos.Detail removeEquipment(@PathVariable Long recallId,
                                             @PathVariable Long itemId) {
        return recallService.removeEquipment(recallId, itemId);
    }

    @PutMapping("/{recallId}/equipment/{itemId}")
    public RecallDtos.Detail updateAction(
            @PathVariable Long recallId, @PathVariable Long itemId,
            @Valid @RequestBody RecallDtos.ActionUpdate dto) {
        return recallService.updateAction(recallId, itemId, dto);
    }

    @PostMapping("/{recallId}/notify")
    public RecallDtos.CreateResult notifyAgain(@PathVariable Long recallId) {
        return recallService.notifyAgain(recallId);
    }

    @PostMapping("/{recallId}/close")
    public RecallDtos.Detail close(@PathVariable Long recallId,
                                   @RequestBody(required = false)
                                   RecallDtos.CloseRequest dto) {
        return recallService.close(recallId, dto);
    }

    @PostMapping("/{recallId}/reopen")
    public RecallDtos.Detail reopen(@PathVariable Long recallId) {
        return recallService.reopen(recallId);
    }
}
