package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.attachment.model.Attachment;
import ir.negahdar.salamat.modules.attachment.model.AttachmentOwnerType;
import ir.negahdar.salamat.modules.attachment.repository.AttachmentRepository;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentCategoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.planned.model.PmChecklistExecution;
import ir.negahdar.salamat.modules.planned.model.PmChecklistExecutionStatus;
import ir.negahdar.salamat.modules.planned.model.PmChecklistStepResult;
import ir.negahdar.salamat.modules.planned.model.PmChecklistTemplate;
import ir.negahdar.salamat.modules.planned.model.PmChecklistTemplateStep;
import ir.negahdar.salamat.modules.planned.model.PmStepOutcome;
import ir.negahdar.salamat.modules.planned.model.PmStepResultType;
import ir.negahdar.salamat.modules.planned.repository.PmChecklistExecutionRepository;
import ir.negahdar.salamat.modules.planned.repository.PmChecklistTemplateRepository;
import ir.negahdar.salamat.modules.planned.web.PmChecklistDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderChecklistItem;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPriority;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * چک‌لیست PM تصویری مرحله‌ای (گام ۷). قالب را سرپرست نت/مدیر می‌سازد؛
 * تکنسین اجرا را مرحله‌به‌مرحله با نتیجه و عکس پیش می‌برد؛ مرحله ناموفق
 * یا اندازه‌گیری خارج از محدوده هشدار می‌دهد، به سرپرست اعلان می‌رود و
 * از همان مرحله دستور کار اصلاحی ساخته می‌شود. سابقه هر اجرا با نتیجه
 * همه مرحله‌ها در پرونده دستگاه می‌ماند.
 */
