package ir.negahdar.salamat.modules.unplanned.web;

import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/work-orders")
public class WorkOrderController {

    private final WorkOrderService workOrderService;

    public WorkOrderController(WorkOrderService workOrderService) {
        this.workOrderService = workOrderService;
    }

    @GetMapping
    public List<WorkOrderDtos.Response> list(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) WorkOrderStatus status) {
        return workOrderService.list(equipmentId, status);
    }

    /** دستور کارهای ارجاع‌شده به کاربر جاری («کارهای من» تکنسین در موبایل) */
    @GetMapping("/mine")
    public List<WorkOrderDtos.Response> mine(
            @AuthenticationPrincipal AppUserDetails principal) {
        return workOrderService.listMine(principal.getUserId());
    }

    /**
     * همگام‌سازی صف آفلاین گوشی (گام ۵): شروع/اتمام/تغییر وضعیت ثبت‌شده
     * بدون اتصال، با نتیجه جدا برای هر عملیات و پیام تعارض فارسی.
     */
    @PostMapping("/sync")
    public WorkOrderDtos.SyncResponse sync(
            @AuthenticationPrincipal AppUserDetails principal,
            @Valid @RequestBody WorkOrderDtos.SyncRequest body) {
        boolean canManage = principal.getAuthorities().stream().anyMatch(a ->
                SecurityAuthorities.ADMIN.equals(a.getAuthority())
                        || "work_order:manage".equals(a.getAuthority()));
        return workOrderService.sync(principal.getUserId(), canManage, body);
    }

    @GetMapping("/{id}")
    public WorkOrderDtos.Response getById(@PathVariable Long id) {
        return workOrderService.getById(id);
    }

    @PatchMapping("/{id}/status")
    public WorkOrderDtos.Response updateStatus(@PathVariable Long id,
                                               @Valid @RequestBody WorkOrderDtos.StatusUpdate body) {
        return workOrderService.updateStatus(id, body.status());
    }

    /** ثبت نتیجه کار (ساعت کارکرد، تاریخ انجام، علت تأخیر، شرح نتیجه) */
    @PostMapping("/{id}/complete")
    public WorkOrderDtos.Response complete(@PathVariable Long id,
                                           @Valid @RequestBody WorkOrderDtos.Complete dto) {
        return workOrderService.complete(id, dto);
    }

    /**
     * تأیید یا رد تحویل کار انجام‌شده توسط بخش درخواست‌کننده (گام ۶) با
     * امضای دستی: تأیید دستور کار را می‌بندد و رد با دلیل آن را برای
     * اصلاح برمی‌گرداند. تکنسین کار خودش را تأیید نمی‌کند مگر مدیر سیستم.
     */
    @PostMapping("/{id}/acceptance")
    public WorkOrderDtos.Response decideAcceptance(
            @AuthenticationPrincipal AppUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody WorkOrderDtos.AcceptanceRequest body) {
        boolean isAdmin = principal.getAuthorities().stream().anyMatch(a ->
                SecurityAuthorities.ADMIN.equals(a.getAuthority()));
        boolean canAccept = principal.getAuthorities().stream().anyMatch(a ->
                "work_order:accept".equals(a.getAuthority()));
        boolean canManage = principal.getAuthorities().stream().anyMatch(a ->
                "work_order:manage".equals(a.getAuthority()));
        return workOrderService.decideAcceptance(
                id, principal.getUserId(), isAdmin, canAccept, canManage, body);
    }
}
