package ir.negahdar.salamat.modules.reports.service;

import ir.negahdar.salamat.modules.reports.web.ReportDtos;

/** گزارش‌های اعتباربخشی بیمارستان: بسته آماری و خروجی CSV همان بسته */
public interface ReportService {
    ReportDtos.AccreditationPack getAccreditationPack();
    String getAccreditationCsv();
}
