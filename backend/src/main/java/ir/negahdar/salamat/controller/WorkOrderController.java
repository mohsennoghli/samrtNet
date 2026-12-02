package ir.negahdar.salamat.controller;

import ir.negahdar.salamat.dto.WorkOrderDtos;
import ir.negahdar.salamat.entity.WorkOrderStatus;
import ir.negahdar.salamat.service.WorkOrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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
}
