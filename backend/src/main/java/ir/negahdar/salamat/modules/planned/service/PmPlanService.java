package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import java.util.List;

public interface PmPlanService {
    List<PmPlanDtos.Response> listAll();
}
