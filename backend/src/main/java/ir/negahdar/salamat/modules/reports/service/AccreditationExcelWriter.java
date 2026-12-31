package ir.negahdar.salamat.modules.reports.service;

import ir.negahdar.salamat.modules.reports.web.ReportDtos;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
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
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * خروجی اکسل راست‌چین چندشیتی بسته اسناد اعتباربخشی (گام ۱۷): شیت
 * خلاصه و شاخص‌ها، چک‌لیست آمادگی، تعریف شاخص‌ها و بعد جدول کامل هر
 * بخش (شناسنامه، PM، کالیبراسیون، کلاس خطر/AEM، فراخوان، قرارداد و
 * گارانتی، دستور کار و تأیید بخش، اسناد پیوست، پیدا‌نشده/UTL/اسقاط و
 * کاربران و مسئولان). همه شیت‌ها راست‌به‌چپ‌اند و سربرگ بیمارستان و
 * بازه شمسی و تاریخ تولید روی شیت خلاصه است.
 */
final class AccreditationExcelWriter {

    private AccreditationExcelWriter() {
    }

    static byte[] write(ReportDtos.Pack pack) {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);
            CellStyle title = titleStyle(workbook);
            CellStyle wrap = wrapStyle(workbook);
            writeSummary(workbook, header, title, wrap, pack);
            writeChecklist(workbook, header, wrap, pack);
            writeDefinitions(workbook, header, wrap, pack);
            for (ReportDtos.SheetData sheet : pack.sheets()) {
                writeSheet(workbook, header, wrap, sheet);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("ساخت فایل اکسل ممکن نشد.", ex);
        }
    }

    private static void writeSummary(Workbook workbook, CellStyle header,
                                     CellStyle title, CellStyle wrap,
                                     ReportDtos.Pack pack) {
        Sheet sheet = sheet(workbook, "خلاصه و شاخص‌ها");
        int r = 0;
        r = mergedTitle(sheet, r, title,
                "بسته اسناد اعتباربخشی — " + pack.settings().hospitalName());
        r = writeRow(sheet, r, null, "واحد", pack.settings().unitName());
        r = writeRow(sheet, r, null, "بازه گزارش (شمسی)",
                pack.fromJalali() + " تا " + pack.toJalali());
        r = writeRow(sheet, r, null, "تاریخ تولید گزارش (شمسی)",
                pack.generatedJalali());
        r = writeRow(sheet, r, null, "بخش",
                pack.locationName() == null ? "همه بخش‌ها"
                        : pack.locationName());
        r = writeRow(sheet, r, null, "دسته دستگاه",
                pack.categoryName() == null ? "همه دسته‌ها"
                        : pack.categoryName());
        r = writeRow(sheet, r, null, "درصد آمادگی چک‌لیست",
                pack.readinessPct() + "٪");
        r++;
        r = writeRow(sheet, r, header, "شاخص", "مقدار", "تعریف");
        for (ReportDtos.Indicator indicator : pack.indicators()) {
            r = writeRow(sheet, r, wrap, indicator.label(),
                    indicator.value(), indicator.definition());
        }
        r++;
        r = writeRow(sheet, r, header, "توضیح و محدودیت داده", "", "");
        for (String note : pack.notes()) {
            r = writeRow(sheet, r, wrap, note, "", "");
        }
        widths(sheet, 42, 22, 90);
    }

    private static void writeChecklist(Workbook workbook, CellStyle header,
                                       CellStyle wrap,
                                       ReportDtos.Pack pack) {
        Sheet sheet = sheet(workbook, "چک‌لیست آمادگی");
        int r = writeRow(sheet, 0, header, "مورد", "وضعیت", "کل", "سالم",
                "مسئله‌دار", "معوق", "توضیح", "نمونه مسئله‌ها");
        for (ReportDtos.ChecklistItem item : pack.checklist()) {
            r = writeRow(sheet, r, wrap, item.title(),
                    statusLabel(item.status()), item.total(),
                    item.okCount(), item.issueCount(), item.overdueCount(),
                    item.detail(), String.join("؛ ", item.samples()));
        }
        widths(sheet, 34, 14, 10, 10, 12, 10, 70, 70);
    }

    private static void writeDefinitions(Workbook workbook,
                                         CellStyle header, CellStyle wrap,
                                         ReportDtos.Pack pack) {
        Sheet sheet = sheet(workbook, "تعریف شاخص‌ها");
        int r = writeRow(sheet, 0, header, "شاخص", "تعریف");
        for (ReportDtos.Indicator indicator : pack.indicators()) {
            r = writeRow(sheet, r, wrap, indicator.label(),
                    indicator.definition());
        }
        for (String note : pack.notes()) {
            r = writeRow(sheet, r, wrap, "محدودیت داده", note);
        }
        widths(sheet, 42, 110);
    }

    private static void writeSheet(Workbook workbook, CellStyle header,
                                   CellStyle wrap,
                                   ReportDtos.SheetData data) {
        Sheet sheet = sheet(workbook, data.title());
        int r = writeRow(sheet, 0, header,
                data.headers().toArray(new Object[0]));
        for (List<String> row : data.rows()) {
            r = writeRow(sheet, r, wrap, row.toArray(new Object[0]));
        }
        sheet.createFreezePane(0, 1);
        autoSize(sheet, data.headers().size());
    }

    static String statusLabel(String status) {
        return switch (status) {
            case "COMPLETE" -> "کامل";
            case "OVERDUE" -> "معوق";
            default -> "ناقص";
        };
    }

    private static Sheet sheet(Workbook workbook, String title) {
        Sheet sheet = workbook.createSheet(title);
        sheet.setRightToLeft(true);
        return sheet;
    }

    private static int mergedTitle(Sheet sheet, int r, CellStyle style,
                                   String text) {
        Row row = sheet.createRow(r);
        Cell cell = row.createCell(0);
        cell.setCellValue(text);
        cell.setCellStyle(style);
        sheet.addMergedRegion(new CellRangeAddress(r, r, 0, 2));
        row.setHeightInPoints(28);
        return r + 1;
    }

    private static CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontName("Tahoma");
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        return style;
    }

    private static CellStyle titleStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 15);
        font.setFontName("Tahoma");
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private static CellStyle wrapStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setFontName("Tahoma");
        style.setFont(font);
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private static int writeRow(Sheet sheet, int rowIndex, CellStyle style,
                                Object... values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object value = values[i];
            if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(value == null ? "" : value.toString());
            }
            if (style != null) {
                cell.setCellStyle(style);
            }
        }
        return rowIndex + 1;
    }

    private static void widths(Sheet sheet, int... chars) {
        for (int i = 0; i < chars.length; i++) {
            sheet.setColumnWidth(i, chars[i] * 256);
        }
    }

    private static void autoSize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.autoSizeColumn(i);
            if (sheet.getColumnWidth(i) > 14000) {
                sheet.setColumnWidth(i, 14000);
            }
            if (sheet.getColumnWidth(i) < 3200) {
                sheet.setColumnWidth(i, 3200);
            }
        }
    }
}
