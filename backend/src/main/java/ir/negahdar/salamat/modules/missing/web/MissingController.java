package ir.negahdar.salamat.modules.missing.web;

import ir.negahdar.salamat.modules.missing.service.MissingService;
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
 * «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲):
 * ثبت پیدا نشد با آخرین محل و تاریخ و گزارش‌دهنده، جستجو با مسئول
 * و مهلت و تلاش‌ها، پیدا شدن با محل جدید و وضعیت سلامت، UTL بعد
 * از مهلت با تأیید سرپرست، اسقاط با دلیل و تأیید و سابقه، هشدار
 * داشبورد و گزارش اکسل.
 */
@RestController
@RequestMapping("/api/missing")
public class MissingController {

    private final MissingService missingService;

    public MissingController(MissingService missingService) {
        this.missingService = missingService;
    }

    @GetMapping("/options")
    public MissingDtos.Options options() {
        return missingService.options();
    }

    @GetMapping("/cases")
    public List<MissingDtos.CaseItem> cases(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String q) {
        return missingService.cases(state, q);
    }

    @GetMapping("/cases/{caseId}")
    public MissingDtos.CaseDetail caseDetail(@PathVariable Long caseId) {
        return missingService.caseDetail(caseId);
    }

    @PostMapping("/cases")
    public MissingDtos.CaseItem reportMissing(
            @Valid @RequestBody MissingDtos.ReportMissing dto) {
        return missingService.reportMissing(dto);
    }

    @PostMapping("/cases/{caseId}/attempts")
    public MissingDtos.CaseItem addAttempt(
            @PathVariable Long caseId,
            @Valid @RequestBody MissingDtos.AddAttempt dto) {
        return missingService.addAttempt(caseId, dto);
    }

    @PostMapping("/cases/{caseId}/extend")
    public MissingDtos.CaseItem extendDeadline(
            @PathVariable Long caseId,
            @Valid @RequestBody MissingDtos.ExtendDeadline dto) {
        return missingService.extendDeadline(caseId, dto);
    }

    @PostMapping("/cases/{caseId}/found")
    public MissingDtos.CaseItem markFound(
            @PathVariable Long caseId,
            @Valid @RequestBody MissingDtos.MarkFound dto) {
        return missingService.markFound(caseId, dto);
    }

    @PostMapping("/cases/{caseId}/utl")
    public MissingDtos.CaseItem markUtl(
            @PathVariable Long caseId,
            @Valid @RequestBody MissingDtos.MarkUtl dto) {
        return missingService.markUtl(caseId, dto);
    }

    @PostMapping("/cases/{caseId}/reopen")
    public MissingDtos.CaseItem reopenSearch(
            @PathVariable Long caseId,
            @Valid @RequestBody MissingDtos.ReopenSearch dto) {
        return missingService.reopenSearch(caseId, dto);
    }

    @PostMapping("/cases/{caseId}/notify")
    public MissingDtos.NotifyResult notifyCase(@PathVariable Long caseId) {
        return missingService.notifyCase(caseId);
    }

    @GetMapping("/disposals")
    public List<MissingDtos.DisposalItem> disposals(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String q) {
        return missingService.disposals(state, q);
    }

    @PostMapping("/disposals")
    public MissingDtos.DisposalItem requestDisposal(
            @Valid @RequestBody MissingDtos.RequestDisposal dto) {
        return missingService.requestDisposal(dto);
    }

    @PostMapping("/disposals/{disposalId}/approve")
    public MissingDtos.DisposalItem approveDisposal(
            @PathVariable Long disposalId,
            @Valid @RequestBody MissingDtos.DecideDisposal dto) {
        return missingService.approveDisposal(disposalId, dto);
    }

    @PostMapping("/disposals/{disposalId}/reject")
    public MissingDtos.DisposalItem rejectDisposal(
            @PathVariable Long disposalId,
            @Valid @RequestBody MissingDtos.DecideDisposal dto) {
        return missingService.rejectDisposal(disposalId, dto);
    }

    @GetMapping("/report")
    public MissingDtos.Report report() {
        return missingService.report();
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("missing-utl-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(missingService.reportExcel());
    }

    @GetMapping("/equipment/{equipmentId}")
    public MissingDtos.EquipmentMissing forEquipment(
            @PathVariable Long equipmentId) {
        return missingService.forEquipment(equipmentId);
    }
}
