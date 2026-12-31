package ir.negahdar.salamat.modules.search.service;

import ir.negahdar.salamat.modules.search.web.SearchDtos;
import java.util.Set;

/**
 * جست‌وجوی سراسری بالای صفحه (ظاهر کاربرپسند ۲): دستگاه، دستور کار،
 * درخواست تعمیر و قطعه انبار در یک کادر؛ فقط داده مجاز نقش کاربر.
 */
public interface GlobalSearchService {

    /**
     * @param query       متن جست‌وجو (نام/کد/سریال دستگاه، شماره و عنوان
     *                    دستور کار و درخواست، کد و نام قطعه)
     * @param limit       سقف نتیجه هر گروه (در سرویس محدود می‌شود)
     * @param userId      شناسه کاربر جاری برای محدوده «خودش»
     * @param authorities مجوزهای نقش کاربر جاری
     */
    SearchDtos.Response search(String query, int limit, Long userId,
                               Set<String> authorities);
}
