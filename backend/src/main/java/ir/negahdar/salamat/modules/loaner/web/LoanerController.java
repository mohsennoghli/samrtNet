package ir.negahdar.salamat.modules.loaner.web;

import ir.negahdar.salamat.modules.loaner.service.LoanerService;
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
 * دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها با سابقه (گام ۱۱):
 * استخر جایگزین با وضعیت موجود/در استفاده، تحویل به بخش هنگام تعمیر
 * با تحویل‌گیرنده و امضا و برگشت با وضعیت سلامت، جابه‌جایی با دلیل و
 * مبدأ/مقصد و مسئول، هشدار برگشت‌نشده و معوق و گزارش اکسل.
 */
@RestController
@RequestMapping("/api/loaners")
public class LoanerController {

    private final LoanerService loanerService;

    public LoanerController(LoanerService loanerService) {
        this.loanerService = loanerService;
    }

    @GetMapping("/options")
    public LoanerDtos.Options options() {
        return loanerService.options();
    }

    @GetMapping("/pool")
    public List<LoanerDtos.PoolItem> pool(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String q) {
        return loanerService.pool(state, q);
    }

    @PostMapping("/pool")
    public LoanerDtos.PoolItem registerLoaner(
            @Valid @RequestBody LoanerDtos.RegisterLoaner dto) {
        return loanerService.registerLoaner(dto);
    }

    @PostMapping("/pool/{equipmentId}/remove")
    public LoanerDtos.PoolItem removeFromPool(
            @PathVariable Long equipmentId) {
        return loanerService.removeFromPool(equipmentId);
    }

    @GetMapping("/assignments")
    public List<LoanerDtos.AssignmentItem> assignments(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String q) {
        return loanerService.assignments(state, q);
    }

    @GetMapping("/assignments/{assignmentId}")
    public LoanerDtos.AssignmentDetail assignment(
            @PathVariable Long assignmentId) {
        return loanerService.assignment(assignmentId);
    }

    @PostMapping("/assignments")
    public LoanerDtos.AssignmentItem deliver(
            @Valid @RequestBody LoanerDtos.Deliver dto) {
        return loanerService.deliver(dto);
    }

    @PostMapping("/assignments/{assignmentId}/return")
    public LoanerDtos.AssignmentItem returnLoaner(
            @PathVariable Long assignmentId,
            @Valid @RequestBody LoanerDtos.ReturnLoaner dto) {
        return loanerService.returnLoaner(assignmentId, dto);
    }

    @PostMapping("/assignments/{assignmentId}/extend")
    public LoanerDtos.AssignmentItem extendReturn(
            @PathVariable Long assignmentId,
            @Valid @RequestBody LoanerDtos.ExtendReturn dto) {
        return loanerService.extendReturn(assignmentId, dto);
    }

    @PostMapping("/assignments/{assignmentId}/notify")
    public LoanerDtos.NotifyResult notifyReturn(
            @PathVariable Long assignmentId) {
        return loanerService.notifyReturn(assignmentId);
    }

    @GetMapping("/transfers")
    public List<LoanerDtos.TransferItem> transfers(
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String q) {
        return loanerService.transfers(reason, q);
    }

    @PostMapping("/transfers")
    public LoanerDtos.TransferItem transfer(
            @Valid @RequestBody LoanerDtos.TransferCreate dto) {
        return loanerService.transfer(dto);
    }

    @GetMapping("/report")
    public LoanerDtos.Report report() {
        return loanerService.report();
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("loaner-transfer-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(loanerService.reportExcel());
    }

    @GetMapping("/equipment/{equipmentId}")
    public LoanerDtos.EquipmentLoaner forEquipment(
            @PathVariable Long equipmentId) {
        return loanerService.forEquipment(equipmentId);
    }
}
