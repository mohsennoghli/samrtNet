package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.modules.unplanned.repository.FailureSystemRepository;
import ir.negahdar.salamat.modules.unplanned.web.FailureCatalogDtos;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FailureCatalogServiceImpl implements FailureCatalogService {

    private final FailureSystemRepository systemRepository;

    public FailureCatalogServiceImpl(FailureSystemRepository systemRepository) {
        this.systemRepository = systemRepository;
    }

    @Override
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
