package ir.negahdar.salamat.modules.unplanned.web;

import ir.negahdar.salamat.modules.unplanned.service.RepairRequestService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
