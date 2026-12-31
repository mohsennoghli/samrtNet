package ir.negahdar.salamat.modules.prediction.service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * امتیاز خطر خرابی یک دستگاه (گام ۱۹) از عامل‌های شفاف، ۰ تا ۱۰۰.
 * مدل آموخته‌شده نیست و ادعای دقت ندارد: قاعده‌محور است تا روی
 * داده واقعی خود برنامه و با داده کم هم صادق بماند (عامل نامشخص
 * صفر می‌گیرد و در جزئیات «داده کافی نیست» گفته می‌شود).
 *
 * <p>قواعد دقیقاً همان {@code failure_risk} در ai-service پایتون
 * است؛ جاوا ویژگی‌ها را از داده واقعی حساب و برای پایتون
 * می‌فرستد و اگر پایتون خاموش بود با همین کلاس خودش حساب
 * می‌کند (fallback). تست هر دو طرف یکسان‌اند.</p>
 *
 * <p>عامل‌ها و سقف‌ها: سن/عمر ۱۵، تعداد و روند خرابی ۲۵، MTBF
 * پانزده، تازگی آخرین خرابی ۱۰، PM معوق/نزدیک ۱۵، کلاس خطر و
 * AEM ده، هزینه ۱۲ ماه اخیر ۵، خرابی تکراری هم‌مدل‌ها ۵.</p>
 */
public final class FailureRiskScoring {

    private FailureRiskScoring() {
    }

    /** ویژگی‌های یک دستگاه که از داده واقعی برنامه حساب شده‌اند. */
    public record Features(
            Long equipmentId,
            Double ageRatio,
            int failures12,
            int failuresPrev12,
            Double mtbfDays,
            Integer daysSinceLastFailure,
            boolean hasActivePmPlan,
            Integer pmOverdueDays,
            Integer pmDueInDays,
            Integer aemScore,
            String deviceRiskClass,
            Double costRatio12,
            int sameModelFailures90,
            int repeatCauseCount12) {
    }

    /** امتیاز عامل‌ها به ترتیب ثابت نمایش. */
    public static final Map<String, Integer> FACTOR_MAX =
            new LinkedHashMap<>();

    static {
        FACTOR_MAX.put("AGE", 15);
        FACTOR_MAX.put("FAILURES", 25);
        FACTOR_MAX.put("MTBF", 15);
        FACTOR_MAX.put("RECENCY", 10);
        FACTOR_MAX.put("PM", 15);
        FACTOR_MAX.put("RISK_CLASS", 10);
        FACTOR_MAX.put("COST", 5);
        FACTOR_MAX.put("SAME_MODEL", 5);
    }

    public static Map<String, Integer> factorPoints(Features f) {
        Map<String, Integer> points = new LinkedHashMap<>();
        points.put("AGE", agePoints(f.ageRatio()));
        points.put("FAILURES", failurePoints(f.failures12(),
                f.failuresPrev12()));
        points.put("MTBF", mtbfPoints(f.mtbfDays()));
        points.put("RECENCY", recencyPoints(f.daysSinceLastFailure()));
        points.put("PM", pmPoints(f));
        points.put("RISK_CLASS", riskPoints(f.aemScore(),
                f.deviceRiskClass()));
        points.put("COST", costPoints(f.costRatio12()));
        points.put("SAME_MODEL", sameModelPoints(
                f.sameModelFailures90(), f.repeatCauseCount12()));
        return points;
    }

    public static int score(Map<String, Integer> points) {
        int sum = points.values().stream().mapToInt(Integer::intValue)
                .sum();
        return Math.min(Math.max(sum, 0), 100);
    }

    /** سطح خطر از روی آستانه‌های تنظیمات. */
    public static String levelOf(int score, int critical, int high,
                                 int medium) {
        if (score >= critical) {
            return "CRITICAL";
        }
        if (score >= high) {
            return "HIGH";
        }
        if (score >= medium) {
            return "MEDIUM";
        }
        return "LOW";
    }

