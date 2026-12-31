package ir.negahdar.salamat.modules.prediction.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * بررسی روزانه الگوی خرابی هم‌مدل‌ها و دستگاه‌های پرخطر (گام ۱۹)
 * ساعت ۸ صبح؛ دوره خنک‌سازی تنظیمات از هشدار تکراری جلوگیری
 * می‌کند و خطای بررسی نباید برنامه را از کار بیندازد.
 */
@Component
public class PredictionAlertScheduler {

    private static final Logger LOG =
            LoggerFactory.getLogger(PredictionAlertScheduler.class);

    private final PredictionService predictionService;

    public PredictionAlertScheduler(
            PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @Scheduled(cron = "${app.prediction.cron:0 0 8 * * *}")
    public void scanDaily() {
        try {
            predictionService.scanAlerts(false);
        } catch (Exception e) {
            LOG.warn("بررسی روزانه هشدار پیش‌بینی خرابی ناموفق بود", e);
        }
    }
}
