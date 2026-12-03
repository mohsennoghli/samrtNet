package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import java.time.LocalDate;
import java.util.List;

public interface PmPlanService {
    List<PmPlanDtos.Response> listAll();
    /** برنامه‌های سررسیدشده در بازه (شامل دو سر بازه)؛ اگر هر دو تاریخ خالی باشند، همه برنامه‌ها. */
    List<PmPlanDtos.Response> listInRange(LocalDate from, LocalDate to);
    /** برای هر برنامه فعال سررسیدشده، یک دستور کار PM می‌سازد؛ تکراری نمی‌سازد. تعداد ساخته‌شده را برمی‌گرداند. */
    int generateDueWorkOrders();
}