@Service
@Transactional(readOnly = true)
public class PmChecklistServiceImpl implements PmChecklistService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");
    private static final Set<String> EXECUTE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage",
            "work_order:execute");

    private final PmChecklistTemplateRepository templateRepository;
    private final PmChecklistExecutionRepository executionRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentCategoryRepository categoryRepository;
    private final WorkOrderRepository workOrderRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final InAppNotificationService notificationService;
    private final EntityManager entityManager;

    public PmChecklistServiceImpl(PmChecklistTemplateRepository templateRepository,
                                  PmChecklistExecutionRepository executionRepository,
                                  EquipmentRepository equipmentRepository,
                                  EquipmentCategoryRepository categoryRepository,
                                  WorkOrderRepository workOrderRepository,
                                  AttachmentRepository attachmentRepository,
                                  UserRepository userRepository,
                                  InAppNotificationService notificationService,
                                  EntityManager entityManager) {
        this.templateRepository = templateRepository;
        this.executionRepository = executionRepository;
        this.equipmentRepository = equipmentRepository;
        this.categoryRepository = categoryRepository;
        this.workOrderRepository = workOrderRepository;
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.entityManager = entityManager;
    }

    // ---------- قالب‌ها ----------

    @Override
    public List<PmChecklistDtos.TemplateResponse> listTemplates() {
        return templateRepository.findAllByOrderByActiveDescNameAsc().stream()
                .map(this::toTemplateResponse).toList();
    }

    @Override
    public List<PmChecklistDtos.TemplateResponse> templatesForEquipment(Long equipmentId) {
        Equipment equipment = requireEquipment(equipmentId);
        return templateRepository.findByActiveTrueOrderByNameAsc().stream()
                .filter(t -> matches(t, equipment))
                // قالب مدل خاص قبل از قالب عمومی دسته بیاید.
                .sorted(Comparator.comparing(
                        (PmChecklistTemplate t) -> t.getModel() == null
                                || t.getModel().isBlank()))
                .map(this::toTemplateResponse).toList();
    }

    @Override
    @Transactional
    public PmChecklistDtos.TemplateResponse createTemplate(
            PmChecklistDtos.TemplateRequest request) {
        requireManage();
        PmChecklistTemplate template = new PmChecklistTemplate();
        template.setCreatedBy(currentUser());
        template.setCreatedAt(LocalDateTime.now());
        applyTemplate(template, request);
        return toTemplateResponse(templateRepository.save(template));
    }

    @Override
    @Transactional
    public PmChecklistDtos.TemplateResponse updateTemplate(
            Long id, PmChecklistDtos.TemplateRequest request) {
        requireManage();
        PmChecklistTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("قالب چک‌لیست PM پیدا نشد"));
        applyTemplate(template, request);
        return toTemplateResponse(templateRepository.save(template));
    }

    @Override
    @Transactional
    public PmChecklistDtos.TemplateResponse deactivateTemplate(Long id) {
        requireManage();
        PmChecklistTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("قالب چک‌لیست PM پیدا نشد"));
        template.setActive(false);
        return toTemplateResponse(templateRepository.save(template));
    }

    private void applyTemplate(PmChecklistTemplate template,
                               PmChecklistDtos.TemplateRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("نام قالب چک‌لیست را وارد کنید");
        }
        String model = trimToNull(request.model());
        if (request.categoryId() == null && model == null) {
            throw new IllegalArgumentException(
                    "دسته دستگاه یا مدل دستگاه را برای قالب انتخاب کنید");
        }
        if (request.steps() == null || request.steps().isEmpty()) {
            throw new IllegalArgumentException("قالب چک‌لیست دست‌کم یک مرحله لازم دارد");
        }
        template.setName(request.name().trim());
        template.setCategory(request.categoryId() == null ? null
                : categoryRepository.findById(request.categoryId())
                        .orElseThrow(() -> new NotFoundException("دسته دستگاه پیدا نشد")));
        template.setModel(model);
        template.setDescription(trimToNull(request.description()));
        template.setActive(request.active() == null || request.active());

        // مرحله‌های موجود با شناسه سر جایشان ویرایش می‌شوند تا عکس راهنمای
        // هر مرحله گم نشود؛ مرحله حذف‌شده از قالب برداشته می‌شود.
        Map<Long, PmChecklistTemplateStep> existing = new HashMap<>();
        for (PmChecklistTemplateStep step : template.getSteps()) {
            if (step.getId() != null) {
                existing.put(step.getId(), step);
            }
        }
        List<PmChecklistTemplateStep> steps = new ArrayList<>();
        int order = 1;
        for (PmChecklistDtos.StepRequest stepRequest : request.steps()) {
            PmChecklistTemplateStep step = stepRequest.id() == null ? null
                    : existing.remove(stepRequest.id());
            if (step == null) {
                step = new PmChecklistTemplateStep();
                step.setTemplate(template);
            }
            applyStep(step, stepRequest, order++);
            steps.add(step);
        }
        for (PmChecklistTemplateStep removed : existing.values()) {
            // عکس راهنمای مرحله حذف‌شده بی‌صاحب نماند.
            attachmentRepository.deleteAll(attachmentRepository
                    .findByOwnerTypeAndOwnerIdOrderByUploadedAtDescIdDesc(
                            AttachmentOwnerType.PM_TEMPLATE_STEP, removed.getId()));
        }
        template.getSteps().clear();
        template.getSteps().addAll(steps);
    }

    private void applyStep(PmChecklistTemplateStep step,
                           PmChecklistDtos.StepRequest request, int order) {
        if (request.title() == null || request.title().isBlank()) {
            throw new IllegalArgumentException(
                    "عنوان مرحله " + order + " چک‌لیست را وارد کنید");
        }
        PmStepResultType type;
        try {
            type = PmStepResultType.valueOf(
                    request.resultType() == null ? "PASS_FAIL" : request.resultType());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "نوع نتیجه مرحله «" + request.title().trim() + "» معتبر نیست");
        }
        step.setSortOrder(order);
        step.setTitle(request.title().trim());
        step.setDescription(trimToNull(request.description()));
        step.setResultType(type);
        step.setPhotoRequired(Boolean.TRUE.equals(request.photoRequired()));
        if (type == PmStepResultType.MEASUREMENT) {
            String unit = trimToNull(request.unit());
            if (unit == null) {
                throw new IllegalArgumentException("واحد اندازه‌گیری مرحله «"
                        + step.getTitle() + "» را وارد کنید (مثلاً ml یا mmHg)");
            }
            if (request.minValue() == null && request.maxValue() == null) {
                throw new IllegalArgumentException("محدوده مجاز مرحله «"
                        + step.getTitle() + "» را وارد کنید (حداقل یا حداکثر)");
            }
            if (request.minValue() != null && request.maxValue() != null
                    && request.minValue().compareTo(request.maxValue()) > 0) {
                throw new IllegalArgumentException("حداقل محدوده مرحله «"
                        + step.getTitle() + "» نمی‌تواند از حداکثر بیشتر باشد");
            }
            step.setUnit(unit);
            step.setMinValue(request.minValue());
            step.setMaxValue(request.maxValue());
        } else {
            step.setUnit(null);
            step.setMinValue(null);
            step.setMaxValue(null);
        }
    }

    // ---------- اجرا ----------

    @Override
    @Transactional
    public PmChecklistDtos.ExecutionResponse startExecution(
            PmChecklistDtos.StartRequest request) {
        requireExecute();
        if (request == null || request.templateId() == null
                || request.equipmentId() == null) {
            throw new IllegalArgumentException("قالب چک‌لیست و دستگاه را انتخاب کنید");
        }
        PmChecklistTemplate template = templateRepository.findById(request.templateId())
                .orElseThrow(() -> new NotFoundException("قالب چک‌لیست PM پیدا نشد"));
        if (!template.isActive()) {
            throw new IllegalArgumentException(
                    "این قالب غیرفعال است؛ قالب فعال دیگری انتخاب کنید");
        }
        Equipment equipment = requireEquipment(request.equipmentId());
        if (!matches(template, equipment)) {
            throw new IllegalArgumentException("قالب «" + template.getName()
                    + "» برای دسته/مدل دستگاه «" + equipment.getName() + "» نیست");
        }
        WorkOrder workOrder = null;
        if (request.workOrderId() != null) {
            workOrder = workOrderRepository.findById(request.workOrderId())
                    .orElseThrow(() -> new NotFoundException("دستور کار پیدا نشد"));
            if (!Objects.equals(workOrder.getEquipment().getId(), equipment.getId())) {
                throw new IllegalArgumentException(
                        "این دستور کار برای دستگاه دیگری است");
            }
            if (workOrder.getType() != WorkOrderType.PM) {
                throw new IllegalArgumentException(
                        "چک‌لیست PM فقط روی دستور کار سرویس دوره‌ای (PM) اجرا می‌شود");
            }
            if (workOrder.getStatus() == WorkOrderStatus.DONE
                    || workOrder.getStatus() == WorkOrderStatus.CLOSED) {
                throw new IllegalArgumentException(
                        "این دستور کار انجام/بسته شده است و چک‌لیست تازه نمی‌گیرد");
            }
            // اجرای در جریان همان دستور کار ادامه پیدا می‌کند، تکراری نمی‌شود.
            var inProgress = executionRepository
                    .findFirstByWorkOrderIdAndStatusOrderByStartedAtDescIdDesc(
                            workOrder.getId(), PmChecklistExecutionStatus.IN_PROGRESS);
            if (inProgress.isPresent()) {
                return toExecutionResponse(inProgress.get());
            }
            requireWorkOrderActor(workOrder);
        }

        User performer = currentUser();
        PmChecklistExecution execution = new PmChecklistExecution();
        execution.setTemplate(template);
        execution.setEquipment(equipment);
        execution.setWorkOrder(workOrder);
        execution.setStatus(PmChecklistExecutionStatus.IN_PROGRESS);
        execution.setPerformedBy(performer);
        execution.setStartedAt(LocalDateTime.now());
        for (PmChecklistTemplateStep step : template.getSteps()) {
            PmChecklistStepResult result = new PmChecklistStepResult();
            result.setExecution(execution);
            result.setTemplateStep(step);
            result.setSortOrder(step.getSortOrder());
            result.setTitle(step.getTitle());
            result.setDescription(step.getDescription());
            result.setResultType(step.getResultType());
            result.setUnit(step.getUnit());
            result.setMinValue(step.getMinValue());
            result.setMaxValue(step.getMaxValue());
            result.setPhotoRequired(step.isPhotoRequired());
            result.setOutcome(PmStepOutcome.PENDING);
            execution.getStepResults().add(result);
        }
        execution = executionRepository.save(execution);

        if (workOrder != null
                && (workOrder.getStatus() == WorkOrderStatus.NEW
                        || workOrder.getStatus() == WorkOrderStatus.ASSIGNED
                        || workOrder.getStatus() == WorkOrderStatus.RETURNED)) {
            workOrder.setStatus(WorkOrderStatus.IN_PROGRESS);
            if (workOrder.getAssignedTo() == null) {
                workOrder.setAssignedTo(performer);
            }
            workOrderRepository.save(workOrder);
        }
        return toExecutionResponse(execution);
    }

    @Override
    public PmChecklistDtos.ExecutionResponse getExecution(Long id) {
        return toExecutionResponse(requireExecution(id));
    }

    @Override
    public List<PmChecklistDtos.ExecutionResponse> executionsForEquipment(Long equipmentId) {
        requireEquipment(equipmentId);
        return executionRepository
                .findByEquipmentIdOrderByStartedAtDescIdDesc(equipmentId).stream()
                .map(this::toExecutionResponse).toList();
    }

    @Override
    public List<PmChecklistDtos.ExecutionResponse> executionsForWorkOrder(Long workOrderId) {
        if (!workOrderRepository.existsById(workOrderId)) {
            throw new NotFoundException("دستور کار پیدا نشد");
        }
        return executionRepository
                .findByWorkOrderIdOrderByStartedAtDescIdDesc(workOrderId).stream()
                .map(this::toExecutionResponse).toList();
    }

    @Override
    @Transactional
    public PmChecklistDtos.ExecutionResponse recordStep(
            Long executionId, Long stepResultId, PmChecklistDtos.RecordRequest request) {
        PmChecklistExecution execution = requireExecution(executionId);
        requireExecutionActor(execution);
        if (execution.getStatus() != PmChecklistExecutionStatus.IN_PROGRESS) {
            throw new IllegalArgumentException(
                    "این چک‌لیست تمام شده است و نتیجه مرحله‌ها عوض نمی‌شود");
        }
        PmChecklistStepResult result = requireStepResult(execution, stepResultId);
        if (request == null) {
            throw new IllegalArgumentException("نتیجه مرحله را وارد کنید");
        }
        PmStepOutcome previous = result.getOutcome();
        switch (result.getResultType()) {
            case PASS_FAIL -> {
                if (request.passed() == null) {
                    throw new IllegalArgumentException("برای مرحله «" + result.getTitle()
                            + "» مشخص کنید انجام شد یا نشد");
                }
                result.setOutcome(request.passed()
                        ? PmStepOutcome.PASSED : PmStepOutcome.FAILED);
                result.setMeasuredValue(null);
                result.setTextValue(null);
            }
            case MEASUREMENT -> {
                if (request.measuredValue() == null) {
                    throw new IllegalArgumentException("عدد اندازه‌گیری مرحله «"
                            + result.getTitle() + "» را وارد کنید");
                }
                BigDecimal value = request.measuredValue();
                boolean inRange = (result.getMinValue() == null
                        || value.compareTo(result.getMinValue()) >= 0)
                        && (result.getMaxValue() == null
                                || value.compareTo(result.getMaxValue()) <= 0);
                result.setMeasuredValue(value);
                result.setOutcome(inRange
                        ? PmStepOutcome.IN_RANGE : PmStepOutcome.OUT_OF_RANGE);
                result.setTextValue(null);
            }
            case TEXT -> {
                String text = trimToNull(request.textValue());
                if (text == null) {
                    throw new IllegalArgumentException("متن مشاهده مرحله «"
                            + result.getTitle() + "» را وارد کنید");
                }
                result.setTextValue(text);
                result.setMeasuredValue(null);
                result.setOutcome(PmStepOutcome.RECORDED);
            }
        }
        result.setNote(trimToNull(request.note()));
        result.setRecordedBy(currentUser());
        result.setRecordedAt(LocalDateTime.now());
        executionRepository.save(execution);

        if (result.isWarning() && previous != result.getOutcome()) {
            notifyWarning(execution, result);
        }
        return toExecutionResponse(execution);
    }

    @Override
    @Transactional
    public PmChecklistDtos.ExecutionResponse createCorrectiveWorkOrder(
            Long executionId, Long stepResultId) {
        PmChecklistExecution execution = requireExecution(executionId);
        requireExecutionActor(execution);
        PmChecklistStepResult result = requireStepResult(execution, stepResultId);
        if (!result.isWarning()) {
            throw new IllegalArgumentException(
                    "دستور کار اصلاحی فقط برای مرحله ناموفق یا خارج از محدوده ساخته می‌شود");
        }
        if (result.getCorrectiveWorkOrder() != null) {
            throw new ConflictException("برای این مرحله قبلاً دستور کار اصلاحی "
                    + result.getCorrectiveWorkOrder().getWoNo() + " ساخته شده است");
        }
        long seq = ((Number) entityManager
                .createNativeQuery("SELECT nextval('work_order_seq')")
                .getSingleResult()).longValue();
        WorkOrder corrective = new WorkOrder();
        corrective.setWoNo("WO-" + String.format("%04d", seq));
        corrective.setEquipment(execution.getEquipment());
        corrective.setType(WorkOrderType.REPAIR);
        corrective.setPriority(WorkOrderPriority.HIGH);
        corrective.setAssignedTo(execution.getPerformedBy());
        corrective.setSupervisor(execution.getWorkOrder() == null ? null
                : execution.getWorkOrder().getSupervisor());
        corrective.setStatus(corrective.getAssignedTo() == null
                ? WorkOrderStatus.NEW : WorkOrderStatus.ASSIGNED);
        corrective.setOpenedAt(LocalDateTime.now());
        WorkOrderChecklistItem item = new WorkOrderChecklistItem();
        item.setWorkOrder(corrective);
        item.setTitle("رفع ایراد چک‌لیست PM — مرحله «" + result.getTitle() + "» ("
                + warningDetail(result) + ")");
        item.setDone(false);
        corrective.getChecklistItems().add(item);
        if (result.getNote() != null) {
            WorkOrderChecklistItem noteItem = new WorkOrderChecklistItem();
            noteItem.setWorkOrder(corrective);
            noteItem.setTitle("توضیح تکنسین هنگام PM: " + result.getNote());
            noteItem.setDone(false);
            corrective.getChecklistItems().add(noteItem);
        }
        corrective = workOrderRepository.save(corrective);
        result.setCorrectiveWorkOrder(corrective);
        executionRepository.save(execution);

        List<Long> targets = new ArrayList<>();
        if (corrective.getSupervisor() != null) {
            targets.add(corrective.getSupervisor().getId());
        }
        if (corrective.getAssignedTo() != null) {
            targets.add(corrective.getAssignedTo().getId());
        }
        notificationService.notifyUsers(targets, currentUserId(),
                "دستور کار اصلاحی از چک‌لیست PM",
                "برای مرحله «" + result.getTitle() + "» دستگاه «"
                        + execution.getEquipment().getName() + "» دستور کار اصلاحی "
                        + corrective.getWoNo() + " ساخته شد (" + warningDetail(result) + ").",
                corrective.getId());
        return toExecutionResponse(execution);
    }

    @Override
    @Transactional
    public PmChecklistDtos.ExecutionResponse completeExecution(
            Long executionId, PmChecklistDtos.CompleteRequest request) {
        PmChecklistExecution execution = requireExecution(executionId);
        requireExecutionActor(execution);
        if (execution.getStatus() != PmChecklistExecutionStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("این چک‌لیست قبلاً تمام شده است");
        }
        List<String> missing = execution.getStepResults().stream()
                .filter(r -> r.getOutcome() == PmStepOutcome.PENDING)
                .map(PmChecklistStepResult::getTitle).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("نتیجه این مرحله‌ها هنوز ثبت نشده است: "
                    + String.join("، ", missing));
        }
        List<String> missingPhotos = execution.getStepResults().stream()
                .filter(PmChecklistStepResult::isPhotoRequired)
                .filter(r -> attachmentRepository.countByOwnerTypeAndOwnerId(
                        AttachmentOwnerType.PM_EXECUTION_STEP, r.getId()) == 0)
                .map(PmChecklistStepResult::getTitle).toList();
        if (!missingPhotos.isEmpty()) {
            throw new IllegalArgumentException("عکس نتیجه این مرحله‌ها الزامی است و هنوز گرفته نشده: "
                    + String.join("، ", missingPhotos));
        }
        long issues = execution.getStepResults().stream()
                .filter(PmChecklistStepResult::isWarning).count();
        execution.setStatus(issues > 0
                ? PmChecklistExecutionStatus.COMPLETED_WITH_ISSUES
                : PmChecklistExecutionStatus.COMPLETED);
        execution.setCompletedAt(LocalDateTime.now());
        execution.setNotes(request == null ? null : trimToNull(request.notes()));
        executionRepository.save(execution);

        if (issues > 0) {
            List<Long> targets = supervisorTargets(execution);
            notificationService.notifyUsers(targets, currentUserId(),
                    "چک‌لیست PM با ایراد تمام شد",
                    "چک‌لیست «" + execution.getTemplate().getName() + "» دستگاه «"
                            + execution.getEquipment().getName() + "» با " + issues
                            + " مرحله ناموفق/خارج از محدوده تمام شد.",
                    execution.getWorkOrder() == null ? null
                            : execution.getWorkOrder().getId());
        }
        return toExecutionResponse(execution);
    }

    // ---------- کمکی‌ها ----------

    private void notifyWarning(PmChecklistExecution execution,
                               PmChecklistStepResult result) {
        notificationService.notifyUsers(supervisorTargets(execution), currentUserId(),
                "هشدار چک‌لیست PM",
                "مرحله «" + result.getTitle() + "» دستگاه «"
                        + execution.getEquipment().getName() + "» "
                        + warningDetail(result) + " است.",
                execution.getWorkOrder() == null ? null
                        : execution.getWorkOrder().getId());
    }

    private List<Long> supervisorTargets(PmChecklistExecution execution) {
        List<Long> targets = new ArrayList<>();
        if (execution.getWorkOrder() != null
                && execution.getWorkOrder().getSupervisor() != null) {
            targets.add(execution.getWorkOrder().getSupervisor().getId());
        }
        if (execution.getEquipment().getResponsibleUser() != null) {
            targets.add(execution.getEquipment().getResponsibleUser().getId());
        }
        return targets;
    }

    static String warningDetail(PmChecklistStepResult result) {
        if (result.getOutcome() == PmStepOutcome.FAILED) {
            return "انجام نشد";
        }
        if (result.getOutcome() == PmStepOutcome.OUT_OF_RANGE) {
            StringBuilder sb = new StringBuilder("خارج از محدوده مجاز: ");
            sb.append(plain(result.getMeasuredValue()));
            if (result.getUnit() != null) {
                sb.append(' ').append(result.getUnit());
            }
            sb.append(" (مجاز: ");
            if (result.getMinValue() != null && result.getMaxValue() != null) {
                sb.append(plain(result.getMinValue())).append(" تا ")
                        .append(plain(result.getMaxValue()));
            } else if (result.getMinValue() != null) {
                sb.append("دست‌کم ").append(plain(result.getMinValue()));
            } else if (result.getMaxValue() != null) {
                sb.append("حداکثر ").append(plain(result.getMaxValue()));
            }
            if (result.getUnit() != null) {
                sb.append(' ').append(result.getUnit());
            }
            return sb.append(')').toString();
        }
        return "ناموفق";
    }

    private static String plain(BigDecimal value) {
        return value == null ? "—" : value.stripTrailingZeros().toPlainString();
    }

    private boolean matches(PmChecklistTemplate template, Equipment equipment) {
        if (template.getCategory() != null
                && !Objects.equals(template.getCategory().getId(),
                        equipment.getCategory().getId())) {
            return false;
        }
        if (template.getModel() != null && !template.getModel().isBlank()) {
            return equipment.getModel() != null
                    && template.getModel().trim().equalsIgnoreCase(equipment.getModel().trim());
        }
        return true;
    }

    private Equipment requireEquipment(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("دستگاه را انتخاب کنید");
        }
        return equipmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("دستگاه پیدا نشد"));
    }

    private PmChecklistExecution requireExecution(Long id) {
        return executionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("اجرای چک‌لیست PM پیدا نشد"));
    }

    private PmChecklistStepResult requireStepResult(PmChecklistExecution execution,
                                                    Long stepResultId) {
        return execution.getStepResults().stream()
                .filter(r -> Objects.equals(r.getId(), stepResultId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "این مرحله در اجرای چک‌لیست پیدا نشد"));
    }

    private void requireManage() {
        if (!hasAny(MANAGE_AUTHORITIES)) {
            throw new ForbiddenException(
                    "ساخت و ویرایش قالب چک‌لیست PM فقط برای سرپرست نت یا مدیر سیستم است");
        }
    }

    private void requireExecute() {
        if (!hasAny(EXECUTE_AUTHORITIES)) {
            throw new ForbiddenException(
                    "اجرای چک‌لیست PM فقط برای تکنسین، سرپرست نت یا مدیر سیستم است");
        }
    }

    /** تکنسین فقط دستور کار ارجاع‌شده به خودش (یا بدون مسئول) را اجرا می‌کند. */
    private void requireWorkOrderActor(WorkOrder workOrder) {
        if (hasAny(MANAGE_AUTHORITIES)) {
            return;
        }
        if (workOrder.getAssignedTo() != null
                && !Objects.equals(workOrder.getAssignedTo().getId(), currentUserId())) {
            throw new ForbiddenException("این دستور کار به تکنسین دیگری ارجاع شده است ("
                    + workOrder.getAssignedTo().getFullName() + ")");
        }
    }

    private void requireExecutionActor(PmChecklistExecution execution) {
        requireExecute();
        if (hasAny(MANAGE_AUTHORITIES)) {
            return;
        }
        if (execution.getPerformedBy() != null
                && !Objects.equals(execution.getPerformedBy().getId(), currentUserId())) {
            throw new ForbiddenException("این چک‌لیست را تکنسین دیگری شروع کرده است ("
                    + execution.getPerformedBy().getFullName() + ")");
        }
    }

    private boolean hasAny(Set<String> authorities) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(granted -> authorities.contains(granted.getAuthority()));
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof AppUserDetails principal) {
            return principal.getUserId();
        }
        return null;
    }

    private User currentUser() {
        Long id = currentUserId();
        return id == null ? null : userRepository.findById(id).orElse(null);
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    // ---------- پاسخ‌ها ----------

    private Map<Long, List<Long>> photoIdsByOwner(AttachmentOwnerType ownerType,
                                                  List<Long> ownerIds) {
        Map<Long, List<Long>> result = new HashMap<>();
        if (ownerIds.isEmpty()) {
            return result;
        }
        for (Attachment attachment : attachmentRepository
                .findByOwnerTypeAndOwnerIdInOrderByUploadedAtAscIdAsc(ownerType, ownerIds)) {
            result.computeIfAbsent(attachment.getOwnerId(), k -> new ArrayList<>())
                    .add(attachment.getId());
        }
        return result;
    }

    private PmChecklistDtos.TemplateResponse toTemplateResponse(
            PmChecklistTemplate template) {
        List<Long> stepIds = template.getSteps().stream()
                .map(PmChecklistTemplateStep::getId).filter(Objects::nonNull).toList();
        Map<Long, List<Long>> guidePhotos = photoIdsByOwner(
                AttachmentOwnerType.PM_TEMPLATE_STEP, stepIds);
        List<PmChecklistDtos.StepResponse> steps = template.getSteps().stream()
                .map(step -> new PmChecklistDtos.StepResponse(
                        step.getId(), step.getSortOrder(), step.getTitle(),
                        step.getDescription(), step.getResultType().name(),
                        step.getUnit(), step.getMinValue(), step.getMaxValue(),
                        step.isPhotoRequired(),
                        guidePhotos.getOrDefault(step.getId(), List.of())))
                .toList();
        return new PmChecklistDtos.TemplateResponse(
                template.getId(), template.getName(),
                template.getCategory() == null ? null : template.getCategory().getId(),
                template.getCategory() == null ? null : template.getCategory().getName(),
                template.getModel(), template.getDescription(), template.isActive(),
                hasAny(MANAGE_AUTHORITIES), steps);
    }

    private PmChecklistDtos.ExecutionResponse toExecutionResponse(
            PmChecklistExecution execution) {
        List<Long> resultIds = execution.getStepResults().stream()
                .map(PmChecklistStepResult::getId).toList();
        List<Long> templateStepIds = execution.getStepResults().stream()
                .map(r -> r.getTemplateStep() == null ? null : r.getTemplateStep().getId())
                .filter(Objects::nonNull).toList();
        Map<Long, List<Long>> resultPhotos = photoIdsByOwner(
                AttachmentOwnerType.PM_EXECUTION_STEP, resultIds);
        Map<Long, List<Long>> guidePhotos = photoIdsByOwner(
                AttachmentOwnerType.PM_TEMPLATE_STEP, templateStepIds);
        List<PmChecklistDtos.StepResultResponse> steps = execution.getStepResults()
                .stream().map(result -> new PmChecklistDtos.StepResultResponse(
                        result.getId(),
                        result.getTemplateStep() == null ? null
                                : result.getTemplateStep().getId(),
                        result.getSortOrder(), result.getTitle(), result.getDescription(),
                        result.getResultType().name(), result.getUnit(),
                        result.getMinValue(), result.getMaxValue(),
                        result.isPhotoRequired(),
                        result.getTemplateStep() == null ? List.of()
                                : guidePhotos.getOrDefault(
                                        result.getTemplateStep().getId(), List.of()),
                        result.getOutcome().name(),
                        result.getOutcome() == PmStepOutcome.PASSED ? Boolean.TRUE
                                : result.getOutcome() == PmStepOutcome.FAILED
                                        ? Boolean.FALSE : null,
                        result.getMeasuredValue(), result.getTextValue(), result.getNote(),
                        result.isWarning(),
                        result.getRecordedBy() == null ? null
                                : result.getRecordedBy().getFullName(),
                        result.getRecordedAt(),
                        resultPhotos.getOrDefault(result.getId(), List.of()),
                        result.getCorrectiveWorkOrder() == null ? null
                                : result.getCorrectiveWorkOrder().getId(),
                        result.getCorrectiveWorkOrder() == null ? null
                                : result.getCorrectiveWorkOrder().getWoNo()))
                .toList();
        int recorded = (int) execution.getStepResults().stream()
                .filter(r -> r.getOutcome() != PmStepOutcome.PENDING).count();
        int issues = (int) execution.getStepResults().stream()
                .filter(PmChecklistStepResult::isWarning).count();
        return new PmChecklistDtos.ExecutionResponse(
                execution.getId(), execution.getTemplate().getId(),
                execution.getTemplate().getName(),
                execution.getEquipment().getId(), execution.getEquipment().getName(),
                execution.getEquipment().getCode(),
                execution.getWorkOrder() == null ? null : execution.getWorkOrder().getId(),
                execution.getWorkOrder() == null ? null : execution.getWorkOrder().getWoNo(),
                execution.getStatus().name(),
                execution.getPerformedBy() == null ? null
                        : execution.getPerformedBy().getFullName(),
                execution.getStartedAt(), execution.getCompletedAt(), execution.getNotes(),
                execution.getStepResults().size(), recorded, issues,
                hasAny(EXECUTE_AUTHORITIES), steps);
    }
}
