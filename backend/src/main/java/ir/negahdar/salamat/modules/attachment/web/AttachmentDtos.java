package ir.negahdar.salamat.modules.attachment.web;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class AttachmentDtos {

    private AttachmentDtos() {
    }

    public record Item(
            Long id,
            String ownerType,
            Long ownerId,
            String docType,
            String description,
            String originalName,
            String contentType,
            long sizeBytes,
            boolean image,
            LocalDate expiryDate,
            String uploadedByName,
            LocalDateTime uploadedAt,
            boolean canDelete) {
    }

    /** فهرست پیوست‌ها همراه با دسترسی کاربر جاری و سقف حجم، برای نمایش درست فرم. */
    public record Listing(
            List<Item> items,
            boolean canUpload,
            boolean canDelete,
            long maxSizeBytes,
            List<String> allowedExtensions) {
    }
}
