package ir.negahdar.salamat.modules.equipment.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentCategory;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentCategoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.LocationRepository;
import ir.negahdar.salamat.modules.equipment.repository.ManufacturerRepository;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.identity.service.UserService;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EquipmentServiceImpl implements EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final EquipmentCategoryRepository categoryRepository;
    private final ManufacturerRepository manufacturerRepository;
    private final LocationRepository locationRepository;
    private final UserService userService;
    private final WorkOrderService workOrderService;

    private final EntityManager entityManager;

    public EquipmentServiceImpl(EquipmentRepository equipmentRepository,
                            EquipmentCategoryRepository categoryRepository,
                            ManufacturerRepository manufacturerRepository,
                            LocationRepository locationRepository,
                            UserService userService,
                            WorkOrderService workOrderService,
                            EntityManager entityManager) {
        this.entityManager = entityManager;
        this.equipmentRepository = equipmentRepository;
        this.categoryRepository = categoryRepository;
        this.manufacturerRepository = manufacturerRepository;
        this.locationRepository = locationRepository;
        this.userService = userService;
        this.workOrderService = workOrderService;
    }

    /** ساخت تجهیز؛ کد خودکار: پیشوند دسته + «-» + شماره ۴ رقمی از دنباله equipment_seq */
    @Override
    public EquipmentDtos.Response create(EquipmentDtos.Create dto) {
        EquipmentCategory category = categoryRepository.findById(dto.categoryId())
                .orElseThrow(() -> new NotFoundException("دسته‌بندی یافت نشد: " + dto.categoryId()));
        if (dto.serialNo() != null && equipmentRepository.existsBySerialNo(dto.serialNo())) {
            throw new ConflictException("سریال تکراری است: " + dto.serialNo());
        }
        long seq = ((Number) entityManager
                .createNativeQuery("SELECT nextval('equipment_seq')")
                .getSingleResult()).longValue();
        String code = category.getCode() + "-" + String.format("%04d", seq);

        Equipment equipment = new Equipment();
        equipment.setCode(code);
        equipment.setName(dto.name());
        equipment.setCategory(category);
        equipment.setManufacturer(dto.manufacturerId() == null ? null : manufacturerRepository.findById(dto.manufacturerId())
                .orElseThrow(() -> new NotFoundException("سازنده یافت نشد: " + dto.manufacturerId())));
        equipment.setModel(dto.model());
        equipment.setSerialNo(dto.serialNo());
        equipment.setUdi(dto.udi());
        equipment.setLocation(dto.locationId() == null ? null : locationRepository.findById(dto.locationId())
                .orElseThrow(() -> new NotFoundException("مکان یافت نشد: " + dto.locationId())));
        equipment.setResponsibleUser(dto.responsibleUserId() == null ? null : userService.findOrThrow(dto.responsibleUserId()));
        equipment.setPurchaseDate(dto.purchaseDate());
        equipment.setWarrantyEnd(dto.warrantyEnd());
        equipment.setStatus(EquipmentStatus.ACTIVE);
        return toResponse(equipmentRepository.save(equipment));
    }

    @Transactional(readOnly = true)
    @Override
    public EquipmentDtos.Response getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    @Override
    public List<EquipmentDtos.Response> listAll() {
        return equipmentRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    @Override
    public List<EquipmentDtos.Response> search(String q) {
        if (q == null || q.isBlank()) {
            return listAll();
        }
        return equipmentRepository.search(q.trim()).stream().map(this::toResponse).toList();
    }

    @Override
    public EquipmentDtos.Response update(Long id, EquipmentDtos.Update dto) {
        Equipment equipment = findOrThrow(id);
        if (dto.name() != null) equipment.setName(dto.name());
        if (dto.categoryId() != null) {
            equipment.setCategory(categoryRepository.findById(dto.categoryId())
                    .orElseThrow(() -> new NotFoundException("دسته‌بندی یافت نشد: " + dto.categoryId())));
        }
        if (dto.manufacturerId() != null) {
            equipment.setManufacturer(manufacturerRepository.findById(dto.manufacturerId())
                    .orElseThrow(() -> new NotFoundException("سازنده یافت نشد: " + dto.manufacturerId())));
        }
        if (dto.model() != null) equipment.setModel(dto.model());
        if (dto.serialNo() != null && !dto.serialNo().equals(equipment.getSerialNo())
                && equipmentRepository.existsBySerialNo(dto.serialNo())) {
            throw new ConflictException("سریال تکراری است: " + dto.serialNo());
        }
        if (dto.serialNo() != null) equipment.setSerialNo(dto.serialNo());
        if (dto.udi() != null) equipment.setUdi(dto.udi());
        if (dto.locationId() != null) {
            equipment.setLocation(locationRepository.findById(dto.locationId())
                    .orElseThrow(() -> new NotFoundException("مکان یافت نشد: " + dto.locationId())));
        }
        if (dto.responsibleUserId() != null) {
            equipment.setResponsibleUser(userService.findOrThrow(dto.responsibleUserId()));
        }
        if (dto.status() != null) equipment.setStatus(dto.status());
        if (dto.purchaseDate() != null) equipment.setPurchaseDate(dto.purchaseDate());
        if (dto.warrantyEnd() != null) equipment.setWarrantyEnd(dto.warrantyEnd());
        return toResponse(equipmentRepository.save(equipment));
    }

    /** حذف فقط وقتی هیچ دستور کاری ندارد؛ در غیر این صورت 409 */
    @Override
    public void delete(Long id) {
        Equipment equipment = findOrThrow(id);
        if (workOrderService.existsByEquipmentId(id)) {
            throw new ConflictException("تجهیز دارای دستور کار است و قابل حذف نیست: " + equipment.getCode());
        }
        equipmentRepository.delete(equipment);
    }

    /** پرونده کامل تجهیز: مشخصات + اسناد + سابقه وضعیت + دستور کارها + کالیبراسیون‌ها + برنامه‌های PM */
    @Transactional(readOnly = true)
    @Override
    public EquipmentDtos.CompleteRecord getCompleteRecord(Long id) {
        Equipment equipment = findOrThrow(id);
        return new EquipmentDtos.CompleteRecord(
                toResponse(equipment),
                equipment.getDocuments().stream()
                        .map(d -> new EquipmentDtos.DocumentDto(d.getId(), d.getDocType(), d.getFilePath(), d.getExpiryDate()))
                        .toList(),
                equipment.getStatusHistory().stream()
                        .map(h -> new EquipmentDtos.StatusHistoryDto(h.getId(), h.getStatus(),
                                h.getChangedBy() == null ? null : h.getChangedBy().getId(),
                                h.getChangedAt() == null ? null : h.getChangedAt().toString(), h.getNote()))
                        .toList(),
                equipment.getWorkOrders().stream()
                        .map(w -> new EquipmentDtos.WorkOrderSummaryDto(w.getId(), w.getWoNo(), w.getType().name(),
                                w.getStatus().name(), w.getPriority().name(),
                                w.getOpenedAt() == null ? null : w.getOpenedAt().toString(),
                                w.getClosedAt() == null ? null : w.getClosedAt().toString()))
                        .toList(),
                equipment.getCalibrations().stream()
                        .map(c -> new EquipmentDtos.CalibrationSummaryDto(c.getId(),
                                c.getPerformedAt() == null ? null : c.getPerformedAt().toString(),
                                c.getNextDueDate(), c.getResult().name(), c.getMeasuredValue(), c.getTolerance()))
                        .toList(),
                equipment.getPmPlans().stream()
                        .map(p -> new EquipmentDtos.PmPlanSummaryDto(p.getId(), p.getIntervalType().name(),
                                p.getIntervalValue(), p.getNextDueDate(), p.getNextDueMeter(), p.isActive()))
                        .toList()
        );
    }

    @Override
    public Equipment findOrThrow(Long id) {
        return equipmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("تجهیز یافت نشد: " + id));
    }

    @Override
    public EquipmentDtos.Response toResponse(Equipment e) {
        return new EquipmentDtos.Response(
                e.getId(), e.getCode(), e.getName(),
                e.getCategory() == null ? null : e.getCategory().getId(),
                e.getCategory() == null ? null : e.getCategory().getName(),
                e.getManufacturer() == null ? null : e.getManufacturer().getId(),
                e.getManufacturer() == null ? null : e.getManufacturer().getName(),
                e.getModel(), e.getSerialNo(), e.getUdi(),
                e.getLocation() == null ? null : e.getLocation().getId(),
                e.getLocation() == null ? null : e.getLocation().getName(),
                e.getResponsibleUser() == null ? null : e.getResponsibleUser().getId(),
                e.getResponsibleUser() == null ? null : e.getResponsibleUser().getFullName(),
                e.getStatus(), e.getPurchaseDate(), e.getWarrantyEnd()
        );
    }
}
