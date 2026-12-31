package ir.negahdar.salamat.modules.lifecycle.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * قرارداد API تعمیر در برابر تعویض و بازسازی (گام ۱۵). همه مبالغ
 * تومان‌اند و نسبت‌ها درصد (یک رقم اعشار).
 */
public final class LifecycleDtos {

    private LifecycleDtos() {
    }

    public record LocationOption(Long id, String name) {
    }

    public record RecommendationOption(String value, String label) {
    }

    public record Options(List<LocationOption> locations,
                          List<RecommendationOption> recommendations,
                          List<String> riskClasses) {
    }

    /** آمار پیشنهادها روی همه دستگاه‌ها (بدون فیلتر). */
    public record Stats(int equipmentTotal, int continueRepair,
                        int overhaul, int replace, int scrap,
                        int candidates, BigDecimal accumulatedCostTotal,
                        BigDecimal last12CostTotal,
                        BigDecimal replacementBudget,
                        int decisionsTotal, int withoutPurchasePrice,
                        int withoutReplacementCost,
                        int withoutExpectedLife) {
    }

    /** تصمیم ثبت‌شده مدیر برای دستگاه. */
    public record DecisionItem(Long id, String decision,
                               String decisionLabel,
                               String suggestedDecision,
                               String suggestedDecisionLabel, String reason,
                               String decidedByName,
                               LocalDateTime decidedAt) {
    }

    /**
     * ردیف محاسبه یک دستگاه: قیمت خرید و جایگزینی، سن و عمر
     * باقی‌مانده، هزینه انباشته به تفکیک قطعه/اجرت/قرارداد، هزینه
     * ۱۲ ماه اخیر، خرابی و روند و زمان خواب، شاخص‌ها و پیشنهاد با
     * دلیل‌های قابل مشاهده و آخرین تصمیم مدیر.
     */
    public record Row(Long equipmentId, String code, String name,
                      String manufacturerName, String model,
                      Long locationId, String locationName,
                      String status, String statusLabel,
                      LocalDate purchaseDate, BigDecimal purchasePrice,
                      Integer expectedLifeYears,
                      BigDecimal replacementCost, Double ageYears,
                      Double remainingLifeYears, BigDecimal partsCost,
                      BigDecimal laborCost, BigDecimal contractCost,
                      BigDecimal accumulatedCost, BigDecimal last12Cost,
                      BigDecimal last12PartsCost,
                      BigDecimal last12LaborCost,
                      BigDecimal last12ContractCost,
                      BigDecimal ratioPurchasePct,
                      BigDecimal ratioReplacementPct,
                      BigDecimal last12RatioPct, int failuresTotal,
                      int failures12, int failuresPrev12, String trendLabel,
                      BigDecimal downtimeHours,
                      BigDecimal downtime12Hours, String riskClass,
                      String riskClassLabel, Integer aemScore,
                      boolean warrantyActive, LocalDate warrantyEnd,
                      boolean activeContract, List<String> lowStockParts,
                      int sameModelCount, String recommendation,
                      String recommendationLabel, int priorityScore,
                      List<String> reasons, String explanation,
                      DecisionItem latestDecision) {
    }

    /** سهم قرارداد سرویس در هزینه دستگاه. */
    public record ContractShare(String contractNo, String title,
                                String vendorName, String status, String statusLabel,
                                LocalDate startDate, LocalDate endDate,
                                BigDecimal shareAmount,
                                BigDecimal last12ShareAmount) {
    }

    /** دستور کار تعمیری با اجرت و هزینه قطعاتش، برای جزئیات محاسبه. */
    public record RepairCost(String woNo, String statusLabel,
                             LocalDateTime openedAt,
                             BigDecimal laborCost, BigDecimal partsCost,
                             BigDecimal downtimeHours) {
    }

    /** جزئیات محاسبه یک دستگاه با سابقه تصمیم‌ها. */
    public record Detail(Row row, List<ContractShare> contractShares,
                         List<RepairCost> repairCosts,
                         List<DecisionItem> decisions) {
    }

    public record Report(Stats stats, List<Row> rows) {
    }

    /** ویرایش قیمت خرید، عمر مفید و قیمت جایگزینی (سرپرست/مدیر). */
    public record SettingsRequest(
            @DecimalMin(value = "0", message = "قیمت خرید نمی‌تواند منفی باشد")
            BigDecimal purchasePrice,
            @Min(value = 1, message = "عمر مفید باید دست‌کم یک سال باشد")
            Integer expectedLifeYears,
            @DecimalMin(value = "0",
                    message = "قیمت جایگزینی نمی‌تواند منفی باشد")
            BigDecimal replacementCost) {
    }

    /** ثبت تصمیم مدیر؛ دلیل الزامی است. */
    public record DecisionRequest(
            @NotBlank(message = "تصمیم را انتخاب کنید") String decision,
            @NotBlank(message = "دلیل تصمیم را بنویسید") String reason) {
    }
}
