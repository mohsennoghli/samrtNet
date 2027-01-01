package ir.negahdar.salamat.modules.field.web;

import ir.negahdar.salamat.modules.field.service.FieldService;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * حالت میدانی/بیمارستان صحرایی: ساخت بسته اکسل اعزام، فهرست بسته‌ها،
 * پیش‌نمایش ورود نتیجه میدانی و ثبت نهایی پس از تأیید کاربر.
 */
@RestController
@RequestMapping("/api/field")
public class FieldController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final FieldService fieldService;

    public FieldController(FieldService fieldService) {
        this.fieldService = fieldService;
    }

    /** بسته میدانی دستگاه‌های انتخاب‌شده به‌صورت اکسل دانلود می‌شود. */
    @PostMapping("/packages")
    public ResponseEntity<byte[]> createPackage(
            @RequestBody FieldDtos.CreatePackageRequest request,
            @AuthenticationPrincipal AppUserDetails principal) {
        byte[] content = fieldService.createPackage(request,
                principal == null ? null : principal.getUserId());
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("بسته-میدانی.xlsx", StandardCharsets.UTF_8)
                                .build().toString())
                .body(content);
    }

    /** بسته‌های صادرشده و وضعیت برگشت هرکدام. */
    @GetMapping("/packages")
    public List<FieldDtos.PackageSummary> listPackages() {
        return fieldService.listPackages();
    }

    /** پیش‌نمایش اکسل نتیجه میدانی؛ هنوز چیزی ثبت نمی‌شود. */
    @PostMapping(value = "/return/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FieldDtos.ReturnPreview previewReturn(@RequestParam("file") MultipartFile file) {
        return fieldService.previewReturn(file);
    }

    /** ثبت نهایی اکسل نتیجه پس از دیدن پیش‌نمایش و تأیید کاربر. */
    @PostMapping(value = "/return/commit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FieldDtos.ReturnCommitResult commitReturn(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AppUserDetails principal) {
        return fieldService.commitReturn(file,
                principal == null ? null : principal.getUserId());
    }
}
