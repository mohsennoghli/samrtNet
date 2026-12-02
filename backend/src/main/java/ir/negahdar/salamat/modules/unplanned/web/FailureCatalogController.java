package ir.negahdar.salamat.modules.unplanned.web;

import ir.negahdar.salamat.modules.unplanned.service.FailureCatalogService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** کاتالوگ خرابی پزشکی: سیستم‌ها با حالت‌ها و علت‌های تو در تو */
@RestController
@RequestMapping("/api/failure-catalog")
public class FailureCatalogController {

    private final FailureCatalogService failureCatalogService;

    public FailureCatalogController(FailureCatalogService failureCatalogService) {
        this.failureCatalogService = failureCatalogService;
    }

    @GetMapping("/systems")
    public List<FailureCatalogDtos.SystemDto> getSystems() {
        return failureCatalogService.getSystems();
    }
}
