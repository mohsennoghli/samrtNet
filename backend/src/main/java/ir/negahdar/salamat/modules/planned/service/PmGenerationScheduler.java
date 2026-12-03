package ir.negahdar.salamat.modules.planned.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** هر روز ساعت ۶ صبح از برنامه‌های PM سررسیدشده دستور کار می‌سازد. */
@Component
public class PmGenerationScheduler {

    private static final Logger log = LoggerFactory.getLogger(PmGenerationScheduler.class);

    private final PmPlanService pmPlanService;

    public PmGenerationScheduler(PmPlanService pmPlanService) {
        this.pmPlanService = pmPlanService;
    }

    @Scheduled(cron = "0 0 6 * * *")
    public void generateDueWorkOrders() {
        int created = pmPlanService.generateDueWorkOrders();
        log.info("PM work-order generation finished: {} work order(s) created", created);
    }
}
