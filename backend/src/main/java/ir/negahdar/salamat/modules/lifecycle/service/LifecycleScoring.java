package ir.negahdar.salamat.modules.lifecycle.service;

import ir.negahdar.salamat.modules.lifecycle.model.LifecycleDecisionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * محاسبه شفاف تعمیر در برابر تعویض و بازسازی (گام ۱۵).
 *
 * شاخص اصلی دو نسبت است: هزینه انباشته تعمیر (قطعات خالص از برگشت +
 * اجرت ثبت‌شده دستور کارها + سهم قرارداد سرویس) به قیمت خرید و به
 * قیمت جایگزینی تخمینی. پیشنهاد از قواعد روشن زیر می‌آید و دلیل هر
 * قاعده‌ای که برقرار شده کنار عدد به فارسی نوشته می‌شود تا مدیر
 * ببیند پیشنهاد از کجا آمده است:
 *
 * <ul>
 *   <li>اسقاط‌شده یا UTL: اسقاط/خروج از سرویس (هماهنگ با گام ۱۲).</li>
 *   <li>دستگاه غیرحیاتی (کلاس I/IIa یا AEM زیر ۵۰) که دست‌کم دو سال
 *       از عمر مفیدش گذشته و هزینه انباشته‌اش به نصف قیمت جایگزینی
 *       رسیده: اسقاط، چون تعویض هم‌رده‌اش توجیه ندارد.</li>
 *   <li>تعویض: هزینه انباشته ۸۰٪ قیمت جایگزینی یا هزینه ۱۲ ماه اخیر
 *       ۴۰٪ آن، یا پایان عمر مفید همراه هزینه ۳۵٪ یا خرابی تکراری، یا
 *       حداکثر یک سال عمر باقی‌مانده همراه هزینه ۳۵٪، یا حداکثر دو
 *       سال عمر باقی‌مانده همراه هزینه ۴۵٪ و دست‌کم سه خرابی در
 *       ۱۲ ماه اخیر.</li>
 *   <li>بازسازی/اورهال: هزینه انباشته ۳۵٪ تا ۸۰٪ قیمت جایگزینی با
 *       دست‌کم یک سال عمر باقی‌مانده، یا خرابی تکراری (سه خرابی در
 *       ۱۲ ماه) در نیمه دوم عمر مفید، یا زمان خواب بالا.</li>
 *   <li>در غیر این صورت ادامه تعمیر؛ گارانتی یا قرارداد فعال هم به
 *       ادامه تعمیر وزن می‌دهد، مگر هزینه به مرز تعویض رسیده باشد.</li>
 * </ul>
 */
public final class LifecycleScoring {

    private LifecycleScoring() {
    }

    /** ورودی محاسبه یک دستگاه؛ همه مبالغ تومان‌اند. */
    public record Input(
            String status,
            Double ageYears,
            Integer expectedLifeYears,
            BigDecimal purchasePrice,
            BigDecimal replacementCost,
            BigDecimal accumulatedCost,
            BigDecimal last12Cost,
            int failuresTotal,
            int failures12,
            int failuresPrev12,
            BigDecimal downtime12Hours,
            String deviceRiskClass,
            Integer aemScore,
            boolean warrantyActive,
            boolean activeContract,
            List<String> lowStockPartNames,
            int sameModelCount) {
    }

    /** نتیجه محاسبه: عمر باقی‌مانده، نسبت‌ها، پیشنهاد و دلیل‌ها. */
    public record Result(
            Double remainingLifeYears,
            BigDecimal ratioPurchasePct,
            BigDecimal ratioReplacementPct,
            BigDecimal last12RatioPct,
            String trendLabel,
            LifecycleDecisionType recommendation,
            int priorityScore,
            List<String> reasons,
            String explanation) {
    }

