package ir.negahdar.salamat.service;

import ir.negahdar.salamat.dto.RepairRequestDtos;
import ir.negahdar.salamat.entity.*;
import ir.negahdar.salamat.exception.NotFoundException;
import ir.negahdar.salamat.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class RepairRequestService {

    private final RepairRequestRepository requestRepository;
    private final EquipmentService equipmentService;
    private final UserRepository userRepository;
    private final FailureSystemRepository systemRepository;
    private final FailureModeRepository modeRepository;
    private final FailureCauseRepository causeRepository;
    private final WorkOrderRepository workOrderRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public RepairRequestService(RepairRequestRepository requestRepository,
                                EquipmentService equipmentService,
                                UserRepository userRepository,
                                FailureSystemRepository systemRepository,
                                FailureModeRepository modeRepository,
                                FailureCauseRepository causeRepository,
                                WorkOrderRepository workOrderRepository) {
        this.requestRepository = requestRepository;
        this.equipmentService = equipmentService;
        this.userRepository = userRepository;
        this.systemRepository = systemRepository;
        this.modeRepository = modeRepository;
        this.causeRepository = causeRepository;
        this.workOrderRepository = workOrderRepository;
    }

    public RepairRequestDtos.Response create(RepairRequestDtos.Create dto) {
        Equipment equipment = equipmentService.findOrThrow(dto.equipmentId());
        User requester = userRepository.findById(dto.requesterId())
                .orElseThrow(() -> new NotFoundException("درخواست‌کننده یافت نشد: " + dto.requesterId()));

        long seq = ((Number) entityManager
                .createNativeQuery("SELECT nextval('repair_request_seq')")
                .getSingleResult()).longValue();

        RepairRequest request = new RepairRequest();
        request.setRequestNo("REQ-" + String.format("%04d", seq));
        request.setEquipment(equipment);
        request.setRequester(requester);
        request.setSupervisor(dto.supervisorId() == null ? null : userRepository.findById(dto.supervisorId())
                .orElseThrow(() -> new NotFoundException("سرپرست یافت نشد: " + dto.supervisorId())));
        request.setSystem(dto.systemId() == null ? null : systemRepository.findById(dto.systemId())
                .orElseThrow(() -> new NotFoundException("سیستم خرابی یافت نشد: " + dto.systemId())));
        request.setMode(dto.modeId() == null ? null : modeRepository.findById(dto.modeId())
                .orElseThrow(() -> new NotFoundException("حالت خرابی یافت نشد: " + dto.modeId())));
        request.setCause(dto.causeId() == null ? null : causeRepository.findById(dto.causeId())
                .orElseThrow(() -> new NotFoundException("علت خرابی یافت نشد: " + dto.causeId())));
        request.setSeverity(dto.severity() == null ? RequestSeverity.TOLERABLE
                : RequestSeverity.valueOf(dto.severity().toUpperCase()));
        request.setDescription(dto.description());
        request.setStatus(RequestStatus.NEW);
        return toResponse(requestRepository.save(request));
    }

    @Transactional(readOnly = true)
    public List<RepairRequestDtos.Response> listAll() {
        return requestRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RepairRequestDtos.Response getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    /**
     * تبدیل درخواست به دستور کار تعمیر؛ وضعیت درخواست CONVERTED می‌شود.
     * اولویت دستور کار از شدت خرابی نگاشت می‌شود:
     * FULL_STOP → URGENT ،DEGRADED → HIGH ،TOLERABLE → MEDIUM
     */
    public ir.negahdar.salamat.dto.WorkOrderDtos.Response convertToWorkOrder(Long id) {
        RepairRequest request = findOrThrow(id);
        if (request.getStatus() != RequestStatus.NEW && request.getStatus() != RequestStatus.TRIAGE) {
            throw new IllegalStateException("فقط درخواست NEW یا TRIAGE قابل تبدیل است؛ وضعیت فعلی: " + request.getStatus());
        }
        long seq = ((Number) entityManager
                .createNativeQuery("SELECT nextval('work_order_seq')")
                .getSingleResult()).longValue();

        WorkOrder workOrder = new WorkOrder();
        workOrder.setWoNo("WO-" + String.format("%04d", seq));
        workOrder.setEquipment(request.getEquipment());
        workOrder.setRequest(request);
        workOrder.setType(WorkOrderType.REPAIR);
        workOrder.setSupervisor(request.getSupervisor());
        workOrder.setFailureMode(request.getMode());
        workOrder.setFailureCause(request.getCause());
        workOrder.setPriority(switch (request.getSeverity()) {
            case FULL_STOP -> WorkOrderPriority.URGENT;
            case DEGRADED -> WorkOrderPriority.HIGH;
            case TOLERABLE -> WorkOrderPriority.MEDIUM;
        });
        workOrder.setStatus(WorkOrderStatus.NEW);
        workOrder = workOrderRepository.save(workOrder);

        request.setStatus(RequestStatus.CONVERTED);
        requestRepository.save(request);

        // وضعیت تجهیز به «در حال تعمیر» می‌رود
        Equipment equipment = request.getEquipment();
        equipment.setStatus(EquipmentStatus.IN_REPAIR);

        return new ir.negahdar.salamat.dto.WorkOrderDtos.Response(
                workOrder.getId(), workOrder.getWoNo(),
                workOrder.getEquipment().getId(), workOrder.getEquipment().getName(),
                request.getId(), workOrder.getType().name(),
                null, null,
                workOrder.getSupervisor() == null ? null : workOrder.getSupervisor().getId(),
                workOrder.getFailureMode() == null ? null : workOrder.getFailureMode().getId(),
                workOrder.getFailureCause() == null ? null : workOrder.getFailureCause().getId(),
                workOrder.getPriority().name(), workOrder.getStatus().name(),
                workOrder.getDowntimeHours(), workOrder.getLaborHours(),
                workOrder.getOpenedAt(), workOrder.getClosedAt());
    }

    /** رد درخواست با دلیل؛ دلیل در rejection_reason ذخیره می‌شود. */
    public RepairRequestDtos.Response reject(Long id, String reason) {
        RepairRequest request = findOrThrow(id);
        if (request.getStatus() != RequestStatus.NEW && request.getStatus() != RequestStatus.TRIAGE) {
            throw new IllegalStateException("فقط درخواست NEW یا TRIAGE قابل رد است؛ وضعیت فعلی: " + request.getStatus());
        }
        request.setStatus(RequestStatus.REJECTED);
        request.setRejectionReason(reason);
        return toResponse(requestRepository.save(request));
    }

    public RepairRequest findOrThrow(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("درخواست تعمیر یافت نشد: " + id));
    }

    public RepairRequestDtos.Response toResponse(RepairRequest r) {
        return new RepairRequestDtos.Response(
                r.getId(), r.getRequestNo(),
                r.getEquipment().getId(), r.getEquipment().getName(),
                r.getRequester().getId(), r.getRequester().getFullName(),
                r.getSupervisor() == null ? null : r.getSupervisor().getId(),
                r.getSystem() == null ? null : r.getSystem().getId(),
                r.getMode() == null ? null : r.getMode().getId(),
                r.getCause() == null ? null : r.getCause().getId(),
                r.getSeverity().name(), r.getDescription(), r.getStatus().name(),
                r.getRejectionReason(), r.getCreatedAt()
        );
    }
}
