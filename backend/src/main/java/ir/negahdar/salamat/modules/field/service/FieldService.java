package ir.negahdar.salamat.modules.field.service;

import ir.negahdar.salamat.modules.field.web.FieldDtos;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/**
 * حالت میدانی/بیمارستان صحرایی: صدور بسته اکسل دستگاه‌های اعزامی،
 * پیش‌نمایش ورود نتیجه عملیات میدانی و ثبت نهایی آن پس از تأیید کاربر.
 */
public interface FieldService {

    /** بسته میدانی تازه می‌سازد و فایل اکسل آن را برمی‌گرداند. */
    byte[] createPackage(FieldDtos.CreatePackageRequest request, Long userId);

    /** فهرست بسته‌های صادرشده و وضعیت برگشت هرکدام. */
    List<FieldDtos.PackageSummary> listPackages();

    /** پیش‌نمایش اکسل نتیجه بدون ثبت هیچ داده‌ای. */
    FieldDtos.ReturnPreview previewReturn(MultipartFile file);

    /** ثبت نهایی اکسل نتیجه؛ ورود دوباره همان بسته رد می‌شود. */
    FieldDtos.ReturnCommitResult commitReturn(MultipartFile file, Long userId);
}
