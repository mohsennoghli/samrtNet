package ir.negahdar.salamat.modules.unplanned.web;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import jakarta.validation.Valid;
import java.util.List;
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
}