    public static Result evaluate(Input in) {
        Double remaining = in.ageYears() == null
                || in.expectedLifeYears() == null ? null
                : round1(in.expectedLifeYears() - in.ageYears());
        BigDecimal ratioPurchase = pct(in.accumulatedCost(),
                in.purchasePrice());
        BigDecimal ratioReplacement = pct(in.accumulatedCost(),
                in.replacementCost());
        BigDecimal last12Ratio = pct(in.last12Cost(), in.replacementCost());
        double ratio = ratioReplacement == null ? 0
                : ratioReplacement.doubleValue() / 100.0;
        double last12 = last12Ratio == null ? 0
                : last12Ratio.doubleValue() / 100.0;
        double ageShare = in.ageYears() == null
                || in.expectedLifeYears() == null
                || in.expectedLifeYears() == 0 ? 0
                : in.ageYears() / in.expectedLifeYears();
        boolean critical = "CLASS_III".equals(in.deviceRiskClass())
                || "CLASS_IIB".equals(in.deviceRiskClass())
                || (in.aemScore() != null && in.aemScore() >= 70);
        boolean lowCriticality = !critical
                && (in.aemScore() == null || in.aemScore() < 50);
        boolean scarceParts = in.lowStockPartNames() != null
                && !in.lowStockPartNames().isEmpty();

        List<String> reasons = new ArrayList<>();
        if (in.ageYears() != null && in.expectedLifeYears() != null) {
            reasons.add("سن دستگاه " + fa1(in.ageYears()) + " سال از عمر "
                    + "مفید " + fa(in.expectedLifeYears()) + " ساله است؛ "
                    + (remaining != null && remaining < 0
                            ? fa1(-remaining) + " سال از پایان عمر مفید گذشته است."
                            : fa1(remaining) + " سال عمر باقی مانده است."));
        } else {
            reasons.add("تاریخ خرید یا عمر مفید ثبت نشده است؛ سن و عمر "
                    + "باقی‌مانده در پیشنهاد حساب نشد.");
        }
        if (ratioReplacement != null) {
            reasons.add("هزینه انباشته تعمیر " + faPct(ratioReplacement)
                    + " قیمت جایگزینی تخمینی است"
                    + (ratioPurchase != null
                            ? " و " + faPct(ratioPurchase) + " قیمت خرید."
                            : "."));
        } else {
            reasons.add("قیمت جایگزینی تخمینی ثبت نشده است؛ نسبت هزینه "
                    + "به جایگزینی حساب نشد.");
        }
        if (last12Ratio != null && in.last12Cost() != null
                && in.last12Cost().signum() > 0) {
            reasons.add("هزینه ۱۲ ماه اخیر به‌تنهایی "
                    + faPct(last12Ratio) + " قیمت جایگزینی است.");
        }
        reasons.add("خرابی ثبت‌شده: " + fa(in.failuresTotal())
                + " مورد در کل، " + fa(in.failures12())
                + " مورد در ۱۲ ماه اخیر و " + fa(in.failuresPrev12())
                + " مورد در ۱۲ ماه پیش از آن (روند "
                + trendLabel(in.failures12(), in.failuresPrev12()) + ").");
        if (in.downtime12Hours() != null
                && in.downtime12Hours().signum() > 0) {
            reasons.add("زمان خواب ثبت‌شده در ۱۲ ماه اخیر "
                    + fa(in.downtime12Hours().stripTrailingZeros()
                            .toPlainString()) + " ساعت است.");
        }
        if (in.deviceRiskClass() != null || in.aemScore() != null) {
            reasons.add("کلاس خطر " + riskClassLabel(in.deviceRiskClass())
                    + (in.aemScore() != null
                            ? " و امتیاز AEM " + fa(in.aemScore()) : "")
                    + (critical
                            ? "؛ دستگاه حیاتی است و خواب آن پرهزینه است."
                            : " است."));
        }
        if (in.warrantyActive()) {
            reasons.add("گارانتی دستگاه هنوز فعال است؛ تعمیر فعلاً هزینه "
                    + "مستقیم کمی دارد.");
        } else if (in.activeContract()) {
            reasons.add("قرارداد سرویس فعال دارد؛ هزینه تعمیر تا پایان "
                    + "قرارداد پوشش دارد.");
        } else {
            reasons.add("گارانتی و قرارداد سرویس فعال ندارد؛ هزینه تعمیر "
                    + "مستقیم بر عهده بیمارستان است.");
        }
        if (scarceParts) {
            reasons.add("قطعه مرتبط زیر حداقل موجودی است: "
                    + String.join("، ", in.lowStockPartNames())
                    + "؛ تأمین قطعه ریسک خواب دستگاه را بالا می‌برد.");
        }
        if (in.sameModelCount() > 1) {
            reasons.add(fa(in.sameModelCount())
                    + " دستگاه هم‌مدل در سامانه هست؛ تصمیم روی این "
                    + "دستگاه روی بقیه هم اثر می‌گذارد.");
        }

        LifecycleDecisionType recommendation;
        if ("SCRAPPED".equals(in.status())) {
            recommendation = LifecycleDecisionType.SCRAP;
            reasons.add("دستگاه قبلاً اسقاط و از دارایی حذف شده است "
                    + "(گام ۱۲)؛ پیشنهاد همان خروج از سرویس است.");
        } else if ("UNABLE_TO_LOCATE".equals(in.status())) {
            recommendation = LifecycleDecisionType.SCRAP;
            reasons.add("دستگاه UTL است و پیدا نشده؛ مسیر اسقاط و حذف "
                    + "از دارایی در گردش کار گام ۱۲ پیگیری می‌شود.");
        } else if (remaining != null && remaining <= -2 && ratio >= 0.5
                && lowCriticality) {
            recommendation = LifecycleDecisionType.SCRAP;
            reasons.add("دستگاه غیرحیاتی بیش از دو سال از عمر مفیدش "
                    + "گذشته و هزینه انباشته‌اش به نصف قیمت جایگزینی "
                    + "رسیده؛ اسقاط و خروج از سرویس از تعمیر و تعویض "
                    + "به‌صرفه‌تر است.");
        } else if (ratio >= 0.8 || last12 >= 0.4
                || (remaining != null && remaining <= 0
                        && (ratio >= 0.35 || in.failures12() >= 3))
                || (remaining != null && remaining <= 1 && ratio >= 0.35)
                || (remaining != null && remaining <= 2 && ratio >= 0.45
                        && in.failures12() >= 3)) {
            recommendation = LifecycleDecisionType.REPLACE;
            reasons.add("هزینه تعمیر به مرز قیمت جایگزینی رسیده یا عمر "
                    + "مفید تمام شده و خرابی تکرار می‌شود؛ خرید دستگاه "
                    + "تازه از ادامه تعمیر به‌صرفه‌تر است.");
        } else if ((ratio >= 0.35 && (remaining == null || remaining >= 1))
                || (in.failures12() >= 3 && ageShare >= 0.5)
                || (in.downtime12Hours() != null
                        && in.downtime12Hours()
                                .compareTo(BigDecimal.valueOf(72)) >= 0
                        && ageShare >= 0.5)) {
            recommendation = LifecycleDecisionType.OVERHAUL;
            reasons.add("هزینه و خرابی بالا رفته ولی هنوز عمر باقی‌مانده "
                    + "هست؛ بازسازی/اورهال اساسی عمر دستگاه را برمی‌گرداند "
                    + "و از تعویض ارزان‌تر است.");
        } else {
            recommendation = LifecycleDecisionType.CONTINUE_REPAIR;
            reasons.add("هزینه انباشته نسبت به قیمت جایگزینی پایین است "
                    + "و عمر باقی‌مانده دارد؛ ادامه تعمیر و نگهداری "
                    + "پیشگیرانه کافی است.");
        }
        if ("MISSING".equals(in.status())) {
            reasons.add("دستگاه فعلاً پیدا نشده و در حال جستجو است "
                    + "(گام ۱۲)؛ پیشنهاد بعد از پیدا شدن دوباره بررسی شود.");
        }

        int priority = priorityScore(recommendation, ratio, last12,
                remaining, in.failures12(), critical, scarceParts);
        String explanation = "شاخص تعمیر/تعویض یعنی هزینه انباشته تعمیر "
                + "(قطعات خالص از برگشت + اجرت دستور کارها + سهم قرارداد "
                + "سرویس) تقسیم بر قیمت جایگزینی تخمینی"
                + (ratioReplacement != null
                        ? "؛ برای این دستگاه " + faPct(ratioReplacement)
                                + " است"
                        : "")
                + ". هرچه این نسبت و سن و خرابی ۱۲ ماه اخیر بالاتر باشد، "
                + "پیشنهاد از ادامه تعمیر به بازسازی و تعویض می‌رود.";
        return new Result(remaining, ratioPurchase, ratioReplacement,
                last12Ratio,
                trendLabel(in.failures12(), in.failuresPrev12()),
                recommendation, priority, List.copyOf(reasons),
                explanation);
    }

