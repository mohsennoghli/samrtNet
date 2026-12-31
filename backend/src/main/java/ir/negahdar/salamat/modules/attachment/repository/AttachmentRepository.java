package ir.negahdar.salamat.modules.attachment.repository;

import ir.negahdar.salamat.modules.attachment.model.Attachment;
import ir.negahdar.salamat.modules.attachment.model.AttachmentOwnerType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByOwnerTypeAndOwnerIdOrderByUploadedAtDescIdDesc(
            AttachmentOwnerType ownerType, Long ownerId);

    /** عکس‌های چند مرحله چک‌لیست PM یکجا (راهنما یا نتیجه). */
    List<Attachment> findByOwnerTypeAndOwnerIdInOrderByUploadedAtAscIdAsc(
            AttachmentOwnerType ownerType, Collection<Long> ownerIds);

    long countByOwnerTypeAndOwnerId(AttachmentOwnerType ownerType, Long ownerId);

    boolean existsByOwnerType(AttachmentOwnerType ownerType);

    boolean existsByOwnerTypeIn(Collection<AttachmentOwnerType> ownerTypes);
}
