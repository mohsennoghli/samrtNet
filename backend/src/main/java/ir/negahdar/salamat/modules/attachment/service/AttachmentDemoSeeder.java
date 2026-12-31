package ir.negahdar.salamat.modules.attachment.service;

import ir.negahdar.salamat.modules.attachment.model.Attachment;
import ir.negahdar.salamat.modules.attachment.model.AttachmentDocType;
import ir.negahdar.salamat.modules.attachment.model.AttachmentOwnerType;
import ir.negahdar.salamat.modules.attachment.repository.AttachmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.planned.model.PmStepOutcome;
import ir.negahdar.salamat.modules.planned.repository.PmChecklistStepResultRepository;
import ir.negahdar.salamat.modules.planned.repository.PmChecklistTemplateStepRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * نمونه نمایشی عکس و سند برای اجرای محلی (فقط وقتی
 * {@code app.attachments.demo-seed=true} است؛ پروفایل h2).
 * فایل واقعی حساس نیست: عکس و PDF همین‌جا ساخته می‌شوند تا پیش‌نمایش و
 * دانلود از همان اول قابل دیدن باشد. فقط یک بار ساخته می‌شود (نشان
 * .demo-seeded در پوشه ذخیره‌سازی) تا حذف نمونه‌ها در اجرای بعدی برنگردد.
 */
