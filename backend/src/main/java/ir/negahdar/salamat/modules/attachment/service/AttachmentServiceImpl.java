package ir.negahdar.salamat.modules.attachment.service;

import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.attachment.model.Attachment;
import ir.negahdar.salamat.modules.attachment.model.AttachmentDocType;
import ir.negahdar.salamat.modules.attachment.model.AttachmentOwnerType;
import ir.negahdar.salamat.modules.attachment.repository.AttachmentRepository;
import ir.negahdar.salamat.modules.attachment.web.AttachmentDtos;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.planned.repository.PmChecklistStepResultRepository;
import ir.negahdar.salamat.modules.planned.repository.PmChecklistTemplateStepRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * آپلود/دانلود/حذف عکس و سند دستگاه و دستور کار.
 *
 * <p>فایل روی دیسک سرور در پوشه قابل تنظیم
 * ({@code app.attachments.storage-dir} / متغیر محیطی ATTACHMENT_STORAGE_DIR)
 * با نام تصادفی ذخیره می‌شود و متادیتا در جدول attachments می‌نشیند.
 * نوع مجاز هم با پسوند و هم با امضای ابتدای فایل سنجیده می‌شود تا فایل
 * اجرایی با پسوند جعلی (مثلاً exe با نام jpg) وارد نشود.
 *
 * <p>دسترسی: آپلود برای مدیر سیستم، سرپرست نت و تکنسین؛ حذف فقط مدیر
 * سیستم و سرپرست نت (مجوزهای equipment:write / work_order:manage).
 */
@Service
public class AttachmentServiceImpl implements AttachmentService {

