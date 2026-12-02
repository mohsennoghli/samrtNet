package ir.negahdar.salamat.controller;

import ir.negahdar.salamat.dto.FailureCatalogDtos;
import ir.negahdar.salamat.repository.FailureSystemRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** کاتالوگ خرابی پزشکی: سیستم‌ها با حالت‌ها و علت‌های تو در تو */
@RestController
@RequestMapping("/api/failure-catalog")
public class FailureCatalogController {

    private final FailureSystemRepository systemRepository;

    public FailureCatalogController(FailureSystemRepository systemRepository) {
        this.systemRepository = systemRepository;
    }

    @GetMapping("/systems")
    @Transactional(readOnly = true)
    public List<FailureCatalogDtos.SystemDto> getSystems() {
        return systemRepository.findAll().stream()
                .map(system -> new FailureCatalogDtos.SystemDto(
                        system.getId(), system.getCode(), system.getName(),
                        system.getModes().stream()
                                .map(mode -> new FailureCatalogDtos.ModeDto(
                                        mode.getId(), mode.getCode(), mode.getName(),
                                        mode.getCauses().stream()
                                                .map(cause -> new FailureCatalogDtos.CauseDto(
                                                        cause.getId(), cause.getCode(), cause.getName()))
                                                .toList()))
                                .toList()))
                .toList();
    }
}
