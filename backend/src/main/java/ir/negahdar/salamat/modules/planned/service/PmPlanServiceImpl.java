package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PmPlanServiceImpl implements PmPlanService {

    private final PmPlanRepository pmPlanRepository;

    public PmPlanServiceImpl(PmPlanRepository pmPlanRepository) {
        this.pmPlanRepository = pmPlanRepository;
    }

    @Override
    public List<PmPlanDtos.Response> listAll() {
        return pmPlanRepository.findAll().stream()
                .sorted(Comparator.comparing(
                        PmPlan::getNextDueDate,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toResponse)
                .toList();
    }

    private PmPlanDtos.Response toResponse(PmPlan p) {
        return new PmPlanDtos.Response(
                p.getId(),
                p.getEquipment().getId(), p.getEquipment().getName(), p.getEquipment().getCode(),
                p.getIntervalType().name(), p.getIntervalValue(),
                p.getNextDueDate(), p.getNextDueMeter(), p.isActive()
        );
    }
}
