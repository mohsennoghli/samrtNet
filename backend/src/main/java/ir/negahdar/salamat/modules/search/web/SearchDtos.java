package ir.negahdar.salamat.modules.search.web;

import java.util.List;

/** پاسخ جست‌وجوی سراسری بالای صفحه (ظاهر کاربرپسند ۲). */
public final class SearchDtos {

    private SearchDtos() {
    }

    /**
     * یک نتیجه جست‌وجو؛ فرانت‌اند با type و id مستقیم به پرونده/جزئیات
     * همان مورد می‌رود. statusTone رنگ نشان وضعیت است:
     * success / warning / danger / info / muted.
     */
    public record Hit(
            String type,
            Long id,
            String code,
            String title,
            String subtitle,
            String status,
            String statusLabel,
            String statusTone) {
    }

    /** نتیجه‌ها گروه‌بندی‌شده‌اند؛ هر گروه سقف تعداد خودش را دارد. */
    public record Response(
            String query,
            List<Hit> equipment,
            List<Hit> workOrders,
            List<Hit> repairRequests,
            List<Hit> parts,
            int total) {
    }
}
