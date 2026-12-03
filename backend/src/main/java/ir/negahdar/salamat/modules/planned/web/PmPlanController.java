package ir.negahdar.salamat.modules.planned.web;

import ir.negahdar.salamat.modules.planned.service.PmPlanService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** فهرست برنامه‌های سرویس دوره‌ای (PM) و ساخت دستور کار از برنامه‌های سررسیدشده */
@RestController
@RequestMapping("/api/pm-plans")
public class PmPlanController {

    private final PmPlanService pmPlanService;

    public PmPlanController(PmPlanService pmPlanService) {
        this.pmPlanService = pmPlanService;
    }

    @GetMapping
    public List<PmPlanDtos.Response> listAll(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (from == null && to == null) {
            return pmPlanService.listAll();
        }
        return pmPlanService.listInRange(from, to);
    }

    @PostMapping("/generate-due-work-orders")
    public PmPlanDtos.GenerateResult generateDueWorkOrders() {
        return new PmPlanDtos.GenerateResult(pmPlanService.generateDueWorkOrders());
    }
}