    private static int priorityScore(LifecycleDecisionType recommendation,
                                     double ratio, double last12,
                                     Double remaining, int failures12,
                                     boolean critical,
                                     boolean scarceParts) {
        int base = switch (recommendation) {
            case REPLACE -> 70;
            case SCRAP -> 65;
            case OVERHAUL -> 45;
            case CONTINUE_REPAIR -> 10;
        };
        double score = base + Math.min(15, ratio * 15)
                + Math.min(5, last12 * 10)
                + Math.min(5, failures12)
                + (remaining != null && remaining <= 0 ? 5
                        : remaining != null && remaining <= 2 ? 3 : 0)
                + (critical ? 3 : 0) + (scarceParts ? 2 : 0);
        return (int) Math.min(100, Math.round(score));
    }

    static String trendLabel(int failures12, int failuresPrev12) {
        if (failures12 > failuresPrev12) {
            return "افزایشی";
        }
        if (failures12 < failuresPrev12) {
            return "کاهشی";
        }
        return failures12 == 0 ? "بدون خرابی" : "ثابت";
    }

    private static String riskClassLabel(String deviceRiskClass) {
        if (deviceRiskClass == null) {
            return "ثبت‌نشده";
        }
        return switch (deviceRiskClass) {
            case "CLASS_I" -> "I";
            case "CLASS_IIA" -> "IIa";
            case "CLASS_IIB" -> "IIb";
            case "CLASS_III" -> "III";
            default -> deviceRiskClass;
        };
    }

    private static BigDecimal pct(BigDecimal part, BigDecimal whole) {
        if (part == null || whole == null || whole.signum() <= 0) {
            return null;
        }
        return part.multiply(BigDecimal.valueOf(100))
                .divide(whole, 1, RoundingMode.HALF_UP);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static String fa(Object value) {
        return toFaDigits(String.valueOf(value));
    }

    private static String fa1(Double value) {
        if (value == null) {
            return "—";
        }
        return toFaDigits(String.format("%.1f", value).replace('.', '٫'));
    }

    private static String faPct(BigDecimal pct) {
        return toFaDigits(pct.stripTrailingZeros().toPlainString()
                .replace('.', '٫')) + "٪";
    }

    private static String toFaDigits(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            out.append(c >= '0' && c <= '9'
                    ? (char) ('۰' + (c - '0')) : c);
        }
        return out.toString();
    }
}
