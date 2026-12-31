package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.service.EquipmentService;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.service.UserService;
import ir.negahdar.salamat.modules.prediction.service.PredictionService;
import ir.negahdar.salamat.modules.unplanned.model.RepairRequest;
import ir.negahdar.salamat.modules.unplanned.model.RequestSeverity;
import ir.negahdar.salamat.modules.unplanned.model.RequestStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPriority;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.FailureCauseRepository;
import ir.negahdar.salamat.modules.unplanned.repository.FailureModeRepository;
import ir.negahdar.salamat.modules.unplanned.repository.FailureSystemRepository;
import ir.negahdar.salamat.modules.unplanned.repository.RepairRequestRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RepairRequestServiceImpl implements RepairRequestService {

    private final RepairRequestRepository requestRepository;
    private final EquipmentService equipmentService;
    private final UserService userService;
    private final FailureSystemRepository systemRepository;
    private final FailureModeRepository modeRepository;
    private final FailureCauseRepository causeRepository;
    private final WorkOrderRepository workOrderRepository;
    private final PredictionService predictionService;

    private final EntityManager entityManager;

    public RepairRequestServiceImpl(RepairRequestRepository requestRepository,
                                EquipmentService equipmentService,
                                UserService userService,
                                FailureSystemRepository systemRepository,
                                FailureModeRepository modeRepository,
                                FailureCauseRepository causeRepository,
                                WorkOrderRepository workOrderRepository,
                                PredictionService predictionService,
                            EntityManager entityManager) {
        this.entityManager = entityManager;
        this.requestRepository = requestRepository;
        this.equipmentService = equipmentService;
        this.userService = userService;
        this.systemRepository = systemRepository;
        this.modeRepository = modeRepository;
        this.causeRepository = causeRepository;
        this.workOrderRepository = workOrderRepository;
        this.predictionService = predictionService;
    }

    @Override
    public RepairRequestDtos.Response create(RepairRequestDtos.Create dto) {
        Equipment equipment = equipmentService.findOrThrow(dto.equipmentId());
        User requester = userService.findOrThrow(dto.requesterId());

        long seq = ((Number) entityManager
                .createNativeQuery("SELECT nextval('repair_request_seq')")
                .getSingleResult()).longValue();

        RepairRequest request = new RepairRequest();
        request.setRequestNo("REQ-" + String.format("%04d", seq));
        request.setEquipment(equipment);
        request.setRequester(requester);
        request.setSupervisor(dto.supervisorId() == null ? null : userService.findOrThrow(dto.supervisorId()));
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
    @Override
    public List<RepairRequestDtos.Response> listAll() {
        return requestRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    @Override
    public RepairRequestDtos.Response getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    /**
     * تبدیل درخواست به دستور کار تعمیر؛ وضعیت درخواست CONVERTED می‌شود.
     * اولویت دستور کار از شدت خرابی نگاشت می‌شود:
     * FULL_STOP → URGENT ،DEGRADED → HIGH ،TOLERABLE → MEDIUM
     */
    @Override
    public WorkOrderDtos.Response convertToWorkOrder(Long id) {
        return convertToWorkOrder(id, null, null, null);
    }

    @Override
    public WorkOrderDtos.Response convertToWorkOrder(Long id, String priority,
                                                     Long assignedToId, Long supervisorId) {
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
        workOrder.setSupervisor(supervisorId == null ? request.getSupervisor()
                : userService.findOrThrow(supervisorId));
        workOrder.setFailureMode(request.getMode());
        workOrder.setFailureCause(request.getCause());
        workOrder.setPriority(priority == null || priority.isBlank()
                ? switch (request.getSeverity()) {
                    case FULL_STOP -> WorkOrderPriority.URGENT;
                    case DEGRADED -> WorkOrderPriority.HIGH;
                    case TOLERABLE -> WorkOrderPriority.MEDIUM;
                }
                : WorkOrderPriority.valueOf(priority.trim().toUpperCase()));
        if (assignedToId != null) {
            workOrder.setAssignedTo(userService.findOrThrow(assignedToId));
            workOrder.setStatus(WorkOrderStatus.ASSIGNED);
        } else {
            workOrder.setStatus(WorkOrderStatus.NEW);
        }
        workOrder = workOrderRepository.save(workOrder);

        request.setStatus(RequestStatus.CONVERTED);
        requestRepository.save(request);

        // وضعیت تجهیز به «در حال تعمیر» می‌رود
        Equipment equipment = request.getEquipment();
        equipment.setStatus(EquipmentStatus.IN_REPAIR);

        // هشدار هم‌مدل‌ها (گام ۱۹): دستگاه خراب شد، هم‌مدل‌ها و
        // مسئولانشان هشدار می‌گیرند؛ خطای هشدار نباید تبدیل درخواست
        // به دستور کار را خراب کند.
        try {
            predictionService.onRepairWorkOrder(equipment.getId(),
                    workOrder.getWoNo());
        } catch (Exception ignored) {
            // هشدار در بررسی روزانه/دستی صفحه پیش‌بینی دوباره دیده می‌شود.
        }

        return new WorkOrderDtos.Response(
                workOrder.getId(), workOrder.getWoNo(),
                workOrder.getEquipment().getId(), workOrder.getEquipment().getName(),
                request.getId(), request.getRequester().getId(),
                request.getRequester().getFullName(),
                workOrder.getType().name(),
                workOrder.getAssignedTo() == null ? null : workOrder.getAssignedTo().getId(),
                workOrder.getAssignedTo() == null ? null : workOrder.getAssignedTo().getFullName(),
                workOrder.getSupervisor() == null ? null : workOrder.getSupervisor().getId(),
                workOrder.getSupervisor() == null ? null : workOrder.getSupervisor().getFullName(),
                workOrder.getFailureMode() == null ? null : workOrder.getFailureMode().getId(),
                workOrder.getFailureCause() == null ? null : workOrder.getFailureCause().getId(),
                workOrder.getPriority().name(), workOrder.getStatus().name(),
                workOrder.getDowntimeHours(), workOrder.getLaborHours(),
                workOrder.getOpenedAt(), workOrder.getClosedAt(),
                null, null, null, List.of());
    }

    /** رد درخواست با دلیل؛ دلیل در rejection_reason ذخیره می‌شود. */
    @Override
    public RepairRequestDtos.Response reject(Long id, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("دلیل رد درخواست الزامی است");
        }
        RepairRequest request = findOrThrow(id);
        if (request.getStatus() != RequestStatus.NEW && request.getStatus() != RequestStatus.TRIAGE) {
            throw new IllegalStateException("فقط درخواست NEW یا TRIAGE قابل رد است؛ وضعیت فعلی: " + request.getStatus());
        }
        request.setStatus(RequestStatus.REJECTED);
        request.setRejectionReason(reason.trim());
        return toResponse(requestRepository.save(request));
    }

    private RepairRequest requireOpen(Long id, String action) {
        RepairRequest request = findOrThrow(id);
        if (request.getStatus() != RequestStatus.NEW
                && request.getStatus() != RequestStatus.TRIAGE) {
            throw new IllegalStateException("درخواست " + request.getRequestNo()
                    + " «" + request.getStatus() + "» است و " + action
                    + " آن ممکن نیست؛ فقط درخواست جدید یا در حال بررسی ویرایش می‌شود");
        }
        return request;
    }

    @Override
    public RepairRequestDtos.Response changeSeverity(Long id, String severity) {
        RepairRequest request = requireOpen(id, "تغییر شدت");
        request.setSeverity(RequestSeverity.valueOf(severity.trim().toUpperCase()));
        return toResponse(requestRepository.save(request));
    }

    @Override
    public RepairRequestDtos.Response changeDescription(Long id, String description) {
        RepairRequest request = requireOpen(id, "تغییر شرح");
        request.setDescription(description == null ? null : description.trim());
        return toResponse(requestRepository.save(request));
    }

    @Override
    public RepairRequestDtos.Response changeSupervisor(Long id, Long supervisorId) {
        RepairRequest request = requireOpen(id, "ارجاع");
        request.setSupervisor(supervisorId == null ? null
                : userService.findOrThrow(supervisorId));
        return toResponse(requestRepository.save(request));
    }

    @Override
    public RepairRequestDtos.Response markTriage(Long id) {
        RepairRequest request = findOrThrow(id);
        if (request.getStatus() == RequestStatus.TRIAGE) {
            return toResponse(request);
        }
        if (request.getStatus() != RequestStatus.NEW) {
            throw new IllegalStateException("فقط درخواست جدید به «در حال بررسی» می‌رود؛ وضعیت فعلی: "
                    + request.getStatus());
        }
        request.setStatus(RequestStatus.TRIAGE);
        return toResponse(requestRepository.save(request));
    }

    @Override
    public RepairRequest findOrThrow(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("درخواست تعمیر یافت نشد: " + id));
    }

    @Override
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
