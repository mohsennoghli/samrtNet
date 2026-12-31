package ir.negahdar.salamat.modules.reports.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import ir.negahdar.salamat.modules.reports.web.ReportDtos;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * خروجی PDF فارسی راست‌چین و چاپ‌پذیر بسته اسناد اعتباربخشی (گام ۱۷):
 * صفحه اول سربرگ بیمارستان/واحد و بازه شمسی و تاریخ تولید و درصد
 * آمادگی، بعد شاخص‌های بازرس با تعریف، چک‌لیست آمادگی و جدول کامل هر
 * بخش. فونت وزیرمتن (OFL، کنار همین فایل در resources/fonts) داخل PDF
 * جاسازی می‌شود تا روی هر سیستمی درست دیده و چاپ شود؛ همه جدول‌ها
 * راست‌به‌چپ‌اند، سرستون در هر صفحه تکرار می‌شود و سربرگ و شماره
 * صفحه روی همه صفحه‌ها هست.
 */
final class AccreditationPdfWriter {

    private static final Color HEADER_BG = new Color(27, 42, 74);
    private static final Color SUB_BG = new Color(232, 238, 245);
    private static final Color ALERT_BG = new Color(253, 237, 236);
    private static final Color OK_BG = new Color(234, 248, 238);
    private static final Color WARN_BG = new Color(254, 249, 231);

    private AccreditationPdfWriter() {
    }