@Component
public class AttachmentDemoSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AttachmentDemoSeeder.class);

    private final AttachmentRepository attachmentRepository;
    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final PmChecklistTemplateStepRepository pmTemplateStepRepository;
    private final PmChecklistStepResultRepository pmStepResultRepository;
    private final UserRepository userRepository;
    private final Path storageRoot;
    private final boolean demoSeed;

    public AttachmentDemoSeeder(AttachmentRepository attachmentRepository,
                                EquipmentRepository equipmentRepository,
                                WorkOrderRepository workOrderRepository,
                                PmChecklistTemplateStepRepository pmTemplateStepRepository,
                                PmChecklistStepResultRepository pmStepResultRepository,
                                UserRepository userRepository,
                                @Value("${app.attachments.storage-dir:./data/attachments}") String storageDir,
                                @Value("${app.attachments.demo-seed:false}") boolean demoSeed) {
        this.attachmentRepository = attachmentRepository;
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.pmTemplateStepRepository = pmTemplateStepRepository;
        this.pmStepResultRepository = pmStepResultRepository;
        this.userRepository = userRepository;
        this.storageRoot = Path.of(storageDir).toAbsolutePath().normalize();
        this.demoSeed = demoSeed;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!demoSeed) {
            return;
        }
        seedPmChecklistPhotos();
        seedAccreditationDocs();
        try {
            Path marker = storageRoot.resolve(".demo-seeded");
            // عکس‌های نمونه چک‌لیست PM (گام ۷) جدا ساخته می‌شوند و نباید جلوی
            // نمونه عکس/سند دستگاه و دستور کار را بگیرند.
            // فقط نشان ملاک است؛ اسناد نمایشی اعتباربخشی (گام ۱۷) که
            // پیش از این ساخته می‌شوند نباید جلوی نمونه عکس/سند دستگاه
            // و دستور کار را بگیرند.
            if (Files.exists(marker)) {
                return;
            }
            var equipment = equipmentRepository.findAll().stream()
                    .min(java.util.Comparator.comparing(e -> e.getId())).orElse(null);
            var workOrder = workOrderRepository.findAll().stream()
                    .min(java.util.Comparator.comparing(w -> w.getId())).orElse(null);
            if (equipment == null) {
                return;
            }
            save(AttachmentOwnerType.EQUIPMENT, equipment.getId(), AttachmentDocType.EQUIPMENT_PHOTO,
                    "عکس نمایشی دستگاه (نمونه ساخته‌شده برای نمایش؛ عکس واقعی دستگاه را جایگزین کنید)",
                    "عکس-نمایشی-دستگاه.png", "image/png", demoPng("Negahdar Salamat", "Equipment photo (demo)"), null);
            save(AttachmentOwnerType.EQUIPMENT, equipment.getId(), AttachmentDocType.MANUAL,
                    "دفترچه راهنمای نمایشی (نمونه ساخته‌شده برای نمایش)",
                    "دفترچه-راهنمای-نمایشی.pdf", "application/pdf", demoPdf(), null);
            save(AttachmentOwnerType.EQUIPMENT, equipment.getId(), AttachmentDocType.WARRANTY,
                    "برگ گارانتی نمایشی با تاریخ انقضا (نمونه ساخته‌شده برای نمایش)",
                    "گارانتی-نمایشی.pdf", "application/pdf", demoPdf(), LocalDate.now().plusYears(1));
            if (workOrder != null) {
                save(AttachmentOwnerType.WORK_ORDER, workOrder.getId(), AttachmentDocType.AFTER_PHOTO,
                        "عکس بعد از تعمیر — نمایشی (نمونه ساخته‌شده برای نمایش)",
                        "عکس-بعد-از-تعمیر-نمایشی.png", "image/png",
                        demoPng("Negahdar Salamat", "After repair (demo)"), null);
                save(AttachmentOwnerType.WORK_ORDER, workOrder.getId(), AttachmentDocType.SERVICE_REPORT,
                        "گزارش سرویس نمایشی (نمونه ساخته‌شده برای نمایش)",
                        "گزارش-سرویس-نمایشی.pdf", "application/pdf", demoPdf(), null);
            }
            Files.createDirectories(storageRoot);
            Files.writeString(marker, "demo attachments seeded\n");
            log.info("نمونه‌های نمایشی عکس و سند ساخته شدند");
        } catch (Exception e) {
            // نمونه نمایشی نباید جلوی بالا آمدن برنامه را بگیرد.
            log.warn("ساخت نمونه نمایشی عکس و سند انجام نشد: {}", e.getMessage());
        }
    }

    /**
     * عکس راهنمای نمونه برای همه مرحله‌های قالب‌های چک‌لیست PM و عکس نتیجه
     * نمونه برای مرحله‌های عکس‌الزامی سابقه‌های نمونه (گام ۷)؛ نشان جدا
     * دارد تا روی دیتابیس موجود هم یک بار ساخته شود و حذف نمونه‌ها در
     * اجرای بعدی برنگردد. عکس واقعی راهنما را سرپرست نت جایگزین می‌کند.
     */
    private void seedPmChecklistPhotos() {
        try {
            Path marker = storageRoot.resolve(".pm-checklist-demo-seeded");
            if (Files.exists(marker)
                    || attachmentRepository.existsByOwnerType(
                            AttachmentOwnerType.PM_TEMPLATE_STEP)) {
                return;
            }
            var steps = pmTemplateStepRepository.findAll();
            if (steps.isEmpty()) {
                return;
            }
            for (var step : steps) {
                save(AttachmentOwnerType.PM_TEMPLATE_STEP, step.getId(),
                        AttachmentDocType.PM_GUIDE_PHOTO,
                        "عکس راهنمای نمایشی مرحله «" + step.getTitle()
                                + "» (نمونه ساخته‌شده برای نمایش؛ عکس واقعی راهنما را جایگزین کنید)",
                        "عکس-راهنمای-مرحله-" + step.getSortOrder() + ".png",
                        "image/png",
                        demoPng("PM Checklist", "Guide photo - step " + step.getSortOrder()),
                        null);
            }
            for (var result : pmStepResultRepository.findAll()) {
                if (result.isPhotoRequired()
                        && result.getOutcome() != PmStepOutcome.PENDING) {
                    save(AttachmentOwnerType.PM_EXECUTION_STEP, result.getId(),
                            AttachmentDocType.PM_RESULT_PHOTO,
                            "عکس نتیجه نمایشی مرحله «" + result.getTitle()
                                    + "» (نمونه ساخته‌شده برای نمایش)",
                            "عکس-نتیجه-مرحله-" + result.getSortOrder() + ".png",
                            "image/png",
                            demoPng("PM Checklist",
                                    "Result photo - step " + result.getSortOrder()),
                            null);
                }
            }
            Files.createDirectories(storageRoot);
            Files.writeString(marker, "pm checklist demo photos seeded\n");
            log.info("عکس‌های نمایشی راهنما و نتیجه چک‌لیست PM ساخته شدند");
        } catch (Exception e) {
            log.warn("ساخت عکس نمایشی چک‌لیست PM انجام نشد: {}", e.getMessage());
        }
    }

    /**
     * اسناد نمایشی بسته اعتباربخشی (گام ۱۷): گواهی کالیبراسیون چند
     * دستگاه، دفترچه و یک سند منقضی تا چک‌لیست آمادگی و فهرست اسناد و
     * دانلود zip از همان اول داده داشته باشند. نشان جدا دارد تا روی
     * دیتابیس موجود هم یک بار ساخته شود.
     */
    private void seedAccreditationDocs() {
        try {
            Path marker = storageRoot.resolve(".accreditation-demo-seeded");
            if (Files.exists(marker)) {
                return;
            }
            var equipment = equipmentRepository.findAll().stream()
                    .sorted(java.util.Comparator.comparing(e -> e.getId()))
                    .toList();
            if (equipment.isEmpty()) {
                return;
            }
            // گواهی کالیبراسیون نمایشی برای سه دستگاه اول
            for (int i = 0; i < Math.min(3, equipment.size()); i++) {
                save(AttachmentOwnerType.EQUIPMENT, equipment.get(i).getId(),
                        AttachmentDocType.CERTIFICATE,
                        "گواهی کالیبراسیون نمایشی (نمونه ساخته‌شده برای نمایش؛ گواهی واقعی را جایگزین کنید)",
                        "گواهی-کالیبراسیون-نمایشی.pdf", "application/pdf",
                        demoPdf(), LocalDate.now().plusMonths(6));
            }
            if (equipment.size() > 3) {
                save(AttachmentOwnerType.EQUIPMENT, equipment.get(3).getId(),
                        AttachmentDocType.MANUAL,
                        "دفترچه راهنمای نمایشی (نمونه ساخته‌شده برای نمایش)",
                        "دفترچه-راهنمای-نمایشی.pdf", "application/pdf",
                        demoPdf(), null);
            }
            if (equipment.size() > 5) {
                // سند منقضی نمایشی تا وضعیت «معوق» اسناد در نمونه دیده شود
                save(AttachmentOwnerType.EQUIPMENT, equipment.get(5).getId(),
                        AttachmentDocType.WARRANTY,
                        "برگ گارانتی منقضی نمایشی (نمونه ساخته‌شده برای نمایش)",
                        "گارانتی-منقضی-نمایشی.pdf", "application/pdf",
                        demoPdf(), LocalDate.now().minusDays(30));
            }
            Files.createDirectories(storageRoot);
            Files.writeString(marker, "accreditation demo docs seeded\n");
            log.info("اسناد نمایشی بسته اعتباربخشی ساخته شدند");
        } catch (Exception e) {
            log.warn("ساخت اسناد نمایشی اعتباربخشی انجام نشد: {}",
                    e.getMessage());
        }
    }

    private void save(AttachmentOwnerType ownerType, Long ownerId, AttachmentDocType docType,
                      String description, String originalName, String contentType,
                      byte[] bytes, LocalDate expiryDate) throws IOException {
        String ownerDir = switch (ownerType) {
            case EQUIPMENT -> "equipment";
            case WORK_ORDER -> "work-orders";
            case PM_TEMPLATE_STEP -> "pm-guide";
            case PM_EXECUTION_STEP -> "pm-result";
        };
        String extension = originalName.substring(originalName.lastIndexOf('.') + 1);
        String storedPath = ownerDir + "/" + ownerId + "/demo-" + java.util.UUID.randomUUID() + "." + extension;
        Path target = storageRoot.resolve(storedPath).normalize();
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);

        Attachment attachment = new Attachment();
        attachment.setOwnerType(ownerType);
        attachment.setOwnerId(ownerId);
        attachment.setDocType(docType);
        attachment.setDescription(description);
        attachment.setOriginalName(originalName);
        attachment.setStoredPath(storedPath);
        attachment.setContentType(contentType);
        attachment.setSizeBytes(bytes.length);
        attachment.setExpiryDate(expiryDate);
        userRepository.findById(1L).ifPresent(attachment::setUploadedBy);
        attachmentRepository.save(attachment);
    }

    /** عکس نمایشی ساده: پس‌زمینه آبی، قاب دستگاه و خط ضربان. */
    static byte[] demoPng(String title, String subtitle) throws IOException {
        BufferedImage image = new BufferedImage(960, 640, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(16, 74, 110));
        g.fillRect(0, 0, 960, 640);
        g.setColor(new Color(23, 107, 156));
        g.fillRect(0, 430, 960, 210);
        // قاب مانیتور
        g.setColor(Color.WHITE);
        g.fillRoundRect(280, 110, 400, 280, 24, 24);
        g.setColor(new Color(10, 40, 60));
        g.fillRoundRect(300, 130, 360, 220, 16, 16);
        // خط ضربان
        g.setColor(new Color(64, 224, 160));
        g.setStroke(new java.awt.BasicStroke(6));
        int[] xs = {320, 400, 440, 480, 520, 560, 640};
        int[] ys = {240, 240, 170, 310, 240, 240, 240};
        g.drawPolyline(xs, ys, xs.length);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 44));
        g.drawString(title, 60, 520);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 32));
        g.drawString(subtitle, 60, 575);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** PDF یک‌صفحه‌ای نمایشی با متن لاتین ساده (بدون کتابخانه بیرونی). */
    static byte[] demoPdf() {
        String content = "BT /F1 20 Tf 56 760 Td (Negahdar Salamat - demo document) Tj "
                + "0 -32 Td /F1 13 Tf (This is a generated sample file for preview and download testing.) Tj "
                + "0 -22 Td (Replace it with the real manual, warranty or service report.) Tj ET";
        String[] objects = {
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                        + "/Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
                "<< /Length " + content.length() + " >>\nstream\n" + content + "\nendstream"
        };
        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        int[] offsets = new int[objects.length + 1];
        for (int i = 0; i < objects.length; i++) {
            offsets[i + 1] = pdf.length();
            pdf.append(i + 1).append(" 0 obj\n").append(objects[i]).append("\nendobj\n");
        }
        int xref = pdf.length();
        pdf.append("xref\n0 ").append(objects.length + 1).append('\n');
        pdf.append("0000000000 65535 f \n");
        for (int i = 1; i <= objects.length; i++) {
            pdf.append(String.format("%010d 00000 n \n", offsets[i]));
        }
        pdf.append("trailer\n<< /Size ").append(objects.length + 1)
                .append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        return pdf.toString().getBytes(StandardCharsets.US_ASCII);
    }
}
