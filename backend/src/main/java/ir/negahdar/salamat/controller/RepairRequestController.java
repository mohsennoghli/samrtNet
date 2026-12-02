package ir.negahdar.salamat.controller;

import ir.negahdar.salamat.dto.RepairRequestDtos;
import ir.negahdar.salamat.dto.WorkOrderDtos;
import ir.negahdar.salamat.service.RepairRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/repair-requests")
public class RepairRequestController {

    private final RepairRequestService repairRequestService;

    public RepairRequestController(RepairRequestService repairRequestService) {
        this.repairRequestService = repairRequestService;
    }

    @PostMapping
    public ResponseEntity<RepairRequestDtos.Response> create(@Valid @RequestBody RepairRequestDtos.Create dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(repairRequestService.create(dto));
    }

    @GetMapping
    public List<RepairRequestDtos.Response> listAll() {
        return repairRequestService.listAll();
    }

    @GetMapping("/{id}")
    public RepairRequestDtos.Response getById(@PathVariable Long id) {
        return repairRequestService.getById(id);
    }

    /** تبدیل درخواست به دستور کار تعمیر */
    @PostMapping("/{id}/convert")
    public WorkOrderDtos.Response convert(@PathVariable Long id) {
        return repairRequestService.convertToWorkOrder(id);
    }

    /** رد درخواست با دلیل */
    @PostMapping("/{id}/reject")
    public RepairRequestDtos.Response reject(@PathVariable Long id,
                                             @RequestBody(required = false) RepairRequestDtos.RejectRequest body) {
        String reason = body == null ? null : body.reason();
        return repairRequestService.reject(id, reason);
    }
}
