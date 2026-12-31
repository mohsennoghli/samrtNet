package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.modules.planned.model.AemDecision;
import ir.negahdar.salamat.modules.planned.model.DeviceRiskClass;
import ir.negahdar.salamat.modules.planned.model.RiskClass;

/**
 * محاسبه شفاف امتیاز AEM (Alternative Equipment Maintenance) و پیشنهاد
 * فاصله PM. امتیاز AEM جمع چهار عامل است و هر عامل سقف مشخص دارد تا
 * سرپرست دقیقاً ببیند عدد از کجا آمده و خودش آن‌ها را ویرایش کند:
 *
 * <ul>
 *   <li>کارکرد دستگاه: ۰ تا ۳۰ (پشتیبانی حیات بالاترین)</li>
 *   <li>خطر فیزیکی: ۰ تا ۲۵ (برق، فشار، تشعشع، گرما…)</li>
 *   <li>نیاز نگهداری: ۰ تا ۲۵ (پیچیدگی و حساسیت به سرویس دوره‌ای)</li>
 *   <li>سابقه خرابی: ۰ تا ۲۰ (از دستور کارهای تعمیری ۱۲ ماه گذشته پیشنهاد می‌شود)</li>
 * </ul>
 *
 * جمع = ۰ تا ۱۰۰. سطح خطر AEM: ۷۰ به بالا «بالا»، ۴۰ تا ۶۹ «متوسط»،
 * زیر ۴۰ «کم». تصمیم AEM: امتیاز ۵۰ به بالا یا کلاس III یعنی PM کامل
 * طبق سازنده؛ پایین‌تر یعنی راهبرد جایگزین (بازرسی و آزمون عملکرد).
 *
 * فاصله PM پیشنهادی از امتیاز AEM می‌آید و با سقف کلاس خطر محدود می‌شود:
 * AEM ۸۰+ ← ۳۰ روز، ۶۵ تا ۷۹ ← ۹۰ روز، ۵۰ تا ۶۴ ← ۱۸۰ روز،
 * زیر ۵۰ ← ۳۶۵ روز؛ سقف کلاس III نود روز و IIb صد و هشتاد روز است.
 */
public final class AemScoring {

    public static final int MAX_FUNCTION = 30;
    public static final int MAX_PHYSICAL_RISK = 25;
    public static final int MAX_MAINTENANCE_NEED = 25;
    public static final int MAX_FAILURE_HISTORY = 20;

    /** امتیاز AEM از این آستانه به بالا «پرخطر» شمرده می‌شود. */
    public static final int HIGH_RISK_THRESHOLD = 70;

    private AemScoring() {
    }

    /** جمع چهار عامل؛ همان عددی که در ستون risk_score نگه داشته می‌شود. */
    public static int totalScore(int functionScore, int physicalRiskScore,
                                 int maintenanceNeedScore, int failureHistoryScore) {
        return functionScore + physicalRiskScore + maintenanceNeedScore + failureHistoryScore;
    }

    public static RiskClass riskClassOf(int aemScore) {
        if (aemScore >= HIGH_RISK_THRESHOLD) {
            return RiskClass.HIGH;
        }
        if (aemScore >= 40) {
            return RiskClass.MEDIUM;
        }
        return RiskClass.LOW;
    }

    public static AemDecision decisionOf(int aemScore, DeviceRiskClass deviceClass) {
        if (aemScore >= 50 || deviceClass == DeviceRiskClass.CLASS_III) {
            return AemDecision.FULL_PM;
        }
        return AemDecision.ALTERNATIVE;
    }

    /** فاصله پایه PM فقط از روی امتیاز AEM، پیش از سقف کلاس خطر. */
    public static int baseIntervalDays(int aemScore) {
        if (aemScore >= 80) {
            return 30;
        }
        if (aemScore >= 65) {
            return 90;
        }
        if (aemScore >= 50) {
            return 180;
        }
        return 365;
    }

    /** فاصله PM پیشنهادی نهایی: کمینه فاصله پایه AEM و سقف کلاس خطر. */
    public static int suggestedIntervalDays(int aemScore, DeviceRiskClass deviceClass) {
        int base = baseIntervalDays(aemScore);
        if (deviceClass == null) {
            return base;
        }
        return Math.min(base, deviceClass.maxPmIntervalDays());
    }

    /** توضیح فارسی و شفاف پیشنهاد فاصله، برای نمایش کنار عدد. */
    public static String intervalExplanationFa(int aemScore, DeviceRiskClass deviceClass) {
        int base = baseIntervalDays(aemScore);
        String band = aemScore >= 80 ? "۸۰ به بالا"
                : aemScore >= 65 ? "۶۵ تا ۷۹"
                : aemScore >= 50 ? "۵۰ تا ۶۴" : "زیر ۵۰";
        StringBuilder text = new StringBuilder()
                .append("امتیاز AEM در بازه ").append(band)
                .append(" است، پس فاصله پایه PM هر ").append(base).append(" روز");
        if (deviceClass != null) {
            text.append("؛ سقف ").append(deviceClass.labelFa())
                    .append(" هر ").append(deviceClass.maxPmIntervalDays()).append(" روز است");
        }
        text.append("؛ پیشنهاد نهایی: هر ")
                .append(suggestedIntervalDays(aemScore, deviceClass)).append(" روز.");
        return text.toString();
    }

    /**
     * پیشنهاد امتیاز سابقه خرابی از تعداد دستور کار تعمیری ۱۲ ماه گذشته:
     * صفر خرابی ← ۰، یک ← ۵، دو ← ۱۰، سه ← ۱۵، چهار و بیشتر ← ۲۰.
     * سرپرست می‌تواند عدد دیگری بگذارد؛ این فقط پیشنهاد خودکار است.
     */
    public static int suggestedFailureHistoryScore(long repairWorkOrdersLast12Months) {
        if (repairWorkOrdersLast12Months <= 0) {
            return 0;
        }
        return (int) Math.min(MAX_FAILURE_HISTORY, repairWorkOrdersLast12Months * 5);
    }

    /** دستگاه پرخطر برای گزارش: امتیاز AEM بالا یا کلاس III. */
    public static boolean isHighRisk(Integer aemScore, DeviceRiskClass deviceClass) {
        return (aemScore != null && aemScore >= HIGH_RISK_THRESHOLD)
                || deviceClass == DeviceRiskClass.CLASS_III;
    }
}
