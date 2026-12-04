package ir.negahdar.salamat.modules.support.service;

import ir.negahdar.salamat.modules.support.model.BugReport;
import ir.negahdar.salamat.modules.support.web.BugReportDtos;
import java.util.List;

/**
 * اعلام اشکالات: ثبت گزارش توسط کاربر واردشده، پاسخ و تغییر وضعیت توسط
 * مدیر سیستم یا سرپرست نت؛ کاربر عادی فقط گزارش‌های خودش را می‌بیند.
 */
public interface BugReportService {
    BugReportDtos.Response create(Long reporterId, BugReportDtos.Create dto);

    /** فهرست با فیلتر اختیاری وضعیت و جست‌وجو در عنوان و توضیح؛
     * مدیر/سرپرست همه را می‌بینند، بقیه فقط گزارش‌های خودشان را. */
    List<BugReportDtos.Response> list(Long userId, String q, String status);

    BugReportDtos.Response getById(Long userId, Long id);

    /** پاسخ مدیر/سرپرست؛ وضعیت گزارش خودکار به ANSWERED می‌رود. */
    BugReportDtos.Response reply(Long userId, Long id, BugReportDtos.ReplyRequest dto);

    /** تغییر وضعیت: NEW → IN_REVIEW فقط مدیر/سرپرست؛
     * ANSWERED → CLOSED (مشکل حل شد) برای گزارش‌دهنده یا مدیر/سرپرست. */
    BugReportDtos.Response updateStatus(Long userId, Long id, String status);

    BugReport findOrThrow(Long id);

    BugReportDtos.Response toResponse(BugReport report);
}
