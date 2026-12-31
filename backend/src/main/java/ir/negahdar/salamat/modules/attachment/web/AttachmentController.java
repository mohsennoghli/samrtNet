package ir.negahdar.salamat.modules.attachment.web;

import ir.negahdar.salamat.modules.attachment.model.AttachmentDocType;
import ir.negahdar.salamat.modules.attachment.model.AttachmentOwnerType;
import ir.negahdar.salamat.modules.attachment.service.AttachmentService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.core.io.FileSystemResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** عکس و سند دستگاه و دستور کار: فهرست، آپلود، پیش‌نمایش، دانلود و حذف. */
@RestController
@RequestMapping("/api/attachments")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @GetMapping
    public AttachmentDtos.Listing list(@RequestParam AttachmentOwnerType ownerType,
                                       @RequestParam Long ownerId) {
        return attachmentService.list(ownerType, ownerId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentDtos.Item> upload(
            @RequestParam AttachmentOwnerType ownerType,
            @RequestParam Long ownerId,
            @RequestParam AttachmentDocType docType,
            @RequestParam(required = false) String description,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attachmentService.upload(ownerType, ownerId, docType, description, expiryDate, file));
    }

    /** پیش‌نمایش داخل برنامه (عکس و PDF)؛ بقیه سندها دانلود می‌شوند. */
    @GetMapping("/{id}/preview")
    public ResponseEntity<FileSystemResource> preview(@PathVariable Long id) {
        return serve(id, false);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<FileSystemResource> download(@PathVariable Long id) {
        return serve(id, true);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        attachmentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<FileSystemResource> serve(Long id, boolean download) {
        AttachmentService.FileContent file = attachmentService.file(id);
        ContentDisposition disposition = (download
                ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(file.originalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                // فایل آپلودی هرگز به‌عنوان HTML/اسکریپت اجرا نشود.
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.sizeBytes())
                .body(new FileSystemResource(file.path()));
    }
}
