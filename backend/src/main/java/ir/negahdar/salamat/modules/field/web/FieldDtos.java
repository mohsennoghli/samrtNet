package ir.negahdar.salamat.modules.field.web;

import java.util.List;

/** قراردادهای API حالت میدانی/بیمارستان صحرایی. */
public final class FieldDtos {

    private FieldDtos() {
    }

    /** درخواست ساخت بسته میدانی برای دستگاه‌های انتخاب‌شده. */
    public record CreatePackageRequest(String title, String originHospital,
                                       List<Long> equipmentIds) {
    }

    /** یک بسته میدانی صادرشده و وضعیت برگشت آن. */
    public record PackageSummary(String packageCode, String title, String originHospital,
                                 String status, int deviceCount, String createdAt,
                                 String returnedAt) {
    }

    /** یک ردیف پیش‌نمایش ورود نتیجه میدانی با وضعیت و پیام‌های فارسی. */
    public record PreviewRow(int row, String uid, String type, String typeLabel,
                             String equipmentCode, String summary, String status,
                             List<String> messages) {
    }

    /** پیش‌نمایش ورود اکسل نتیجه؛ هنوز چیزی در دیتابیس اصلی ثبت نشده است. */
    public record ReturnPreview(String packageCode, String title, String originHospital,
                                boolean packageFound, boolean alreadyImported,
                                List<PreviewRow> rows, int okCount, int conflictCount,
                                int errorCount) {
    }

    /** نتیجه ثبت نهایی اکسل برگشتی پس از تأیید کاربر. */
    public record ReturnCommitResult(String packageCode, int appliedCount, int skippedCount,
                                     List<String> messages) {
    }
}