    static byte[] write(ReportDtos.Pack pack) {
        try {
            BaseFont regular = loadFont("/fonts/Vazirmatn-Regular.ttf");
            BaseFont bold = loadFont("/fonts/Vazirmatn-Bold.ttf");
            Fonts fonts = new Fonts(regular, bold);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4.rotate(), 36, 36,
                    54, 42);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new HeaderFooter(pack, fonts));
            document.open();
            document.addTitle("بسته اسناد اعتباربخشی — "
                    + pack.settings().hospitalName());
            cover(document, fonts, pack);
            indicators(document, fonts, pack);
            checklist(document, fonts, pack);
            for (ReportDtos.SheetData sheet : pack.sheets()) {
                sheetTable(document, fonts, sheet);
            }
            notes(document, fonts, pack);
            document.close();
            return out.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("ساخت فایل PDF ممکن نشد.", ex);
        }
    }

    private record Fonts(BaseFont regular, BaseFont bold) {
        Font title() {
            return new Font(bold, 20, Font.NORMAL, HEADER_BG);
        }

        Font heading() {
            return new Font(bold, 13, Font.NORMAL, HEADER_BG);
        }

        Font body() {
            return new Font(regular, 10);
        }

        Font bodyBold() {
            return new Font(bold, 10);
        }

        Font cell() {
            return new Font(regular, 8.5f);
        }

        Font cellBold() {
            return new Font(bold, 8.5f, Font.NORMAL, Color.WHITE);
        }

        Font small() {
            return new Font(regular, 8, Font.NORMAL, Color.DARK_GRAY);
        }
    }

    private static BaseFont loadFont(String resource) throws IOException,
            DocumentException {
        try (InputStream in = AccreditationPdfWriter.class
                .getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("فونت PDF پیدا نشد: " + resource);
            }
            return BaseFont.createFont(resource, BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED, true, in.readAllBytes(), null);
        }
    }

    private static void cover(Document document, Fonts fonts,
                              ReportDtos.Pack pack)
            throws DocumentException {
        document.add(right("بسته اسناد اعتباربخشی", fonts.title(), 10));
        document.add(right(pack.settings().hospitalName(),
                new Font(fonts.bold(), 15), 4));
        document.add(right(pack.settings().unitName(), fonts.bodyBold(), 14));

        PdfPTable meta = rtlTable(2, new float[]{1, 3});
        metaRow(meta, fonts, "بازه گزارش (شمسی)",
                pack.fromJalali() + " تا " + pack.toJalali());
        metaRow(meta, fonts, "تاریخ تولید گزارش (شمسی)",
                pack.generatedJalali());
        metaRow(meta, fonts, "بخش",
                pack.locationName() == null ? "همه بخش‌ها"
                        : pack.locationName());
        metaRow(meta, fonts, "دسته دستگاه",
                pack.categoryName() == null ? "همه دسته‌ها"
                        : pack.categoryName());
        metaRow(meta, fonts, "درصد آمادگی چک‌لیست",
                fa(pack.readinessPct()) + "٪ از موردهای چک‌لیست کامل‌اند");
        document.add(meta);
        document.add(right(
                "این بسته در لحظه از داده ثبت‌شده در سامانه نگهدار سلامت "
                        + "تولید شده است؛ فعالیت‌های دوره با بازه بالا و "
                        + "وضعیت جاری (معوق‌ها و پوشش‌ها) همین لحظه سنجیده "
                        + "شده‌اند. تعریف هر شاخص کنار خودش آمده است.",
                fonts.body(), 6));
    }

    private static void indicators(Document document, Fonts fonts,
                                   ReportDtos.Pack pack)
            throws DocumentException {
        document.add(right("خلاصه شاخص‌ها برای بازرس", fonts.heading(), 8));
        PdfPTable table = rtlTable(3, new float[]{2, 1, 5});
        headerRow(table, fonts, "شاخص", "مقدار", "تعریف");
        for (ReportDtos.Indicator indicator : pack.indicators()) {
            Color bg = indicator.alert() ? ALERT_BG : null;
            cell(table, fonts, indicator.label(), bg);
            cell(table, fonts, indicator.value(), bg);
            cell(table, fonts, indicator.definition(), bg);
        }
        document.add(table);
    }

    private static void checklist(Document document, Fonts fonts,
                                  ReportDtos.Pack pack)
            throws DocumentException {
        document.add(right("چک‌لیست آمادگی اعتباربخشی", fonts.heading(), 8));
        PdfPTable table = rtlTable(6, new float[]{3, 1, 1, 1, 5, 5});
        headerRow(table, fonts, "مورد", "وضعیت", "سالم از کل", "معوق",
                "توضیح", "نمونه مسئله‌ها");
        for (ReportDtos.ChecklistItem item : pack.checklist()) {
            Color bg = switch (item.status()) {
                case "COMPLETE" -> OK_BG;
                case "OVERDUE" -> ALERT_BG;
                default -> WARN_BG;
            };
            cell(table, fonts, item.title(), bg);
            cell(table, fonts,
                    AccreditationExcelWriter.statusLabel(item.status()), bg);
            cell(table, fonts,
                    fa(item.okCount()) + " از " + fa(item.total()), bg);
            cell(table, fonts, fa(item.overdueCount()), bg);
            cell(table, fonts, item.detail(), bg);
            cell(table, fonts, String.join("؛ ", item.samples()), bg);
        }
        document.add(table);
    }

    private static void sheetTable(Document document, Fonts fonts,
                                   ReportDtos.SheetData sheet)
            throws DocumentException {
        document.add(right(sheet.title() + " (" + fa(sheet.rows().size())
                + " ردیف)", fonts.heading(), 8));
        if (sheet.rows().isEmpty()) {
            document.add(right("ردیفی در این بخش ثبت نشده است.",
                    fonts.body(), 4));
            return;
        }
        int columns = sheet.headers().size();
        float[] widths = new float[columns];
        java.util.Arrays.fill(widths, 1f);
        PdfPTable table = rtlTable(columns, widths);
        headerRow(table, fonts, sheet.headers().toArray(new String[0]));
        for (List<String> row : sheet.rows()) {
            for (int i = 0; i < columns; i++) {
                cell(table, fonts, i < row.size() ? row.get(i) : "", null);
            }
        }
        document.add(table);
    }

    private static void notes(Document document, Fonts fonts,
                              ReportDtos.Pack pack)
            throws DocumentException {
        document.add(right("توضیح و محدودیت داده", fonts.heading(), 8));
        for (String note : pack.notes()) {
            document.add(right("• " + note, fonts.body(), 3));
        }
    }

    // ---------- ساخت جدول راست‌به‌چپ ----------

    private static PdfPTable rtlTable(int columns, float[] widths)
            throws DocumentException {
        PdfPTable table = new PdfPTable(columns);
        table.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        float sum = 0;
        for (float width : widths) {
            sum += width;
        }
        float[] absolute = new float[columns];
        for (int i = 0; i < columns; i++) {
            // OpenPDF در جدول راست‌به‌چپ ترتیب عرض‌ها را برعکس می‌خواند؛
            // وارونه می‌دهیم تا ستون اول (راست‌ترین) همان عرض خواسته شود.
            // عرض قابل چاپ A4 افقی با حاشیه‌های سند: ۷۷۰ پوینت
            absolute[i] = 770f * widths[columns - 1 - i] / sum;
        }
        table.setTotalWidth(absolute);
        table.setLockedWidth(true);
        table.setHeaderRows(1);
        table.setSpacingAfter(14);
        return table;
    }

    private static void headerRow(PdfPTable table, Fonts fonts,
                                  String... values) {
        for (String value : values) {
            PdfPCell cell = new PdfPCell(
                    new Phrase(value, fonts.cellBold()));
            cell.setBackgroundColor(HEADER_BG);
            cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            cell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private static void cell(PdfPTable table, Fonts fonts, String value,
                             Color background) {
        PdfPCell cell = new PdfPCell(new Phrase(
                value == null ? "" : value, fonts.cell()));
        if (background != null) {
            cell.setBackgroundColor(background);
        }
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        cell.setPadding(4);
        table.addCell(cell);
    }

    private static void metaRow(PdfPTable table, Fonts fonts, String label,
                                String value) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, fonts.bodyBold()));
        labelCell.setBackgroundColor(SUB_BG);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        labelCell.setPadding(6);
        table.addCell(labelCell);
        PdfPCell valueCell = new PdfPCell(new Phrase(value, fonts.body()));
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valueCell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        valueCell.setPadding(6);
        table.addCell(valueCell);
    }

    private static PdfPTable right(String text, Font font, float after)
            throws DocumentException {
        PdfPTable table = new PdfPTable(1);
        table.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        table.setTotalWidth(new float[]{770f});
        table.setLockedWidth(true);
        table.setSpacingAfter(after);
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        cell.setPadding(0);
        table.addCell(cell);
        return table;
    }

    /** ارقام لاتین عدد را فارسی می‌کند؛ کدهای دستگاه دست نمی‌خورند. */
    private static String fa(Object value) {
        String text = value instanceof Double number
                ? (number == Math.rint(number)
                        ? String.valueOf(number.longValue())
                        : String.valueOf(number))
                : String.valueOf(value);
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            out.append(c >= '0' && c <= '9'
                    ? (char) ('۰' + (c - '0')) : c);
        }
        return out.toString();
    }

    /** سربرگ بیمارستان/واحد و شماره صفحه روی همه صفحه‌ها. */
    private static final class HeaderFooter extends PdfPageEventHelper {

        private final ReportDtos.Pack pack;
        private final Fonts fonts;

        HeaderFooter(ReportDtos.Pack pack, Fonts fonts) {
            this.pack = pack;
            this.fonts = fonts;
        }


        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            Rectangle page = document.getPageSize();
            canvas.saveState();
            canvas.setColorStroke(new Color(201, 162, 39));
            canvas.setLineWidth(1.2f);
            canvas.moveTo(document.left(), page.getHeight() - 42);
            canvas.lineTo(document.right(), page.getHeight() - 42);
            canvas.stroke();
            canvas.restoreState();

            rtlText(canvas, pack.settings().hospitalName() + " · "
                            + pack.settings().unitName(), fonts.small(),
                    document.left() + 110, document.right(),
                    page.getHeight() - 36, Element.ALIGN_RIGHT);
            com.lowagie.text.pdf.ColumnText.showTextAligned(canvas,
                    Element.ALIGN_LEFT,
                    new Phrase(pack.generatedJalali(), fonts.small()),
                    document.left(), page.getHeight() - 36, 0);

            rtlText(canvas, "صفحه " + fa(writer.getPageNumber()),
                    fonts.small(), page.getWidth() / 2 - 60,
                    page.getWidth() / 2 + 60, 26, Element.ALIGN_CENTER);
        }


        private void rtlText(PdfContentByte canvas, String text, Font font,
                             float left, float right, float y,
                             int alignment) {
            com.lowagie.text.pdf.ColumnText column =
                    new com.lowagie.text.pdf.ColumnText(canvas);
            column.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
            column.setSimpleColumn(left, y - 4, right, y + 12);
            column.setAlignment(alignment);
            column.addText(new Phrase(text, font));
            try {
                column.go();
            } catch (DocumentException ignored) {
                // سربرگ/پاصفحه نباید ساخت PDF را متوقف کند.
            }
        }
    }
}
