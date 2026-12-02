package ir.negahdar.salamat.modules.unplanned.web;

import java.util.List;

public final class FailureCatalogDtos {

    private FailureCatalogDtos() {
    }

    public record CauseDto(Long id, String code, String name) {
    }

    public record ModeDto(Long id, String code, String name, List<CauseDto> causes) {
    }

    public record SystemDto(Long id, String code, String name, List<ModeDto> modes) {
    }
}