    public static String levelLabelFa(String level) {
        return switch (level == null ? "" : level) {
            case "CRITICAL" -> "بحرانی";
            case "HIGH" -> "بالا";
            case "MEDIUM" -> "متوسط";
            default -> "کم";
        };
    }

    private static int agePoints(Double ageRatio) {
        if (ageRatio == null) {
            return 0;
        }
        if (ageRatio >= 1) {
            return 15;
        }
        if (ageRatio >= 0.85) {
            return 12;
        }
        if (ageRatio >= 0.7) {
            return 9;
        }
        if (ageRatio >= 0.5) {
            return 5;
        }
        if (ageRatio >= 0.3) {
            return 2;
        }
        return 0;
    }

    private static int failurePoints(int failures12, int failuresPrev12) {
        int points = Math.min(Math.max(failures12, 0) * 5, 25);
        if (failures12 >= 2 && failures12 > failuresPrev12) {
            points = Math.min(points + 3, 25);
        }
        return points;
    }

    private static int mtbfPoints(Double mtbfDays) {
        if (mtbfDays == null) {
            return 0;
        }
        if (mtbfDays < 30) {
            return 15;
        }
        if (mtbfDays < 60) {
            return 12;
        }
        if (mtbfDays < 90) {
            return 9;
        }
        if (mtbfDays < 180) {
            return 5;
        }
        if (mtbfDays < 365) {
            return 2;
        }
        return 0;
    }

    private static int recencyPoints(Integer daysSinceLastFailure) {
        if (daysSinceLastFailure == null) {
            return 0;
        }
        if (daysSinceLastFailure <= 30) {
            return 10;
        }
        if (daysSinceLastFailure <= 90) {
            return 7;
        }
        if (daysSinceLastFailure <= 180) {
            return 4;
        }
        if (daysSinceLastFailure <= 365) {
            return 2;
        }
        return 0;
    }

    private static int pmPoints(Features f) {
        if (!f.hasActivePmPlan()) {
            return 8;
        }
        Integer overdue = f.pmOverdueDays();
        if (overdue != null && overdue > 90) {
            return 15;
        }
        if (overdue != null && overdue > 30) {
            return 12;
        }
        if (overdue != null && overdue > 0) {
            return 9;
        }
        if (f.pmDueInDays() != null && f.pmDueInDays() <= 30) {
            return 5;
        }
        return 0;
    }

    private static int riskPoints(Integer aemScore,
                                  String deviceRiskClass) {
        int points;
        if (aemScore == null) {
            points = 0;
        } else if (aemScore >= 80) {
            points = 10;
        } else if (aemScore >= 65) {
            points = 8;
        } else if (aemScore >= 50) {
            points = 6;
        } else if (aemScore >= 40) {
            points = 3;
        } else {
            points = 1;
        }
        if ("CLASS_III".equals(deviceRiskClass)) {
            points = Math.max(points, 8);
        } else if ("CLASS_IIB".equals(deviceRiskClass)) {
            points = Math.max(points, 5);
        }
        return points;
    }

    private static int costPoints(Double costRatio12) {
        if (costRatio12 == null || costRatio12 <= 0) {
            return 0;
        }
        if (costRatio12 >= 0.4) {
            return 5;
        }
        if (costRatio12 >= 0.25) {
            return 4;
        }
        if (costRatio12 >= 0.1) {
            return 2;
        }
        return 1;
    }

    private static int sameModelPoints(int groupFailures90,
                                       int repeatCauseCount12) {
        int points;
        if (groupFailures90 >= 3) {
            points = 5;
        } else if (groupFailures90 == 2) {
            points = 4;
        } else if (groupFailures90 == 1) {
            points = 2;
        } else {
            points = 0;
        }
        if (repeatCauseCount12 >= 2) {
            points = Math.min(points + 2, 5);
        }
        return points;
    }
}