    /** پسوند مجاز ← نوع محتوایی که برای دانلود/پیش‌نمایش برگردانده می‌شود. */
    static final Map<String, String> ALLOWED = Map.ofEntries(
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("png", "image/png"),
            Map.entry("webp", "image/webp"),
            Map.entry("gif", "image/gif"),
            Map.entry("pdf", "application/pdf"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("txt", "text/plain; charset=UTF-8"),
            Map.entry("csv", "text/csv; charset=UTF-8"));

    private static final Set<String> UPLOAD_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "equipment:write", "work_order:manage", "work_order:execute");
    private static final Set<String> DELETE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "equipment:write", "work_order:manage");
    /** عکس راهنمای مرحله قالب چک‌لیست PM را فقط سرپرست نت/مدیر می‌گذارد (گام ۷). */
    private static final Set<String> GUIDE_PHOTO_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");

    private final AttachmentRepository attachmentRepository;
    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final PmChecklistTemplateStepRepository pmTemplateStepRepository;
    private final PmChecklistStepResultRepository pmStepResultRepository;
    private final UserRepository userRepository;
    private final Path storageRoot;
    private final long maxSizeBytes;

    public AttachmentServiceImpl(AttachmentRepository attachmentRepository,
                                 EquipmentRepository equipmentRepository,
                                 WorkOrderRepository workOrderRepository,
                                 PmChecklistTemplateStepRepository pmTemplateStepRepository,
                                 PmChecklistStepResultRepository pmStepResultRepository,
                                 UserRepository userRepository,
                                 @Value("${app.attachments.storage-dir:./data/attachments}") String storageDir,
                                 @Value("${app.attachments.max-size-bytes:10485760}") long maxSizeBytes) {
        this.attachmentRepository = attachmentRepository;
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.pmTemplateStepRepository = pmTemplateStepRepository;
        this.pmStepResultRepository = pmStepResultRepository;
        this.userRepository = userRepository;
        this.storageRoot = Path.of(storageDir).toAbsolutePath().normalize();
        this.maxSizeBytes = maxSizeBytes;
    }

    @Override
    @Transactional(readOnly = true)
    public AttachmentDtos.Listing list(AttachmentOwnerType ownerType, Long ownerId) {
        requireOwner(ownerType, ownerId);
        boolean canDelete = hasAny(DELETE_AUTHORITIES);
        List<AttachmentDtos.Item> items = attachmentRepository
                .findByOwnerTypeAndOwnerIdOrderByUploadedAtDescIdDesc(ownerType, ownerId)
                .stream().map(a -> toItem(a, canDelete)).toList();
        return new AttachmentDtos.Listing(items, canUpload(ownerType), canDelete,
                maxSizeBytes, ALLOWED.keySet().stream().sorted().toList());
    }

    @Override
    @Transactional
    public AttachmentDtos.Item upload(AttachmentOwnerType ownerType, Long ownerId,
                                      AttachmentDocType docType, String description,
                                      LocalDate expiryDate, MultipartFile file) {
        if (!canUpload(ownerType)) {
            throw new ForbiddenException(ownerType == AttachmentOwnerType.PM_TEMPLATE_STEP
                    ? "عکس راهنمای مرحله چک‌لیست PM را فقط سرپرست نت یا مدیر سیستم می‌تواند بگذارد"
                    : "نقش شما اجازه آپلود عکس و سند ندارد");
        }
        requireOwner(ownerType, ownerId);
        if (docType == null) {
            throw new IllegalArgumentException("نوع سند را انتخاب کنید");
        }
        if (ownerType == AttachmentOwnerType.PM_TEMPLATE_STEP
                && docType != AttachmentDocType.PM_GUIDE_PHOTO) {
            throw new IllegalArgumentException("برای مرحله قالب چک‌لیست PM فقط عکس راهنما بارگذاری می‌شود");
        }
        if (ownerType == AttachmentOwnerType.PM_EXECUTION_STEP
                && docType != AttachmentDocType.PM_RESULT_PHOTO) {
            throw new IllegalArgumentException("برای نتیجه مرحله چک‌لیست PM فقط عکس نتیجه بارگذاری می‌شود");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("فایلی انتخاب نشده است؛ یک عکس یا سند انتخاب کنید");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new IllegalArgumentException("حجم فایل بیشتر از سقف مجاز است؛ حداکثر حجم هر فایل "
                    + humanSize(maxSizeBytes) + " است");
        }
        String originalName = cleanOriginalName(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        String contentType = ALLOWED.get(extension);
        if (contentType == null) {
            throw new IllegalArgumentException("نوع فایل «." + extension + "» مجاز نیست؛ "
                    + "فقط عکس (jpg، png، webp، gif) و سند (pdf، doc، docx، xls، xlsx، ppt، pptx، txt، csv) "
                    + "می‌توانید بارگذاری کنید");
        }
        byte[] head = readHead(file);
        if (!signatureMatches(extension, head)) {
            throw new IllegalArgumentException("محتوای فایل با پسوند «." + extension
                    + "» هم‌خوان نیست؛ فایل سالم و واقعی بارگذاری کنید");
        }
        String cleanDescription = description == null ? null : description.trim();
        if (cleanDescription != null && cleanDescription.length() > 1000) {
            throw new IllegalArgumentException("توضیح سند حداکثر ۱۰۰۰ نویسه می‌تواند باشد");
        }

        String ownerDir = switch (ownerType) {
            case EQUIPMENT -> "equipment";
            case WORK_ORDER -> "work-orders";
            case PM_TEMPLATE_STEP -> "pm-guide";
            case PM_EXECUTION_STEP -> "pm-result";
        };
        String storedPath = ownerDir + "/" + ownerId + "/" + UUID.randomUUID() + "." + extension;
        Path target = resolveStored(storedPath);
        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (IOException e) {
            throw new IllegalStateException("ذخیره فایل روی سرور انجام نشد؛ دوباره تلاش کنید");
        }

        Attachment attachment = new Attachment();
        attachment.setOwnerType(ownerType);
        attachment.setOwnerId(ownerId);
        attachment.setDocType(docType);
        attachment.setDescription(cleanDescription == null || cleanDescription.isEmpty() ? null : cleanDescription);
        attachment.setOriginalName(originalName);
        attachment.setStoredPath(storedPath);
        attachment.setContentType(contentType);
        attachment.setSizeBytes(file.getSize());
        attachment.setExpiryDate(expiryDate);
        currentUserId().flatMap(userRepository::findById).ifPresent(attachment::setUploadedBy);
        try {
            attachment = attachmentRepository.save(attachment);
        } catch (RuntimeException e) {
            // متادیتا ثبت نشد؛ فایل بی‌صاحب روی دیسک نماند.
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // حذف فایل یتیم بهترین تلاش است.
            }
            throw e;
        }
        return toItem(attachment, hasAny(DELETE_AUTHORITIES));
    }

    @Override
    @Transactional(readOnly = true)
    public FileContent file(Long id) {
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("این سند پیدا نشد"));
        Path path = resolveStored(attachment.getStoredPath());
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("فایل این سند روی سرور پیدا نشد؛ با مدیر سیستم هماهنگ کنید");
        }
        return new FileContent(path, attachment.getOriginalName(),
                attachment.getContentType(), attachment.getSizeBytes());
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!hasAny(DELETE_AUTHORITIES)) {
            throw new ForbiddenException("حذف عکس و سند فقط برای مدیر سیستم و سرپرست نت مجاز است");
        }
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("این سند پیدا نشد"));
        Path path = resolveStored(attachment.getStoredPath());
        attachmentRepository.delete(attachment);
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // رکورد حذف شد؛ فایل باقی‌مانده روی دیسک بعداً دستی پاک می‌شود.
        }
    }

    private boolean canUpload(AttachmentOwnerType ownerType) {
        return ownerType == AttachmentOwnerType.PM_TEMPLATE_STEP
                ? hasAny(GUIDE_PHOTO_AUTHORITIES)
                : hasAny(UPLOAD_AUTHORITIES);
    }

    private void requireOwner(AttachmentOwnerType ownerType, Long ownerId) {
        if (ownerType == null || ownerId == null) {
            throw new IllegalArgumentException("دستگاه یا دستور کار مشخص نشده است");
        }
        boolean exists = switch (ownerType) {
            case EQUIPMENT -> equipmentRepository.existsById(ownerId);
            case WORK_ORDER -> workOrderRepository.existsById(ownerId);
            case PM_TEMPLATE_STEP -> pmTemplateStepRepository.existsById(ownerId);
            case PM_EXECUTION_STEP -> pmStepResultRepository.existsById(ownerId);
        };
        if (!exists) {
            throw new NotFoundException(switch (ownerType) {
                case EQUIPMENT -> "دستگاه پیدا نشد";
                case WORK_ORDER -> "دستور کار پیدا نشد";
                case PM_TEMPLATE_STEP -> "مرحله قالب چک‌لیست PM پیدا نشد";
                case PM_EXECUTION_STEP -> "مرحله اجرای چک‌لیست PM پیدا نشد";
            });
        }
    }

    /** مسیر ذخیره‌شده را داخل پوشه ذخیره‌سازی حل می‌کند؛ خروج از پوشه ممنوع است. */
    private Path resolveStored(String storedPath) {
        Path resolved = storageRoot.resolve(storedPath).normalize();
        if (!resolved.startsWith(storageRoot)) {
            throw new IllegalStateException("مسیر فایل معتبر نیست");
        }
        return resolved;
    }

    private AttachmentDtos.Item toItem(Attachment a, boolean canDelete) {
        return new AttachmentDtos.Item(
                a.getId(), a.getOwnerType().name(), a.getOwnerId(), a.getDocType().name(),
                a.getDescription(), a.getOriginalName(), a.getContentType(), a.getSizeBytes(),
                a.getContentType().startsWith("image/"), a.getExpiryDate(),
                a.getUploadedBy() == null ? null : a.getUploadedBy().getFullName(),
                a.getUploadedAt(), canDelete);
    }

    private boolean hasAny(Set<String> authorities) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(granted -> authorities.contains(granted.getAuthority()));
    }

    private java.util.Optional<Long> currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AppUserDetails principal) {
            return java.util.Optional.ofNullable(principal.getUserId());
        }
        return java.util.Optional.empty();
    }

    static String cleanOriginalName(String name) {
        String cleaned = name == null ? "" : name.replace('\\', '/');
        cleaned = cleaned.substring(cleaned.lastIndexOf('/') + 1).trim();
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("نام فایل مشخص نیست؛ فایل را دوباره انتخاب کنید");
        }
        return cleaned.length() > 300 ? cleaned.substring(cleaned.length() - 300) : cleaned;
    }

    static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private byte[] readHead(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(512);
        } catch (IOException e) {
            throw new IllegalArgumentException("خواندن فایل انجام نشد؛ فایل را دوباره انتخاب کنید");
        }
    }

    /** امضای ابتدای فایل (magic bytes) باید با پسوند بخواند. */
    static boolean signatureMatches(String extension, byte[] head) {
        return switch (extension) {
            case "jpg", "jpeg" -> startsWith(head, 0xFF, 0xD8, 0xFF);
            case "png" -> startsWith(head, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "gif" -> startsWithAscii(head, "GIF8");
            case "webp" -> head.length >= 12 && startsWithAscii(head, "RIFF")
                    && "WEBP".equals(new String(head, 8, 4, java.nio.charset.StandardCharsets.US_ASCII));
            case "pdf" -> startsWithAscii(head, "%PDF-");
            // سندهای آفیس جدید (docx/xlsx/pptx) فایل zip هستند.
            case "docx", "xlsx", "pptx" -> startsWith(head, 0x50, 0x4B, 0x03, 0x04)
                    || startsWith(head, 0x50, 0x4B, 0x05, 0x06);
            // سندهای آفیس قدیمی (doc/xls/ppt) قالب OLE هستند.
            case "doc", "xls", "ppt" -> startsWith(head, 0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1);
            // متن ساده: بایت صفر (نشانه فایل دودویی) در ابتدای فایل نباشد.
            case "txt", "csv" -> Arrays.stream(toInts(head)).noneMatch(b -> b == 0);
            default -> false;
        };
    }

    private static int[] toInts(byte[] bytes) {
        int[] ints = new int[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            ints[i] = bytes[i] & 0xFF;
        }
        return ints;
    }

    private static boolean startsWith(byte[] head, int... signature) {
        if (head.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((head[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWithAscii(byte[] head, String signature) {
        if (head.length < signature.length()) {
            return false;
        }
        return signature.equals(new String(head, 0, signature.length(),
                java.nio.charset.StandardCharsets.US_ASCII));
    }

    static String humanSize(long bytes) {
        String value = bytes >= 1024 * 1024
                ? bytes / (1024 * 1024) + " مگابایت"
                : Math.max(1, bytes / 1024) + " کیلوبایت";
        // ارقام فارسی در پیام خطا
        StringBuilder fa = new StringBuilder();
        for (char c : value.toCharArray()) {
            fa.append(Character.isDigit(c) ? "۰۱۲۳۴۵۶۷۸۹".charAt(c - '0') : c);
        }
        return fa.toString();
    }
}
