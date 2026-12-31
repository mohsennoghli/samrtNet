package ir.negahdar.salamat.modules.search.web;

import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.search.service.GlobalSearchService;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * جست‌وجوی سراسری بالای صفحه (ظاهر کاربرپسند ۲): فقط کاربر واردشده
 * (قانون /api/** در SecurityConfig) و فقط داده مجاز نقش خودش؛ سقف
 * نتیجه هر گروه در سرویس محدود می‌شود.
 */
@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final GlobalSearchService globalSearchService;

    public SearchController(GlobalSearchService globalSearchService) {
        this.globalSearchService = globalSearchService;
    }

    @GetMapping
    public SearchDtos.Response search(
            @AuthenticationPrincipal AppUserDetails principal,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "limit", required = false,
                    defaultValue = "6") int limit) {
        Set<String> authorities = principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        return globalSearchService.search(q, limit, principal.getUserId(),
                authorities);
    }
}
