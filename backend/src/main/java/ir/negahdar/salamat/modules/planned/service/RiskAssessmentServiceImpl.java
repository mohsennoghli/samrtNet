package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.planned.model.DeviceRiskClass;
import ir.negahdar.salamat.modules.planned.model.PmIntervalType;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.model.RiskAssessment;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.planned.repository.RiskAssessmentRepository;
import ir.negahdar.salamat.modules.planned.web.RiskDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * کلاس خطر و AEM دستگاه‌ها (گام ۸).
 *
 * ارزیابی جاری هر دستگاه تازه‌ترین سطر risk_assessments آن است و هر
 * ویرایش سرپرست سطر تازه می‌سازد تا سابقه در پرونده دستگاه بماند.
 * امتیاز AEM، سطح خطر، تصمیم AEM و فاصله PM پیشنهادی فقط از
 * {@link AemScoring} می‌آیند تا محاسبه در همه‌جا (فهرست، کارت، پرونده،
 * گزارش و اکسل) یکسان و شفاف باشد. ویرایش فقط برای سرپرست نت و مدیر
 * سیستم است (مجوزهای pm:manage / work_order:manage / ADMIN).
 */
@Service
@Transactional
public class RiskAssessmentServiceImpl implements RiskAssessmentService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");

    private final EquipmentRepository equipmentRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final PmPlanRepository pmPlanRepository;
    private final WorkOrderRepository workOrderRepository;
    private final UserRepository userRepository;

    public RiskAssessmentServiceImpl(EquipmentRepository equipmentRepository,
                                     RiskAssessmentRepository riskAssessmentRepository,
                                     PmPlanRepository pmPlanRepository,
                                     WorkOrderRepository workOrderRepository,
                                     UserRepository userRepository) {
        this.equipmentRepository = equipmentRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.workOrderRepository = workOrderRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    @Override
    public List<RiskDtos.Row> list(String deviceClassFilter, String sort) {
        List<RiskDtos.Row> rows = allRows();
        if (deviceClassFilter != null && !deviceClassFilter.isBlank()) {
            if ("UNASSESSED".equalsIgnoreCase(deviceClassFilter.trim())) {
                rows = rows.stream().filter(r -> !r.assessed()).toList();
            } else {
                DeviceRiskClass wanted = parseDeviceClass(deviceClassFilter);
                rows = rows.stream()
                        .filter(r -> r.assessment() != null
                                && r.assessment().deviceRiskClass() == wanted)
                        .toList();
            }
        }
        return sorted(rows, sort);
    }

    @Transactional(readOnly = true)
    @Override
    public RiskDtos.EquipmentRisk getForEquipment(Long equipmentId) {
        Equipment equipment = findEquipment(equipmentId);
        long repairs = repairCountLast12Months(equipmentId);
        List<RiskDtos.Assessment> history = riskAssessmentRepository
                .findByEquipmentIdOrderByAssessedAtDescIdDesc(equipmentId).stream()
                .map(this::toAssessment)
                .toList();
        return new RiskDtos.EquipmentRisk(
                equipment.getId(), equipment.getCode(), equipment.getName(),
                canEdit(), repairs,
                AemScoring.suggestedFailureHistoryScore(repairs),
                toRow(equipment, latestByEquipment().get(equipmentId)),
                history);
    }

    @Override
    public RiskDtos.EquipmentRisk update(Long equipmentId, RiskDtos.Update dto) {
        requireManage();
        Equipment equipment = findEquipment(equipmentId);
        int aemScore = AemScoring.totalScore(dto.functionScore(), dto.physicalRiskScore(),
                dto.maintenanceNeedScore(), dto.failureHistoryScore());

        RiskAssessment assessment = new RiskAssessment();
        assessment.setEquipment(equipment);
        assessment.setDeviceRiskClass(dto.deviceRiskClass());
        assessment.setFunctionScore(dto.functionScore());
        assessment.setPhysicalRiskScore(dto.physicalRiskScore());
        assessment.setMaintenanceNeedScore(dto.maintenanceNeedScore());
        assessment.setFailureHistoryScore(dto.failureHistoryScore());
        assessment.setRiskScore(aemScore);
        assessment.setRiskClass(AemScoring.riskClassOf(aemScore));
        assessment.setAemDecision(AemScoring.decisionOf(aemScore, dto.deviceRiskClass()));
        assessment.setSuggestedPmIntervalDays(
                AemScoring.suggestedIntervalDays(aemScore, dto.deviceRiskClass()));
        assessment.setNote(dto.note() == null || dto.note().isBlank() ? null : dto.note().trim());
        assessment.setAssessedBy(currentUser());
        assessment.setAssessedAt(LocalDateTime.now());
        riskAssessmentRepository.save(assessment);
        return getForEquipment(equipmentId);
    }

    @Override
    public RiskDtos.ApplyPmIntervalResult applySuggestedPmInterval(Long equipmentId) {
        requireManage();
        Equipment equipment = findEquipment(equipmentId);
        RiskAssessment latest = riskAssessmentRepository
                .findFirstByEquipmentIdOrderByAssessedAtDescIdDesc(equipmentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "برای این دستگاه هنوز ارزیابی کلاس خطر و AEM ثبت نشده است؛ "
                                + "اول ارزیابی را ثبت کنید تا فاصله PM پیشنهاد شود."));
        int suggested = suggestedIntervalOf(latest);

        PmPlan plan = activeTimePlan(equipmentId);
        if (plan == null) {
            plan = new PmPlan();
            plan.setEquipment(equipment);
            plan.setCategory(equipment.getCategory());
            plan.setIntervalType(PmIntervalType.TIME);
            plan.setIntervalValue(suggested);
            plan.setNextDueDate(LocalDate.now().plusDays(suggested));
            plan.setActive(true);
            PmPlan saved = pmPlanRepository.save(plan);
            return new RiskDtos.ApplyPmIntervalResult(equipmentId, saved.getId(), true,
                    null, suggested, saved.getNextDueDate(),
                    "برنامه سرویس دوره‌ای تازه با فاصله هر " + suggested
                            + " روز ساخته شد و سررسید بعدی آن ثبت شد.");
        }
        Integer previous = plan.getIntervalValue();
        plan.setIntervalValue(suggested);
        PmPlan saved = pmPlanRepository.save(plan);
        return new RiskDtos.ApplyPmIntervalResult(equipmentId, saved.getId(), false,
                previous, suggested, saved.getNextDueDate(),
                "فاصله برنامه سرویس دوره‌ای از "
                        + (previous == null ? "—" : previous) + " روز به هر " + suggested
                        + " روز تغییر کرد؛ تاریخ سررسید بعدی دست نخورد.");
    }

    @Transactional(readOnly = true)
    @Override
    public RiskDtos.Report report() {
        List<RiskDtos.Row> rows = allRows();
        List<RiskDtos.Row> assessed = rows.stream().filter(RiskDtos.Row::assessed).toList();
        Map<String, Long> deviceClassCounts = new LinkedHashMap<>();
        for (DeviceRiskClass deviceClass : DeviceRiskClass.values()) {
            deviceClassCounts.put(deviceClass.name(), assessed.stream()
                    .filter(r -> r.assessment().deviceRiskClass() == deviceClass).count());
        }
        Map<String, Long> riskClassCounts = new LinkedHashMap<>();
        for (String key : List.of("HIGH", "MEDIUM", "LOW")) {
            riskClassCounts.put(key, assessed.stream()
                    .filter(r -> key.equals(r.assessment().riskClass())).count());
        }
        Map<String, Long> aemDecisionCounts = new LinkedHashMap<>();
        for (String key : List.of("FULL_PM", "ALTERNATIVE")) {
            aemDecisionCounts.put(key, assessed.stream()
                    .filter(r -> key.equals(r.assessment().aemDecision())).count());
        }
        Double average = assessed.isEmpty() ? null
                : Math.round(assessed.stream()
                        .mapToInt(r -> r.assessment().aemScore() == null
                                ? 0 : r.assessment().aemScore())
                        .average().orElse(0) * 10.0) / 10.0;
        List<RiskDtos.Row> highRisk = sorted(
                rows.stream().filter(RiskDtos.Row::highRisk).toList(), "aemDesc");
        return new RiskDtos.Report(
                rows.size(), assessed.size(), rows.size() - assessed.size(), average,
                deviceClassCounts, riskClassCounts, aemDecisionCounts,
                highRisk,
                highRisk.stream().filter(RiskDtos.Row::pmOverdue).toList(),
                rows.stream().filter(r -> !r.assessed()).toList());
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] reportExcel() {
        RiskDtos.Report report = report();
        List<RiskDtos.Row> all = sorted(allRows(), "aemDesc");
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            summarySheet(workbook, report);
            rowsSheet(workbook, "همه دستگاه‌ها", all);
            rowsSheet(workbook, "دستگاه‌های پرخطر", report.highRiskDevices());
            rowsSheet(workbook, "PM معوق پرخطرها", report.overduePmHighRiskDevices());
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("ساخت فایل اکسل گزارش کلاس خطر و AEM ممکن نشد", ex);
        }
    }

    @Override
    public DeviceRiskClass parseDeviceClass(String value) {
        try {
            return DeviceRiskClass.valueOf(value.trim().toUpperCase());
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "کلاس خطر نامعتبر است؛ یکی از کلاس‌های I، IIa، IIb یا III را انتخاب کنید.");
        }
    }

    // ---------- ساخت سطرها ----------

    private List<RiskDtos.Row> allRows() {
        Map<Long, RiskAssessment> latest = latestByEquipment();
        return equipmentRepository.findAll().stream()
                .map(e -> toRow(e, latest.get(e.getId())))
                .toList();
    }

    /** ارزیابی جاری هر دستگاه: تازه‌ترین سطر آن (فهرست از تازه‌ترین مرتب است). */
    private Map<Long, RiskAssessment> latestByEquipment() {
        Map<Long, RiskAssessment> latest = new LinkedHashMap<>();
        for (RiskAssessment assessment : riskAssessmentRepository
                .findAllByOrderByAssessedAtDescIdDesc()) {
            latest.putIfAbsent(assessment.getEquipment().getId(), assessment);
        }
        return latest;
    }

    private RiskDtos.Row toRow(Equipment equipment, RiskAssessment assessment) {
        PmPlan plan = activeTimePlan(equipment.getId());
        LocalDate today = LocalDate.now();
        boolean overdue = plan != null && plan.getNextDueDate() != null
                && plan.getNextDueDate().isBefore(today);
        return new RiskDtos.Row(
                equipment.getId(), equipment.getCode(), equipment.getName(),
                equipment.getCategory() == null ? null : equipment.getCategory().getName(),
                equipment.getLocation() == null ? null : equipment.getLocation().getName(),
                equipment.getResponsibleUser() == null
                        ? null : equipment.getResponsibleUser().getFullName(),
                equipment.getStatus().name(),
                assessment != null,
                assessment != null && AemScoring.isHighRisk(
                        assessment.getRiskScore(), assessment.getDeviceRiskClass()),
                assessment == null ? null : toAssessment(assessment),
                plan == null ? null : plan.getId(),
                plan == null ? null : plan.getIntervalValue(),
                plan == null ? null : plan.getNextDueDate(),
                overdue,
                overdue ? ChronoUnit.DAYS.between(plan.getNextDueDate(), today) : null);
    }

    private RiskDtos.Assessment toAssessment(RiskAssessment assessment) {
        Integer aemScore = assessment.getRiskScore();
        return new RiskDtos.Assessment(
                assessment.getId(),
                assessment.getDeviceRiskClass(),
                assessment.getDeviceRiskClass() == null
                        ? null : assessment.getDeviceRiskClass().labelFa(),
                assessment.getFunctionScore(),
                assessment.getPhysicalRiskScore(),
                assessment.getMaintenanceNeedScore(),
                assessment.getFailureHistoryScore(),
                aemScore,
                assessment.getRiskClass().name(),
                assessment.getAemDecision().name(),
                suggestedIntervalOf(assessment),
                aemScore == null ? null : AemScoring.intervalExplanationFa(
                        aemScore, assessment.getDeviceRiskClass()),
                assessment.getNote(),
                assessment.getAssessedBy() == null
                        ? null : assessment.getAssessedBy().getFullName(),
                assessment.getAssessedAt());
    }

    /** فاصله پیشنهادی ذخیره‌شده؛ برای سطرهای قدیمی از امتیاز و کلاس حساب می‌شود. */
    private int suggestedIntervalOf(RiskAssessment assessment) {
        if (assessment.getSuggestedPmIntervalDays() != null) {
            return assessment.getSuggestedPmIntervalDays();
        }
        return AemScoring.suggestedIntervalDays(
                assessment.getRiskScore() == null ? 0 : assessment.getRiskScore(),
                assessment.getDeviceRiskClass());
    }

    private List<RiskDtos.Row> sorted(List<RiskDtos.Row> rows, String sort) {
        List<RiskDtos.Row> copy = new ArrayList<>(rows);
        Comparator<RiskDtos.Row> byAemDesc = Comparator
                .comparing((RiskDtos.Row r) -> r.assessment() == null
                        || r.assessment().aemScore() == null
                        ? -1 : r.assessment().aemScore())
                .reversed()
                .thenComparing(RiskDtos.Row::equipmentCode);
        if ("aemAsc".equals(sort)) {
            copy.sort(Comparator
                    .comparing((RiskDtos.Row r) -> r.assessment() == null
                            || r.assessment().aemScore() == null
                            ? Integer.MAX_VALUE : r.assessment().aemScore())
                    .thenComparing(RiskDtos.Row::equipmentCode));
        } else if ("name".equals(sort)) {
            copy.sort(Comparator.comparing(RiskDtos.Row::equipmentName));
        } else {
            copy.sort(byAemDesc);
        }
        return copy;
    }

    private PmPlan activeTimePlan(Long equipmentId) {
        return pmPlanRepository.findByEquipmentIdOrderByIdAsc(equipmentId).stream()
                .filter(p -> p.isActive() && p.getIntervalType() == PmIntervalType.TIME)
                .findFirst()
                .orElse(null);
    }

    private long repairCountLast12Months(Long equipmentId) {
        return workOrderRepository.countByEquipmentIdAndTypeAndOpenedAtGreaterThanEqual(
                equipmentId, WorkOrderType.REPAIR, LocalDateTime.now().minusMonths(12));
    }

    private Equipment findEquipment(Long equipmentId) {
        return equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException("دستگاه یافت نشد: " + equipmentId));
    }

    // ---------- مجوز ----------

    private boolean canEdit() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(granted -> MANAGE_AUTHORITIES.contains(granted.getAuthority()));
    }

    private void requireManage() {
        if (!canEdit()) {
            throw new ForbiddenException(
                    "ویرایش کلاس خطر و AEM فقط برای سرپرست نت و مدیر سیستم است.");
        }
    }

    private User currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof AppUserDetails principal) {
            return userRepository.findById(principal.getUserId()).orElse(null);
        }
        return null;
    }

    // ---------- اکسل ----------

    private void summarySheet(Workbook workbook, RiskDtos.Report report) {
        Sheet sheet = workbook.createSheet("خلاصه گزارش");
        sheet.setRightToLeft(true);
        sheet.setColumnWidth(0, 42 * 256);
        sheet.setColumnWidth(1, 22 * 256);
        CellStyle header = headerStyle(workbook);
        int r = 0;
        r = summaryRow(sheet, r, "گزارش کلاس خطر و AEM دستگاه‌ها", null, header);
        r = summaryRow(sheet, r, "تاریخ گزارش (میلادی)", LocalDate.now().toString(), null);
        r = summaryRow(sheet, r, "کل دستگاه‌ها", report.equipmentTotal(), null);
        r = summaryRow(sheet, r, "دستگاه‌های ارزیابی‌شده", report.assessedTotal(), null);
        r = summaryRow(sheet, r, "دستگاه‌های بدون ارزیابی", report.unassessedTotal(), null);
        r = summaryRow(sheet, r, "میانگین امتیاز AEM",
                report.averageAemScore() == null ? "—" : report.averageAemScore(), null);
        r++;
        r = summaryRow(sheet, r, "توزیع کلاس خطر دستگاه", "تعداد", header);
        for (DeviceRiskClass deviceClass : DeviceRiskClass.values()) {
            r = summaryRow(sheet, r, deviceClass.labelFa(),
                    report.deviceClassCounts().getOrDefault(deviceClass.name(), 0L), null);
        }
        r++;
        r = summaryRow(sheet, r, "توزیع سطح خطر AEM", "تعداد", header);
        r = summaryRow(sheet, r, "بالا (AEM هفتاد به بالا)",
                report.riskClassCounts().getOrDefault("HIGH", 0L), null);
        r = summaryRow(sheet, r, "متوسط (AEM چهل تا شصت‌ونه)",
                report.riskClassCounts().getOrDefault("MEDIUM", 0L), null);
        r = summaryRow(sheet, r, "کم (AEM زیر چهل)",
                report.riskClassCounts().getOrDefault("LOW", 0L), null);
        r++;
        r = summaryRow(sheet, r, "تصمیم AEM", "تعداد", header);
        r = summaryRow(sheet, r, "PM کامل طبق سازنده",
                report.aemDecisionCounts().getOrDefault("FULL_PM", 0L), null);
        r = summaryRow(sheet, r, "راهبرد جایگزین (بازرسی و آزمون عملکرد)",
                report.aemDecisionCounts().getOrDefault("ALTERNATIVE", 0L), null);
        r++;
        r = summaryRow(sheet, r, "دستگاه‌های پرخطر (AEM هفتاد به بالا یا کلاس III)",
                report.highRiskDevices().size(), null);
        summaryRow(sheet, r, "PM معوق دستگاه‌های پرخطر",
                report.overduePmHighRiskDevices().size(), null);
    }

    private int summaryRow(Sheet sheet, int index, String label, Object value, CellStyle style) {
        Row row = sheet.createRow(index);
        Cell labelCell = row.createCell(0);
        labelCell.setCellValue(label);
        if (style != null) {
            labelCell.setCellStyle(style);
        }
        if (value != null) {
            Cell valueCell = row.createCell(1);
            if (value instanceof Number number) {
                valueCell.setCellValue(number.doubleValue());
            } else {
                valueCell.setCellValue(String.valueOf(value));
            }
            if (style != null) {
                valueCell.setCellStyle(style);
            }
        }
        return index + 1;
    }

    private void rowsSheet(Workbook workbook, String title, List<RiskDtos.Row> rows) {
        Sheet sheet = workbook.createSheet(title);
        sheet.setRightToLeft(true);
        String[] headers = {
                "کد دستگاه", "نام دستگاه", "دسته", "محل استقرار", "مسئول دستگاه",
                "کلاس خطر دستگاه", "کارکرد (از ۳۰)", "خطر فیزیکی (از ۲۵)",
                "نیاز نگهداری (از ۲۵)", "سابقه خرابی (از ۲۰)", "امتیاز AEM (از ۱۰۰)",
                "سطح خطر AEM", "تصمیم AEM", "فاصله PM پیشنهادی (روز)",
                "فاصله PM فعلی (روز)", "سررسید PM بعدی", "PM معوق؟", "روزهای تأخیر PM",
                "ارزیابی‌کننده", "توضیح ارزیابی"};
        int[] widths = {14, 30, 18, 18, 18, 16, 13, 15, 16, 16, 16, 13, 24, 18, 16, 16, 11, 14, 18, 34};
        CellStyle header = headerStyle(workbook);
        CellStyle wrap = workbook.createCellStyle();
        wrap.setWrapText(true);
        wrap.setVerticalAlignment(VerticalAlignment.TOP);
        Row headerRow = sheet.createRow(0);
        for (int c = 0; c < headers.length; c++) {
            Cell cell = headerRow.createCell(c);
            cell.setCellValue(headers[c]);
            cell.setCellStyle(header);
            sheet.setColumnWidth(c, widths[c] * 256);
        }
        sheet.createFreezePane(0, 1);
        for (int i = 0; i < rows.size(); i++) {
            RiskDtos.Row item = rows.get(i);
            RiskDtos.Assessment a = item.assessment();
            Row row = sheet.createRow(i + 1);
            Object[] values = {
                    item.equipmentCode(), item.equipmentName(), item.categoryName(),
                    item.locationName(), item.responsibleUserName(),
                    a == null ? "بدون ارزیابی" : a.deviceRiskClassLabel(),
                    a == null ? null : a.functionScore(),
                    a == null ? null : a.physicalRiskScore(),
                    a == null ? null : a.maintenanceNeedScore(),
                    a == null ? null : a.failureHistoryScore(),
                    a == null ? null : a.aemScore(),
                    a == null ? null : riskClassLabelFa(a.riskClass()),
                    a == null ? null : aemDecisionLabelFa(a.aemDecision()),
                    a == null ? null : a.suggestedPmIntervalDays(),
                    item.currentPmIntervalDays(),
                    item.nextPmDueDate() == null ? null : item.nextPmDueDate().toString(),
                    item.pmOverdue() ? "بله" : "خیر",
                    item.pmOverdueDays(),
                    a == null ? null : a.assessedByName(),
                    a == null ? null : a.note()};
            for (int c = 0; c < values.length; c++) {
                Cell cell = row.createCell(c);
                Object value = values[c];
                if (value instanceof Number number) {
                    cell.setCellValue(number.doubleValue());
                } else if (value != null) {
                    cell.setCellValue(String.valueOf(value));
                }
                if (c == values.length - 1) {
                    cell.setCellStyle(wrap);
                }
            }
        }
        if (rows.isEmpty()) {
            sheet.createRow(1).createCell(0).setCellValue("موردی وجود ندارد.");
        }
    }

    private CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.TEAL.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        return style;
    }

    static String riskClassLabelFa(String riskClass) {
        return switch (riskClass == null ? "" : riskClass) {
            case "HIGH" -> "بالا";
            case "MEDIUM" -> "متوسط";
            case "LOW" -> "کم";
            default -> riskClass;
        };
    }

    static String aemDecisionLabelFa(String decision) {
        return switch (decision == null ? "" : decision) {
            case "FULL_PM" -> "PM کامل طبق سازنده";
            case "ALTERNATIVE" -> "راهبرد جایگزین";
            default -> decision;
        };
    }
}
