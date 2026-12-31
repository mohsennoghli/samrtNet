package ir.negahdar.salamat.modules.attachment.service;

import ir.negahdar.salamat.modules.attachment.model.AttachmentDocType;
import ir.negahdar.salamat.modules.attachment.model.AttachmentOwnerType;
import ir.negahdar.salamat.modules.attachment.web.AttachmentDtos;
import java.nio.file.Path;
import java.time.LocalDate;
import org.springframework.web.multipart.MultipartFile;

public interface AttachmentService {

    AttachmentDtos.Listing list(AttachmentOwnerType ownerType, Long ownerId);

    AttachmentDtos.Item upload(AttachmentOwnerType ownerType, Long ownerId,
                               AttachmentDocType docType, String description,
                               LocalDate expiryDate, MultipartFile file);

    /** فایل روی دیسک + متادیتا برای دانلود/پیش‌نمایش. */
    record FileContent(Path path, String originalName, String contentType, long sizeBytes) {
    }

    FileContent file(Long id);

    void delete(Long id);
}
