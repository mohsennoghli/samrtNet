package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.modules.unplanned.web.FailureCatalogDtos;
import java.util.List;

/** کاتالوگ خرابی پزشکی: سیستم‌ها با حالت‌ها و علت‌های تو در تو */
public interface FailureCatalogService {
    List<FailureCatalogDtos.SystemDto> getSystems();
}
