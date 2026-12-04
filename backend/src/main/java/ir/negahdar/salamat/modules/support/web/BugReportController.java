package ir.negahdar.salamat.modules.support.web;

import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.support.service.BugReportService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** اعلام اشکالات برنامه؛ گزارش‌دهنده از توکن JWT خوانده می‌شود. */
@RestController
@RequestMapping("/api/bug-reports")
public class BugReportController {

    private final BugReportService bugReportService;

    public BugReportController(BugReportService bugReportService) {
        this.bugReportService = bugReportService;
    }

    @PostMapping
    public ResponseEntity<BugReportDtos.Response> create(
            @AuthenticationPrincipal AppUserDetails principal,
            @Valid @RequestBody BugReportDtos.Create dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bugReportService.create(requireUserId(principal), dto));
    }

    /** فهرست؛ q جست‌وجو در عنوان و توضیح، status فیلتر وضعیت (اختیاری). */
    @GetMapping
    public List<BugReportDtos.Response> list(
            @AuthenticationPrincipal AppUserDetails principal,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status) {
        return bugReportService.list(requireUserId(principal), q, status);
    }

    @GetMapping("/{id}")
    public BugReportDtos.Response getById(
            @AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long id) {
        return bugReportService.getById(requireUserId(principal), id);
    }

    /** پاسخ مدیر/سرپرست؛ وضعیت گزارش خودکار ANSWERED می‌شود. */
    @PostMapping("/{id}/replies")
    public ResponseEntity<BugReportDtos.Response> reply(
            @AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody BugReportDtos.ReplyRequest dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bugReportService.reply(requireUserId(principal), id, dto));
    }

    /** تغییر وضعیت: IN_REVIEW یا CLOSED (قوانین در سرویس). */
    @PatchMapping("/{id}/status")
    public BugReportDtos.Response updateStatus(
            @AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody BugReportDtos.StatusRequest dto) {
        return bugReportService.updateStatus(requireUserId(principal), id, dto.status());
    }

    private Long requireUserId(AppUserDetails principal) {
        if (principal == null || principal.getUserId() == null) {
            throw new IllegalStateException("کاربر احراز هویت نشده است");
        }
        return principal.getUserId();
    }
}
