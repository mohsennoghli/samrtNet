package ir.negahdar.salamat.modules.planned.web;

import ir.negahdar.salamat.modules.planned.service.PmPlanService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** فهرست برنامه‌های سرویس دوره‌ای (PM) */
@RestController
@RequestMapping("/api/pm-plans")
public class PmPlanController {

    private final PmPlanService pmPlanService;

    public PmPlanController(PmPlanService pmPlanService) {
        this.pmPlanService = pmPlanService;
    }

    @GetMapping
    public List<PmPlanDtos.Response> listAll() {
        return pmPlanService.listAll();
    }
}
