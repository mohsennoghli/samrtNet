package ir.negahdar.salamat.modules.dashboard.service;

import ir.negahdar.salamat.modules.dashboard.web.DashboardDtos;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.missing.model.DisposalState;
import ir.negahdar.salamat.modules.missing.model.MissingCaseState;
import ir.negahdar.salamat.modules.missing.repository.DisposalRecordRepository;
import ir.negahdar.salamat.modules.missing.repository.MissingCaseRepository;
import ir.negahdar.salamat.modules.planned.repository.CalibrationRepository;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.unplanned.model.RequestStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.repository.RepairRequestRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    /** دستور کارهای باز: هنوز بسته نشده‌اند */
    private static final List<WorkOrderStatus> OPEN_STATUSES = List.of(
            WorkOrderStatus.NEW, WorkOrderStatus.ASSIGNED, WorkOrderStatus.IN_PROGRESS,
            WorkOrderStatus.WAITING_PART, WorkOrderStatus.WAITING_DECISION,
            WorkOrderStatus.RETURNED);

    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final PmPlanRepository pmPlanRepository;
    private final CalibrationRepository calibrationRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final MissingCaseRepository missingCaseRepository;
    private final DisposalRecordRepository disposalRecordRepository;

    public DashboardServiceImpl(EquipmentRepository equipmentRepository,
                                WorkOrderRepository workOrderRepository,
                                PmPlanRepository pmPlanRepository,
                                CalibrationRepository calibrationRepository,
                                RepairRequestRepository repairRequestRepository,
                                MissingCaseRepository missingCaseRepository,
                                DisposalRecordRepository disposalRecordRepository) {
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.calibrationRepository = calibrationRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.missingCaseRepository = missingCaseRepository;
        this.disposalRecordRepository = disposalRecordRepository;
    }

    @Override
    public DashboardDtos.Stats getStats() {
        LocalDate today = LocalDate.now();
        return new DashboardDtos.Stats(
                equipmentRepository.count(),
                workOrderRepository.countByStatusIn(OPEN_STATUSES),
                pmPlanRepository.countByActiveTrueAndNextDueDateBefore(today),
                calibrationRepository.countByNextDueDateBetween(today, today.plusDays(30)),
                repairRequestRepository.countByStatus(RequestStatus.NEW),
                missingCaseRepository.countByState(
                        MissingCaseState.SEARCHING),
                missingCaseRepository.countByStateAndSearchDeadlineBefore(
                        MissingCaseState.SEARCHING, today),
                missingCaseRepository.countByState(MissingCaseState.UTL),
                disposalRecordRepository.countByState(
                        DisposalState.PENDING)
        );
    }
}
