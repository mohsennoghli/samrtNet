package ir.negahdar.salamat.modules.planned.web;

import ir.negahdar.salamat.modules.planned.service.PmChecklistService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * چک‌لیست PM تصویری مرحله‌ای (گام ۷): قالب دسته/مدل، اجرای مرحله‌به‌مرحله
 * تکنسین، هشدار و دستور کار اصلاحی مرحله ناموفق، سابقه پرونده دستگاه.
 * عکس راهنما و عکس نتیجه از /api/attachments با مالک PM_TEMPLATE_STEP و
 * PM_EXECUTION_STEP آپلود و پیش‌نمایش می‌شوند.
 */
@RestController
@RequestMapping("/api/pm-checklists")
public class PmChecklistController {

    private final PmChecklistService checklistService;

    public PmChecklistController(PmChecklistService checklistService) {
        this.checklistService = checklistService;
    }

    @GetMapping("/templates")
    public List<PmChecklistDtos.TemplateResponse> listTemplates() {
        return checklistService.listTemplates();
    }

    @GetMapping("/templates/for-equipment/{equipmentId}")
    public List<PmChecklistDtos.TemplateResponse> templatesForEquipment(
            @PathVariable Long equipmentId) {
        return checklistService.templatesForEquipment(equipmentId);
    }

    @PostMapping("/templates")
    public ResponseEntity<PmChecklistDtos.TemplateResponse> createTemplate(
            @RequestBody PmChecklistDtos.TemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(checklistService.createTemplate(request));
    }

    @PutMapping("/templates/{id}")
    public PmChecklistDtos.TemplateResponse updateTemplate(
            @PathVariable Long id,
            @RequestBody PmChecklistDtos.TemplateRequest request) {
        return checklistService.updateTemplate(id, request);
    }

    @DeleteMapping("/templates/{id}")
    public PmChecklistDtos.TemplateResponse deactivateTemplate(@PathVariable Long id) {
        return checklistService.deactivateTemplate(id);
    }

    @PostMapping("/executions")
    public ResponseEntity<PmChecklistDtos.ExecutionResponse> startExecution(
            @RequestBody PmChecklistDtos.StartRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(checklistService.startExecution(request));
    }

    @GetMapping("/executions/{id}")
    public PmChecklistDtos.ExecutionResponse getExecution(@PathVariable Long id) {
        return checklistService.getExecution(id);
    }

    @GetMapping("/executions/by-equipment/{equipmentId}")
    public List<PmChecklistDtos.ExecutionResponse> executionsForEquipment(
            @PathVariable Long equipmentId) {
        return checklistService.executionsForEquipment(equipmentId);
    }

    @GetMapping("/executions/by-work-order/{workOrderId}")
    public List<PmChecklistDtos.ExecutionResponse> executionsForWorkOrder(
            @PathVariable Long workOrderId) {
        return checklistService.executionsForWorkOrder(workOrderId);
    }

    @PutMapping("/executions/{executionId}/steps/{stepResultId}")
    public PmChecklistDtos.ExecutionResponse recordStep(
            @PathVariable Long executionId,
            @PathVariable Long stepResultId,
            @RequestBody PmChecklistDtos.RecordRequest request) {
        return checklistService.recordStep(executionId, stepResultId, request);
    }

    @PostMapping("/executions/{executionId}/steps/{stepResultId}/corrective-work-order")
    public PmChecklistDtos.ExecutionResponse createCorrectiveWorkOrder(
            @PathVariable Long executionId,
            @PathVariable Long stepResultId) {
        return checklistService.createCorrectiveWorkOrder(executionId, stepResultId);
    }

    @PostMapping("/executions/{executionId}/complete")
    public PmChecklistDtos.ExecutionResponse completeExecution(
            @PathVariable Long executionId,
            @RequestBody(required = false) PmChecklistDtos.CompleteRequest request) {
        return checklistService.completeExecution(executionId, request);
    }
}
