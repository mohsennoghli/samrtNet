package ir.negahdar.salamat.modules.contract.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.contract.model.ContractHistoryAction;
import ir.negahdar.salamat.modules.contract.model.ContractStatus;
import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipment;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipmentId;
import ir.negahdar.salamat.modules.contract.model.ServiceContractHistory;
import ir.negahdar.salamat.modules.contract.model.ServiceContractInstallment;
import ir.negahdar.salamat.modules.contract.model.ServiceLevel;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractEquipmentRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractHistoryRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractInstallmentRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractRepository;
import ir.negahdar.salamat.modules.contract.web.ContractDtos;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.notification.service.JalaliDate;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import ir.negahdar.salamat.modules.notification.service.ReminderServiceImpl;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * قرارداد سرویس و گارانتی با هشدار انقضا و هزینه (گام ۱۰).
 *
 * قرارداد برای یک دستگاه یا گروهی از دستگاه‌ها با شرکت طرف قرارداد،
 * شماره قرارداد، شروع/پایان، مبلغ و اقساط، سطح خدمت و زمان پاسخ و
 * پوشش قطعه/اجرت/دستگاه جایگزین/PM ثبت می‌شود؛ سهم هزینه هر دستگاه
 * یا دستی ثبت می‌شود یا باقی‌مانده مبلغ مساوی تقسیم می‌شود. تمدید
 * قرارداد تازه‌ای می‌سازد و قبلی «تمدیدشده» می‌شود تا سابقه زنجیره
 * بماند. هشدار انقضای ۹۰/۳۰/۷ روز و معوق قرارداد و گارانتی در اجرای
 * روزانه یادآوری موجود می‌رود (ReminderServiceImpl) و از اینجا هم
 * دستی فرستاده می‌شود؛ اعلان داخل برنامه و ایمیل/پیامک هر دو.
 * مدیریت قرارداد و گارانتی فقط برای سرپرست نت و مدیر سیستم است.
 */
@Service
@Transactional
public class ContractServiceImpl implements ContractService {

    private static final Set<String> MANAGE_AUTHORITIES = Set.of(
            SecurityAuthorities.ADMIN, "pm:manage", "work_order:manage");
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final ServiceContractRepository contractRepository;
    private final ServiceContractEquipmentRepository itemRepository;
    private final ServiceContractInstallmentRepository installmentRepository;
    private final ServiceContractHistoryRepository historyRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final InAppNotificationService inAppNotificationService;
    private final ReminderService reminderService;

    public ContractServiceImpl(
            ServiceContractRepository contractRepository,
            ServiceContractEquipmentRepository itemRepository,
            ServiceContractInstallmentRepository installmentRepository,
            ServiceContractHistoryRepository historyRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository,
            NotificationLogRepository notificationLogRepository,
            InAppNotificationService inAppNotificationService,
            ReminderService reminderService) {
        this.contractRepository = contractRepository;
        this.itemRepository = itemRepository;
        this.installmentRepository = installmentRepository;
        this.historyRepository = historyRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.reminderService = reminderService;
    }

    // ---------- خواندن ----------

    @Transactional(readOnly = true)
    @Override
    public List<ContractDtos.Summary> list(String status, String expiry,
                                           String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return summaries().stream()
                .filter(c -> status == null || status.isBlank()
                        || c.status().equalsIgnoreCase(status.trim()))
                .filter(c -> expiry == null || expiry.isBlank()
                        || c.expiryState().equalsIgnoreCase(expiry.trim()))
                .filter(c -> q.isEmpty()
                        || c.contractNo().toLowerCase().contains(q)
                        || (c.title() != null
                                && c.title().toLowerCase().contains(q))
                        || c.vendorName().toLowerCase().contains(q)
                        || c.equipmentCodes().stream()
                                .anyMatch(code -> code.toLowerCase().contains(q)))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public ContractDtos.Detail get(Long contractId) {
        return toDetail(findContract(contractId));
    }

    @Transactional(readOnly = true)
    @Override
    public ContractDtos.Options options() {
        return new ContractDtos.Options(equipmentRepository.findAll().stream()
                .sorted(Comparator.comparing(Equipment::getCode))
                .map(e -> new ContractDtos.EquipmentOption(e.getId(),
                        e.getCode(), e.getName(), e.getModel(),
                        e.getSerialNo(), e.getStatus().name(),
                        e.getLocation() == null ? null
                                : e.getLocation().getName()))
                .toList());
    }

    // ---------- ثبت، ویرایش، تمدید، فسخ ----------

    @Override
    public ContractDtos.Detail create(ContractDtos.Save dto) {
        requireManage();
        List<Equipment> equipment = validateSave(dto, true);
        if (contractRepository.existsByContractNoIgnoreCase(
                dto.contractNo().trim())) {
            throw new ConflictException("شماره قرارداد تکراری است: "
                    + dto.contractNo().trim());
        }
        ServiceContract contract = new ServiceContract();
        applySave(contract, dto);
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setCreatedBy(currentUser());
        contract.setCreatedAt(LocalDateTime.now());
        contract = contractRepository.save(contract);
        replaceEquipment(contract, dto.equipment(), equipment);
        generateInstallments(contract);
        addHistory(contract, ContractHistoryAction.CREATED, null,
                "قرارداد ثبت شد.");
        return toDetail(contract);
    }

    @Override
    public ContractDtos.Detail update(Long contractId, ContractDtos.Save dto) {
        requireManage();
        ServiceContract contract = findContract(contractId);
        requireActive(contract, "ویرایش");
        List<Equipment> equipment = validateSave(dto, true);
        if (contractRepository.existsByContractNoIgnoreCaseAndIdNot(
                dto.contractNo().trim(), contractId)) {
            throw new ConflictException("شماره قرارداد تکراری است: "
                    + dto.contractNo().trim());
        }
        boolean moneyChanged = amountOf(contract).compareTo(dto.amount()) != 0
                || contract.getInstallmentCount()
                        != installmentCountOf(dto)
                || !contract.getStartDate().equals(dto.startDate())
                || !contract.getEndDate().equals(dto.endDate());
        List<ServiceContractInstallment> installments = installmentRepository
                .findByContractIdOrderByInstallmentNoAsc(contractId);
        if (moneyChanged && installments.stream()
                .anyMatch(ServiceContractInstallment::isPaid)) {
            throw new ConflictException("این قرارداد قسط پرداخت‌شده دارد؛ "
                    + "مبلغ، تعداد اقساط و تاریخ‌های آن را نمی‌شود عوض کرد. "
                    + "برای دوره تازه از «تمدید قرارداد» استفاده کنید.");
        }
        applySave(contract, dto);
        contractRepository.save(contract);
        replaceEquipment(contract, dto.equipment(), equipment);
        if (moneyChanged) {
            generateInstallments(contract);
        }
        addHistory(contract, ContractHistoryAction.UPDATED, null,
                "مشخصات قرارداد ویرایش شد.");
        return toDetail(contract);
    }

    @Override
    public ContractDtos.Detail renew(Long contractId, ContractDtos.Save dto) {
        requireManage();
        ServiceContract previous = findContract(contractId);
        if (previous.getStatus() == ContractStatus.RENEWED) {
            throw new ConflictException("این قرارداد قبلاً تمدید شده است؛ "
                    + "قرارداد جاری زنجیره را تمدید کنید.");
        }
        if (previous.getStatus() == ContractStatus.TERMINATED) {
            throw new ConflictException("قرارداد فسخ‌شده قابل تمدید نیست؛ "
                    + "اول آن را فعال کنید یا قرارداد تازه ثبت کنید.");
        }
        boolean copyEquipment = dto.equipment() == null
                || dto.equipment().isEmpty();
        List<ContractDtos.EquipmentInput> inputs = copyEquipment
                ? itemRepository.findByContractId(previous.getId()).stream()
                        .map(item -> new ContractDtos.EquipmentInput(
                                item.getEquipment().getId(),
                                item.getAllocatedAmount()))
                        .toList()
                : dto.equipment();
        ContractDtos.Save effective = new ContractDtos.Save(
                dto.contractNo(), dto.title(), dto.vendorName(),
                dto.vendorContactName(), dto.vendorPhone(), dto.vendorEmail(),
                dto.startDate(), dto.endDate(), dto.amount(),
                dto.serviceLevel(), dto.responseTimeHours(), dto.coversParts(),
                dto.coversLabor(), dto.coversLoaner(), dto.coversPm(),
                dto.installmentCount(), dto.notes(), inputs);
        List<Equipment> equipment = validateSave(effective, true);
        if (contractRepository.existsByContractNoIgnoreCase(
                dto.contractNo().trim())) {
            throw new ConflictException("شماره قرارداد تکراری است: "
                    + dto.contractNo().trim());
        }
        if (!dto.startDate().isAfter(previous.getStartDate())) {
            throw new IllegalArgumentException(
                    "شروع قرارداد تمدیدی باید بعد از شروع قرارداد قبلی باشد");
        }
        ServiceContract renewed = new ServiceContract();
        applySave(renewed, effective);
        renewed.setStatus(ContractStatus.ACTIVE);
        renewed.setPreviousContract(previous);
        renewed.setCreatedBy(currentUser());
        renewed.setCreatedAt(LocalDateTime.now());
        renewed = contractRepository.save(renewed);
        replaceEquipment(renewed, inputs, equipment);
        generateInstallments(renewed);
        previous.setStatus(ContractStatus.RENEWED);
        contractRepository.save(previous);
        addHistory(previous, ContractHistoryAction.RENEWED, renewed,
                "با قرارداد " + renewed.getContractNo() + " تمدید شد.");
        addHistory(renewed, ContractHistoryAction.RENEWED_FROM, previous,
                "تمدید قرارداد " + previous.getContractNo() + " است.");
        return toDetail(renewed);
    }

    @Override
    public ContractDtos.Detail terminate(Long contractId,
                                         ContractDtos.Terminate dto) {
        requireManage();
        ServiceContract contract = findContract(contractId);
        requireActive(contract, "فسخ");
        contract.setStatus(ContractStatus.TERMINATED);
        contract.setTerminatedBy(currentUser());
        contract.setTerminatedAt(LocalDateTime.now());
        contract.setTerminationReason(dto.reason().trim());
        contractRepository.save(contract);
        addHistory(contract, ContractHistoryAction.TERMINATED, null,
                dto.reason().trim());
        return toDetail(contract);
    }

    @Override
    public ContractDtos.Detail reactivate(Long contractId) {
        requireManage();
        ServiceContract contract = findContract(contractId);
        if (contract.getStatus() != ContractStatus.TERMINATED) {
            throw new ConflictException(
                    "فقط قرارداد فسخ‌شده را می‌شود دوباره فعال کرد.");
        }
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setTerminatedBy(null);
        contract.setTerminatedAt(null);
        contract.setTerminationReason(null);
        contractRepository.save(contract);
        addHistory(contract, ContractHistoryAction.REACTIVATED, null,
                "قرارداد دوباره فعال شد.");
        return toDetail(contract);
    }

    @Override
    public ContractDtos.Detail updateInstallment(
            Long contractId, Long installmentId,
            ContractDtos.InstallmentUpdate dto) {
        requireManage();
        ServiceContract contract = findContract(contractId);
        ServiceContractInstallment installment = installmentRepository
                .findById(installmentId)
                .orElseThrow(() -> new NotFoundException(
                        "قسط یافت نشد: " + installmentId));
        if (!installment.getContract().getId().equals(contractId)) {
            throw new NotFoundException("این قسط در این قرارداد نیست: "
                    + installmentId);
        }
        installment.setPaid(dto.paid());
        installment.setPaidDate(dto.paid()
                ? (dto.paidDate() == null ? LocalDate.now() : dto.paidDate())
                : null);
        if (dto.note() != null) {
            installment.setNote(blankToNull(dto.note()));
        }
        installmentRepository.save(installment);
        return toDetail(contract);
    }

    // ---------- هشدار دستی انقضا ----------

    @Override
    public ContractDtos.NotifyResult notifyExpiry(Long contractId) {
        requireManage();
        ServiceContract contract = findContract(contractId);
        requireActive(contract, "هشدار انقضا");
        List<ServiceContractEquipment> covered =
                itemRepository.findByContractId(contractId);
        Set<Long> targetIds = recipientIds(covered.stream()
                .map(item -> item.getEquipment().getResponsibleUser())
                .toList());
        String codes = covered.stream()
                .map(item -> item.getEquipment().getCode())
                .collect(Collectors.joining("، "));
        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(),
                contract.getEndDate());
        String title = "هشدار انقضای قرارداد: " + contract.getContractNo();
        String message = ReminderServiceImpl.contractExpiryMessage(
                contract, codes, daysLeft);
        String triggerKey = "CONTRACT-MANUAL-" + System.currentTimeMillis();
        int inApp = inAppNotificationService.notifyContract(targetIds, title,
                message, contract.getId(), triggerKey);
        List<ReminderDtos.LogResponse> logs = reminderService
                .sendContractNotice(contract, usersOf(targetIds),
                        "هشدار انقضای قرارداد سرویس — نگهدار سلامت", message,
                        triggerKey);
        return new ContractDtos.NotifyResult(toDetail(contract),
                noticeSummary(inApp, logs));
    }

    @Override
    public ContractDtos.WarrantyNotifyResult notifyWarrantyExpiry(
            Long equipmentId) {
        requireManage();
        Equipment equipment = findEquipment(equipmentId);
        if (equipment.getWarrantyEnd() == null) {
            throw new IllegalArgumentException("برای این دستگاه گارانتی "
                    + "ثبت نشده است؛ اول پایان گارانتی را ثبت کنید.");
        }
        Set<Long> targetIds = recipientIds(
                List.of(equipment.getResponsibleUser()));
        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(),
                equipment.getWarrantyEnd());
        String title = "هشدار انقضای گارانتی: " + equipment.getCode();
        String message = ReminderServiceImpl.warrantyExpiryMessage(
                equipment, daysLeft);
        String triggerKey = "WARRANTY-MANUAL-" + System.currentTimeMillis();
        int inApp = inAppNotificationService.notifyWarranty(targetIds, title,
                message, equipment.getId(), triggerKey);
        List<ReminderDtos.LogResponse> logs = reminderService
                .sendWarrantyNotice(equipment, usersOf(targetIds),
                        "هشدار انقضای گارانتی دستگاه — نگهدار سلامت", message,
                        triggerKey);
        return new ContractDtos.WarrantyNotifyResult(
                forEquipment(equipmentId), noticeSummary(inApp, logs));
    }

    // ---------- گارانتی و پرونده دستگاه ----------

    @Transactional(readOnly = true)
    @Override
    public ContractDtos.EquipmentContracts forEquipment(Long equipmentId) {
        Equipment equipment = findEquipment(equipmentId);
        LocalDate today = LocalDate.now();
        List<ServiceContractEquipment> items =
                itemRepository.findByEquipmentId(equipmentId);
        List<ContractDtos.EquipmentContractItem> rows = new ArrayList<>();
        BigDecimal currentAnnual = ZERO;
        BigDecimal totalCost = ZERO;
        for (ServiceContractEquipment item : items) {
            ServiceContract contract = item.getContract();
            List<ServiceContractEquipment> siblings =
                    itemRepository.findByContractId(contract.getId());
            BigDecimal share = shareAmounts(contract, siblings)
                    .getOrDefault(equipmentId, ZERO);
            BigDecimal annualShare = annualCost(share, contract);
            totalCost = totalCost.add(share);
            if (contract.getStatus() == ContractStatus.ACTIVE
                    && !today.isBefore(contract.getStartDate())
                    && !today.isAfter(contract.getEndDate())) {
                currentAnnual = currentAnnual.add(annualShare);
            }
            rows.add(toEquipmentContractItem(contract, share, annualShare,
                    today));
        }
        rows.sort(Comparator.comparing(
                ContractDtos.EquipmentContractItem::endDate).reversed());
        Coverage coverage = coverageOf(equipment, items, today);
        List<ContractDtos.NoticeLog> logs = notificationLogRepository
                .findTop50ByEquipmentIdOrderByCreatedAtDescIdDesc(equipmentId)
                .stream().map(this::toNoticeLog).toList();
        return new ContractDtos.EquipmentContracts(
                equipment.getId(), equipment.getCode(), equipment.getName(),
                coverage.type(), coverage.state(), coverage.stateLabel(),
                coverage.end(), coverage.daysLeft(), coverage.vendor(),
                money(currentAnnual), money(totalCost),
                toWarrantyItem(equipment, today), rows, logs, canManage());
    }

    @Override
    public ContractDtos.EquipmentContracts updateWarranty(
            Long equipmentId, ContractDtos.WarrantyUpdate dto) {
        requireManage();
        Equipment equipment = findEquipment(equipmentId);
        if (dto.warrantyStart() != null && dto.warrantyEnd() != null
                && dto.warrantyEnd().isBefore(dto.warrantyStart())) {
            throw new IllegalArgumentException(
                    "پایان گارانتی نمی‌تواند قبل از شروع گارانتی باشد");
        }
        equipment.setWarrantyStart(dto.warrantyStart());
        equipment.setWarrantyEnd(dto.warrantyEnd());
        equipment.setWarrantyProvider(blankToNull(dto.warrantyProvider()));
        equipment.setWarrantyTerms(blankToNull(dto.warrantyTerms()));
        equipmentRepository.save(equipment);
        return forEquipment(equipmentId);
    }

    /** پوشش جاری دستگاه: قرارداد فعال، گارانتی فعال، قرارداد آینده یا منقضی. */
    public record Coverage(String type, String state, String stateLabel,
                    LocalDate end, Long daysLeft, String vendor) {
    }

    public static Coverage coverageOf(Equipment equipment,
                               List<ServiceContractEquipment> items,
                               LocalDate today) {
        ServiceContract covering = null;
        ServiceContract upcoming = null;
        ServiceContract expired = null;
        for (ServiceContractEquipment item : items) {
            ServiceContract contract = item.getContract();
            if (contract.getStatus() != ContractStatus.ACTIVE) {
                continue;
            }
            if (!today.isBefore(contract.getStartDate())
                    && !today.isAfter(contract.getEndDate())) {
                if (covering == null || contract.getEndDate()
                        .isAfter(covering.getEndDate())) {
                    covering = contract;
                }
            } else if (contract.getStartDate().isAfter(today)) {
                if (upcoming == null || contract.getStartDate()
                        .isBefore(upcoming.getStartDate())) {
                    upcoming = contract;
                }
            } else if (expired == null || contract.getEndDate()
                    .isAfter(expired.getEndDate())) {
                expired = contract;
            }
        }
        if (covering != null) {
            long daysLeft = ChronoUnit.DAYS.between(today,
                    covering.getEndDate());
            return new Coverage("CONTRACT",
                    daysLeft <= 90 ? "EXPIRING" : "ACTIVE",
                    daysLeft <= 90 ? "قرارداد رو به انقضا" : "قرارداد فعال",
                    covering.getEndDate(), daysLeft,
                    covering.getVendorName());
        }
        LocalDate warrantyEnd = equipment.getWarrantyEnd();
        boolean warrantyActive = warrantyEnd != null
                && !warrantyEnd.isBefore(today)
                && (equipment.getWarrantyStart() == null
                        || !equipment.getWarrantyStart().isAfter(today));
        if (warrantyActive) {
            long daysLeft = ChronoUnit.DAYS.between(today, warrantyEnd);
            return new Coverage("WARRANTY",
                    daysLeft <= 90 ? "EXPIRING" : "ACTIVE",
                    daysLeft <= 90 ? "گارانتی رو به انقضا" : "گارانتی فعال",
                    warrantyEnd, daysLeft, equipment.getWarrantyProvider());
        }
        if (upcoming != null) {
            return new Coverage("CONTRACT", "UPCOMING", "قرارداد شروع‌نشده",
                    upcoming.getEndDate(),
                    ChronoUnit.DAYS.between(today, upcoming.getEndDate()),
                    upcoming.getVendorName());
        }
        if (expired != null && (warrantyEnd == null
                || !expired.getEndDate().isBefore(warrantyEnd))) {
            return new Coverage("CONTRACT", "EXPIRED", "قرارداد منقضی",
                    expired.getEndDate(),
                    ChronoUnit.DAYS.between(today, expired.getEndDate()),
                    expired.getVendorName());
        }
        if (warrantyEnd != null && warrantyEnd.isBefore(today)) {
            return new Coverage("WARRANTY", "EXPIRED", "گارانتی تمام‌شده",
                    warrantyEnd, ChronoUnit.DAYS.between(today, warrantyEnd),
                    equipment.getWarrantyProvider());
        }
        return new Coverage("NONE", "NONE", "بدون پوشش فعال", null, null,
                null);
    }

    // ---------- گزارش و اکسل ----------

    @Transactional(readOnly = true)
    @Override
    public ContractDtos.Report report() {
        LocalDate today = LocalDate.now();
        List<ContractDtos.Summary> all = summaries();
        List<ServiceContract> contracts =
                contractRepository.findAllByOrderByEndDateAscIdAsc();
        long active = 0;
        long terminated = 0;
        long renewed = 0;
        long expiring90 = 0;
        long expiring30 = 0;
        long expiring7 = 0;
        long expired = 0;
        long upcoming = 0;
        BigDecimal totalActiveAmount = ZERO;
        BigDecimal annualActive = ZERO;
        Map<String, BigDecimal> annualByVendor = new LinkedHashMap<>();
        List<ContractDtos.Summary> expiringList = new ArrayList<>();
        List<ContractDtos.Summary> expiredList = new ArrayList<>();
        for (ContractDtos.Summary summary : all) {
            switch (summary.status()) {
                case "TERMINATED" -> terminated++;
                case "RENEWED" -> renewed++;
                default -> active++;
            }
            if (!"ACTIVE".equals(summary.status())) {
                continue;
            }
            totalActiveAmount = totalActiveAmount.add(summary.amount());
            switch (summary.expiryState()) {
                case "UPCOMING" -> upcoming++;
                case "EXPIRED" -> {
                    expired++;
                    expiredList.add(summary);
                }
                case "EXPIRING", "ACTIVE" -> {
                    if (summary.daysLeft() <= 90) {
                        expiring90++;
                        expiringList.add(summary);
                    }
                    if (summary.daysLeft() <= 30) {
                        expiring30++;
                    }
                    if (summary.daysLeft() <= 7) {
                        expiring7++;
                    }
                }
                default -> {
                }
            }
            if (!today.isBefore(summary.startDate())
                    && !today.isAfter(summary.endDate())) {
                annualActive = annualActive.add(summary.annualCost());
                annualByVendor.merge(summary.vendorName(),
                        summary.annualCost(), BigDecimal::add);
            }
        }
        long unpaidInstallments = 0;
        long overdueInstallments = 0;
        BigDecimal unpaidAmount = ZERO;
        for (ContractDtos.Summary summary : all) {
            if ("RENEWED".equals(summary.status())) {
                continue;
            }
            unpaidInstallments += summary.unpaidInstallments();
            overdueInstallments += summary.overdueInstallments();
            unpaidAmount = unpaidAmount.add(summary.unpaidAmount());
        }
        long warrantiesTotal = 0;
        long warrantiesActive = 0;
        long warrantiesExpiring90 = 0;
        long warrantiesExpired = 0;
        List<ContractDtos.WarrantyItem> warrantyExpiring = new ArrayList<>();
        for (Equipment equipment : equipmentRepository.findAll()) {
            if (equipment.getWarrantyEnd() == null
                    || equipment.getStatus() == EquipmentStatus.SCRAPPED) {
                continue;
            }
            warrantiesTotal++;
            long daysLeft = ChronoUnit.DAYS.between(today,
                    equipment.getWarrantyEnd());
            if (daysLeft < 0) {
                warrantiesExpired++;
            } else {
                warrantiesActive++;
                if (daysLeft <= 90) {
                    warrantiesExpiring90++;
                    warrantyExpiring.add(toWarrantyItem(equipment, today));
                }
            }
        }
        warrantyExpiring.sort(Comparator.comparing(
                ContractDtos.WarrantyItem::warrantyEnd));
        return new ContractDtos.Report(all.size(), active, terminated,
                renewed, expiring90, expiring30, expiring7, expired, upcoming,
                money(totalActiveAmount), money(annualActive),
                unpaidInstallments, overdueInstallments, money(unpaidAmount),
                warrantiesTotal, warrantiesActive, warrantiesExpiring90,
                warrantiesExpired, annualByVendor, annualCosts(contracts),
                expiringList, expiredList, warrantyExpiring);
    }

    /** سهم هزینه هر سال تقویمی از قراردادها، به نسبت روزهای همان سال. */
    private List<ContractDtos.YearCost> annualCosts(
            List<ServiceContract> contracts) {
        Map<Integer, BigDecimal> amounts = new TreeMap<>();
        Map<Integer, Integer> counts = new TreeMap<>();
        for (ServiceContract contract : contracts) {
            long duration = durationDays(contract);
            BigDecimal assigned = ZERO;
            int lastYear = contract.getEndDate().getYear();
            for (int year = contract.getStartDate().getYear();
                    year <= lastYear; year++) {
                LocalDate from = contract.getStartDate()
                        .isAfter(LocalDate.of(year, 1, 1))
                        ? contract.getStartDate() : LocalDate.of(year, 1, 1);
                LocalDate to = contract.getEndDate()
                        .isBefore(LocalDate.of(year + 1, 1, 1))
                        ? contract.getEndDate() : LocalDate.of(year + 1, 1, 1);
                long overlap = ChronoUnit.DAYS.between(from, to);
                if (overlap <= 0 && year != lastYear) {
                    continue;
                }
                BigDecimal share = year == lastYear
                        ? amountOf(contract).subtract(assigned)
                        : money(amountOf(contract)
                                .multiply(BigDecimal.valueOf(overlap))
                                .divide(BigDecimal.valueOf(duration), 2,
                                        RoundingMode.HALF_UP));
                assigned = assigned.add(share);
                amounts.merge(year, share, BigDecimal::add);
                counts.merge(year, 1, Integer::sum);
            }
        }
        return amounts.entrySet().stream()
                .map(e -> new ContractDtos.YearCost(e.getKey(),
                        money(e.getValue()), counts.get(e.getKey())))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public byte[] reportExcel() {
        ContractDtos.Report report = report();
        List<ContractDtos.Summary> all = summaries();
        Map<Long, List<ServiceContractEquipment>> itemsByContract =
                itemsByContract();
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(workbook);

            Sheet summary = workbook.createSheet("خلاصه");
            summary.setRightToLeft(true);
            writeRow(summary, 0, header, "شاخص", "مقدار");
            int r = 1;
            r = writeRow(summary, r, null, "کل قراردادها", report.totalContracts());
            r = writeRow(summary, r, null, "قرارداد فعال", report.activeContracts());
            r = writeRow(summary, r, null, "قرارداد تمدیدشده", report.renewedContracts());
            r = writeRow(summary, r, null, "قرارداد فسخ‌شده", report.terminatedContracts());
            r = writeRow(summary, r, null, "رو به انقضا در ۹۰ روز آینده", report.expiringIn90());
            r = writeRow(summary, r, null, "رو به انقضا در ۳۰ روز آینده", report.expiringIn30());
            r = writeRow(summary, r, null, "رو به انقضا در ۷ روز آینده", report.expiringIn7());
            r = writeRow(summary, r, null, "قرارداد منقضی و تمدیدنشده (معوق)", report.expiredContracts());
            r = writeRow(summary, r, null, "مبلغ کل قراردادهای فعال (تومان)", report.totalActiveAmount());
            r = writeRow(summary, r, null, "هزینه سالانه قراردادهای جاری (تومان)", report.annualCostActive());
            r = writeRow(summary, r, null, "قسط پرداخت‌نشده", report.unpaidInstallments());
            r = writeRow(summary, r, null, "قسط معوق", report.overdueInstallments());
            r = writeRow(summary, r, null, "مبلغ اقساط پرداخت‌نشده (تومان)", report.unpaidAmount());
            r = writeRow(summary, r, null, "گارانتی فعال", report.warrantiesActive());
            r = writeRow(summary, r, null, "گارانتی رو به انقضا در ۹۰ روز آینده", report.warrantiesExpiringIn90());
            r = writeRow(summary, r, null, "گارانتی تمام‌شده", report.warrantiesExpired());
            autoSize(summary, 2);

            Sheet contractsSheet = workbook.createSheet("قراردادها");
            contractsSheet.setRightToLeft(true);
            writeContractHeader(contractsSheet, header);
            r = 1;
            for (ContractDtos.Summary contract : all) {
                r = writeContractRow(contractsSheet, r, contract);
            }
            autoSize(contractsSheet, 14);

            Sheet expiring = workbook.createSheet("رو به انقضا و معوق");
            expiring.setRightToLeft(true);
            writeContractHeader(expiring, header);
            r = 1;
            for (ContractDtos.Summary contract : report.expiredList()) {
                r = writeContractRow(expiring, r, contract);
            }
            for (ContractDtos.Summary contract : report.expiringList()) {
                r = writeContractRow(expiring, r, contract);
            }
            autoSize(expiring, 14);

            Sheet annual = workbook.createSheet("هزینه سالانه");
            annual.setRightToLeft(true);
            writeRow(annual, 0, header, "سال", "هزینه قراردادها در این سال (تومان)",
                    "تعداد قرارداد");
            r = 1;
            for (ContractDtos.YearCost yearCost : report.annualCosts()) {
                r = writeRow(annual, r, null, yearCost.year(),
                        yearCost.amount(), yearCost.contractCount());
            }
            r = writeRow(annual, r, header, "شرکت طرف قرارداد",
                    "هزینه سالانه جاری (تومان)", "");
            for (Map.Entry<String, BigDecimal> entry
                    : report.annualCostByVendor().entrySet()) {
                r = writeRow(annual, r, null, entry.getKey(),
                        money(entry.getValue()), "");
            }
            autoSize(annual, 3);

            Sheet equipmentSheet = workbook.createSheet("هزینه هر دستگاه");
            equipmentSheet.setRightToLeft(true);
            writeRow(equipmentSheet, 0, header, "شماره قرارداد", "شرکت",
                    "کد دستگاه", "نام دستگاه", "شروع پوشش", "پایان پوشش",
                    "سهم هزینه دستگاه (تومان)", "هزینه سالانه سهم (تومان)",
                    "وضعیت قرارداد");
            r = 1;
            for (ServiceContract contract
                    : contractRepository.findAllByOrderByEndDateAscIdAsc()) {
                List<ServiceContractEquipment> items = itemsByContract
                        .getOrDefault(contract.getId(), List.of());
                Map<Long, BigDecimal> shares = shareAmounts(contract, items);
                for (ServiceContractEquipment item : items) {
                    Equipment e = item.getEquipment();
                    BigDecimal share = shares.getOrDefault(e.getId(), ZERO);
                    r = writeRow(equipmentSheet, r, null,
                            contract.getContractNo(), contract.getVendorName(),
                            e.getCode(), e.getName(),
                            JalaliDate.format(item.getCoverFrom() == null
                                    ? contract.getStartDate()
                                    : item.getCoverFrom()),
                            JalaliDate.format(item.getCoverTo() == null
                                    ? contract.getEndDate() : item.getCoverTo()),
                            share, annualCost(share, contract),
                            contract.getStatus().label());
                }
            }
            autoSize(equipmentSheet, 9);

            Sheet warranties = workbook.createSheet("گارانتی‌ها");
            warranties.setRightToLeft(true);
            writeRow(warranties, 0, header, "کد دستگاه", "نام دستگاه", "مدل",
                    "محل", "مسئول دستگاه", "شروع گارانتی", "پایان گارانتی",
                    "شرکت گارانتی‌کننده", "وضعیت", "روز مانده", "شرایط گارانتی");
            r = 1;
            LocalDate today = LocalDate.now();
            List<Equipment> withWarranty = equipmentRepository.findAll()
                    .stream()
                    .filter(e -> e.getWarrantyEnd() != null
                            && e.getStatus() != EquipmentStatus.SCRAPPED)
                    .sorted(Comparator.comparing(Equipment::getWarrantyEnd))
                    .toList();
            for (Equipment e : withWarranty) {
                ContractDtos.WarrantyItem w = toWarrantyItem(e, today);
                r = writeRow(warranties, r, null, w.equipmentCode(),
                        w.equipmentName(), nullToEmpty(w.model()),
                        nullToEmpty(w.locationName()),
                        nullToEmpty(w.responsibleUserName()),
                        w.warrantyStart() == null ? ""
                                : JalaliDate.format(w.warrantyStart()),
                        JalaliDate.format(w.warrantyEnd()),
                        nullToEmpty(w.provider()), w.stateLabel(),
                        w.daysLeft(), nullToEmpty(w.terms()));
            }
            autoSize(warranties, 11);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "ساخت فایل اکسل گزارش قرارداد و گارانتی ممکن نشد", ex);
        }
    }

    private void writeContractHeader(Sheet sheet, CellStyle header) {
        writeRow(sheet, 0, header, "شماره قرارداد", "عنوان", "شرکت طرف قرارداد",
                "سطح خدمت", "زمان پاسخ (ساعت)", "شروع", "پایان", "وضعیت انقضا",
                "روز مانده", "مبلغ کل (تومان)", "هزینه سالانه (تومان)",
                "دستگاه‌های تحت پوشش", "اقساط پرداخت‌نشده",
                "مبلغ پرداخت‌نشده (تومان)");
    }

    private int writeContractRow(Sheet sheet, int rowIndex,
                                 ContractDtos.Summary contract) {
        return writeRow(sheet, rowIndex, null, contract.contractNo(),
                nullToEmpty(contract.title()), contract.vendorName(),
                contract.serviceLevelLabel(),
                contract.responseTimeHours() == null ? ""
                        : contract.responseTimeHours(),
                JalaliDate.format(contract.startDate()),
                JalaliDate.format(contract.endDate()),
                contract.expiryStateLabel(), contract.daysLeft(),
                contract.amount(), contract.annualCost(),
                String.join("، ", contract.equipmentCodes()),
                contract.unpaidInstallments(), contract.unpaidAmount());
    }

    private CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private int writeRow(Sheet sheet, int rowIndex, CellStyle style,
                         Object... values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object value = values[i];
            if (value instanceof BigDecimal decimal) {
                cell.setCellValue(decimal.doubleValue());
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(value == null ? "" : value.toString());
            }
            if (style != null) {
                cell.setCellStyle(style);
            }
        }
        return rowIndex + 1;
    }

    private void autoSize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.autoSizeColumn(i);
            if (sheet.getColumnWidth(i) > 12000) {
                sheet.setColumnWidth(i, 12000);
            }
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    // ---------- نگاشت ----------

    private List<ContractDtos.Summary> summaries() {
        Map<Long, List<ServiceContractEquipment>> itemsByContract =
                itemsByContract();
        Map<Long, List<ServiceContractInstallment>> installmentsByContract =
                new LinkedHashMap<>();
        for (ServiceContractInstallment installment
                : installmentRepository.findAll()) {
            installmentsByContract
                    .computeIfAbsent(installment.getContract().getId(),
                            k -> new ArrayList<>())
                    .add(installment);
        }
        List<ServiceContract> contracts =
                contractRepository.findAllByOrderByEndDateAscIdAsc();
        Map<Long, ServiceContract> nextByPrevious = new LinkedHashMap<>();
        for (ServiceContract contract : contracts) {
            if (contract.getPreviousContract() != null) {
                nextByPrevious.put(contract.getPreviousContract().getId(),
                        contract);
            }
        }
        LocalDate today = LocalDate.now();
        return contracts.stream()
                .map(contract -> toSummary(contract,
                        itemsByContract.getOrDefault(contract.getId(),
                                List.of()),
                        installmentsByContract.getOrDefault(contract.getId(),
                                List.of()),
                        nextByPrevious.get(contract.getId()), today))
                .toList();
    }

    private Map<Long, List<ServiceContractEquipment>> itemsByContract() {
        Map<Long, List<ServiceContractEquipment>> map = new LinkedHashMap<>();
        for (ServiceContractEquipment item : itemRepository.findAll()) {
            map.computeIfAbsent(item.getContract().getId(),
                    k -> new ArrayList<>()).add(item);
        }
        return map;
    }

    private ContractDtos.Detail toDetail(ServiceContract contract) {
        List<ServiceContractEquipment> items =
                itemRepository.findByContractId(contract.getId());
        Map<Long, BigDecimal> shares = shareAmounts(contract, items);
        List<ContractDtos.EquipmentItem> equipmentRows = items.stream()
                .sorted(Comparator.comparing(
                        item -> item.getEquipment().getCode()))
                .map(item -> {
                    Equipment e = item.getEquipment();
                    BigDecimal share = shares.getOrDefault(e.getId(), ZERO);
                    return new ContractDtos.EquipmentItem(e.getId(),
                            e.getCode(), e.getName(), e.getModel(),
                            e.getSerialNo(),
                            e.getLocation() == null ? null
                                    : e.getLocation().getName(),
                            e.getResponsibleUser() == null ? null
                                    : e.getResponsibleUser().getFullName(),
                            item.getCoverFrom(), item.getCoverTo(),
                            item.getAllocatedAmount(), share,
                            annualCost(share, contract));
                })
                .toList();
        LocalDate today = LocalDate.now();
        List<ContractDtos.InstallmentItem> installmentRows =
                installmentRepository
                        .findByContractIdOrderByInstallmentNoAsc(
                                contract.getId())
                        .stream()
                        .map(i -> new ContractDtos.InstallmentItem(i.getId(),
                                i.getInstallmentNo(), i.getDueDate(),
                                money(i.getAmount()), i.isPaid(),
                                i.getPaidDate(),
                                !i.isPaid() && i.getDueDate().isBefore(today),
                                i.getNote()))
                        .toList();
        List<ContractDtos.HistoryItem> historyRows = historyRepository
                .findByContractIdOrderByChangedAtAscIdAsc(contract.getId())
                .stream()
                .map(h -> new ContractDtos.HistoryItem(h.getId(),
                        h.getAction().name(), h.getAction().label(),
                        h.getRelatedContract() == null ? null
                                : h.getRelatedContract().getId(),
                        h.getRelatedContract() == null ? null
                                : h.getRelatedContract().getContractNo(),
                        h.getChangedBy() == null ? null
                                : h.getChangedBy().getFullName(),
                        h.getChangedAt(), h.getNote()))
                .toList();
        List<ContractDtos.NoticeLog> logs = notificationLogRepository
                .findTop50ByServiceContractIdOrderByCreatedAtDescIdDesc(
                        contract.getId())
                .stream().map(this::toNoticeLog).toList();
        ServiceContract next = contractRepository
                .findByPreviousContractId(contract.getId()).stream()
                .findFirst().orElse(null);
        return new ContractDtos.Detail(
                toSummary(contract, items,
                        installmentRepository
                                .findByContractIdOrderByInstallmentNoAsc(
                                        contract.getId()),
                        next, today),
                equipmentRows, installmentRows, historyRows, logs,
                canManage());
    }

    private ContractDtos.Summary toSummary(
            ServiceContract contract, List<ServiceContractEquipment> items,
            List<ServiceContractInstallment> installments,
            ServiceContract next, LocalDate today) {
        int paid = 0;
        int overdue = 0;
        BigDecimal paidAmount = ZERO;
        BigDecimal unpaidAmount = ZERO;
        for (ServiceContractInstallment installment : installments) {
            if (installment.isPaid()) {
                paid++;
                paidAmount = paidAmount.add(installment.getAmount());
            } else {
                unpaidAmount = unpaidAmount.add(installment.getAmount());
                if (installment.getDueDate().isBefore(today)) {
                    overdue++;
                }
            }
        }
        long daysLeft = ChronoUnit.DAYS.between(today, contract.getEndDate());
        String expiryState = expiryState(contract, today, daysLeft);
        return new ContractDtos.Summary(
                contract.getId(), contract.getContractNo(), contract.getTitle(),
                contract.getVendorName(), contract.getVendorContactName(),
                contract.getVendorPhone(), contract.getVendorEmail(),
                contract.getStartDate(), contract.getEndDate(),
                money(amountOf(contract)),
                annualCost(amountOf(contract), contract),
                contract.getServiceLevel().name(),
                contract.getServiceLevel().label(),
                contract.getResponseTimeHours(), contract.isCoversParts(),
                contract.isCoversLabor(), contract.isCoversLoaner(),
                contract.isCoversPm(), contract.getInstallmentCount(),
                paid, installments.size() - paid, overdue, money(paidAmount),
                money(unpaidAmount), contract.getStatus().name(),
                contract.getStatus().label(), expiryState,
                expiryStateLabel(expiryState), daysLeft, items.size(),
                items.stream().map(item -> item.getEquipment().getCode())
                        .sorted().toList(),
                contract.getPreviousContract() == null ? null
                        : contract.getPreviousContract().getId(),
                contract.getPreviousContract() == null ? null
                        : contract.getPreviousContract().getContractNo(),
                next == null ? null : next.getId(),
                next == null ? null : next.getContractNo(),
                contract.getNotes(),
                contract.getCreatedBy() == null ? null
                        : contract.getCreatedBy().getFullName(),
                contract.getCreatedAt(),
                contract.getTerminatedBy() == null ? null
                        : contract.getTerminatedBy().getFullName(),
                contract.getTerminatedAt(), contract.getTerminationReason());
    }

    private ContractDtos.EquipmentContractItem toEquipmentContractItem(
            ServiceContract contract, BigDecimal share, BigDecimal annualShare,
            LocalDate today) {
        long daysLeft = ChronoUnit.DAYS.between(today, contract.getEndDate());
        String expiryState = expiryState(contract, today, daysLeft);
        return new ContractDtos.EquipmentContractItem(contract.getId(),
                contract.getContractNo(), contract.getTitle(),
                contract.getVendorName(), contract.getStartDate(),
                contract.getEndDate(), money(amountOf(contract)), share,
                annualShare, contract.getServiceLevel().label(),
                contract.getResponseTimeHours(), contract.isCoversParts(),
                contract.isCoversLabor(), contract.isCoversLoaner(),
                contract.isCoversPm(), contract.getStatus().name(),
                contract.getStatus().label(), expiryState,
                expiryStateLabel(expiryState), daysLeft,
                contract.getPreviousContract() == null ? null
                        : contract.getPreviousContract().getContractNo());
    }

    private ContractDtos.WarrantyItem toWarrantyItem(Equipment equipment,
                                                     LocalDate today) {
        Long daysLeft = equipment.getWarrantyEnd() == null ? null
                : ChronoUnit.DAYS.between(today, equipment.getWarrantyEnd());
        String state;
        String stateLabel;
        if (daysLeft == null) {
            state = "NONE";
            stateLabel = "بدون گارانتی";
        } else if (daysLeft < 0) {
            state = "EXPIRED";
            stateLabel = "گارانتی تمام‌شده";
        } else if (equipment.getWarrantyStart() != null
                && equipment.getWarrantyStart().isAfter(today)) {
            state = "UPCOMING";
            stateLabel = "گارانتی شروع‌نشده";
        } else if (daysLeft <= 90) {
            state = "EXPIRING";
            stateLabel = "گارانتی رو به انقضا";
        } else {
            state = "ACTIVE";
            stateLabel = "گارانتی فعال";
        }
        return new ContractDtos.WarrantyItem(equipment.getId(),
                equipment.getCode(), equipment.getName(), equipment.getModel(),
                equipment.getLocation() == null ? null
                        : equipment.getLocation().getName(),
                equipment.getResponsibleUser() == null ? null
                        : equipment.getResponsibleUser().getFullName(),
                equipment.getWarrantyStart(), equipment.getWarrantyEnd(),
                equipment.getWarrantyProvider(), equipment.getWarrantyTerms(),
                daysLeft, state, stateLabel);
    }

    private ContractDtos.NoticeLog toNoticeLog(NotificationLog log) {
        return new ContractDtos.NoticeLog(log.getId(), log.getTriggerKey(),
                log.getRecipientName(), log.getDestination(),
                log.getChannel().name(), log.getStatus().name(),
                log.getErrorMessage(), log.getCreatedAt());
    }

    private static String expiryState(ServiceContract contract,
                                      LocalDate today, long daysLeft) {
        if (contract.getStatus() == ContractStatus.TERMINATED) {
            return "TERMINATED";
        }
        if (contract.getStatus() == ContractStatus.RENEWED) {
            return "RENEWED";
        }
        if (contract.getStartDate().isAfter(today)) {
            return "UPCOMING";
        }
        if (daysLeft < 0) {
            return "EXPIRED";
        }
        return daysLeft <= 90 ? "EXPIRING" : "ACTIVE";
    }

    private static String expiryStateLabel(String expiryState) {
        return switch (expiryState) {
            case "UPCOMING" -> "شروع‌نشده";
            case "EXPIRING" -> "رو به انقضا";
            case "EXPIRED" -> "منقضی (معوق)";
            case "TERMINATED" -> "فسخ‌شده";
            case "RENEWED" -> "تمدیدشده";
            default -> "فعال";
        };
    }

    // ---------- هزینه ----------

    /** طول قرارداد به روز (پایان منهای شروع)؛ دست‌کم یک روز. */
    static long durationDays(ServiceContract contract) {
        return Math.max(1, ChronoUnit.DAYS.between(contract.getStartDate(),
                contract.getEndDate()));
    }

    /** هزینه سالانه: مبلغ × ۳۶۵ ÷ طول قرارداد به روز. */
    static BigDecimal annualCost(BigDecimal amount, ServiceContract contract) {
        if (amount == null) {
            return ZERO;
        }
        return money(amount.multiply(BigDecimal.valueOf(365))
                .divide(BigDecimal.valueOf(durationDays(contract)), 2,
                        RoundingMode.HALF_UP));
    }

    /**
     * سهم هزینه هر دستگاه از مبلغ کل: سهم دستی ثبت‌شده همان است و
     * باقی‌مانده مبلغ بین دستگاه‌های بدون سهم مساوی تقسیم می‌شود.
     */
    static Map<Long, BigDecimal> shareAmounts(
            ServiceContract contract, List<ServiceContractEquipment> items) {
        Map<Long, BigDecimal> shares = new LinkedHashMap<>();
        if (items.isEmpty()) {
            return shares;
        }
        BigDecimal allocatedSum = ZERO;
        List<ServiceContractEquipment> unallocated = new ArrayList<>();
        for (ServiceContractEquipment item : items) {
            if (item.getAllocatedAmount() != null) {
                shares.put(item.getEquipment().getId(),
                        money(item.getAllocatedAmount()));
                allocatedSum = allocatedSum.add(item.getAllocatedAmount());
            } else {
                unallocated.add(item);
            }
        }
        if (!unallocated.isEmpty()) {
            BigDecimal remainder = amountOf(contract).subtract(allocatedSum);
            if (remainder.signum() < 0) {
                remainder = ZERO;
            }
            BigDecimal each = remainder.divide(
                    BigDecimal.valueOf(unallocated.size()), 2,
                    RoundingMode.HALF_UP);
            BigDecimal assigned = ZERO;
            for (int i = 0; i < unallocated.size(); i++) {
                BigDecimal share = i == unallocated.size() - 1
                        ? money(remainder.subtract(assigned)) : each;
                assigned = assigned.add(share);
                shares.put(unallocated.get(i).getEquipment().getId(), share);
            }
        }
        return shares;
    }

    private static BigDecimal amountOf(ServiceContract contract) {
        return contract.getAmount() == null ? ZERO : contract.getAmount();
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? ZERO
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    // ---------- اعتبارسنجی و ذخیره ----------

    private List<Equipment> validateSave(ContractDtos.Save dto,
                                         boolean equipmentRequired) {
        if (!dto.endDate().isAfter(dto.startDate())) {
            throw new IllegalArgumentException(
                    "تاریخ پایان قرارداد باید بعد از تاریخ شروع باشد");
        }
        if (dto.amount().signum() < 0) {
            throw new IllegalArgumentException(
                    "مبلغ قرارداد نمی‌تواند منفی باشد");
        }
        int installmentCount = installmentCountOf(dto);
        if (installmentCount < 1 || installmentCount > 60) {
            throw new IllegalArgumentException(
                    "تعداد اقساط باید بین ۱ تا ۶۰ باشد");
        }
        if (dto.responseTimeHours() != null
                && (dto.responseTimeHours() < 1
                        || dto.responseTimeHours() > 720)) {
            throw new IllegalArgumentException(
                    "زمان پاسخ باید بین ۱ تا ۷۲۰ ساعت باشد");
        }
        parseServiceLevel(dto.serviceLevel());
        List<ContractDtos.EquipmentInput> inputs = dto.equipment() == null
                ? List.of() : dto.equipment();
        if (equipmentRequired && inputs.isEmpty()) {
            throw new IllegalArgumentException(
                    "دست‌کم یک دستگاه تحت پوشش قرارداد انتخاب کنید");
        }
        Set<Long> seen = new LinkedHashSet<>();
        List<Equipment> equipment = new ArrayList<>();
        BigDecimal allocatedSum = ZERO;
        for (ContractDtos.EquipmentInput input : inputs) {
            if (!seen.add(input.equipmentId())) {
                throw new IllegalArgumentException(
                        "یک دستگاه دوبار در قرارداد آمده است");
            }
            equipment.add(findEquipment(input.equipmentId()));
            if (input.allocatedAmount() != null) {
                if (input.allocatedAmount().signum() < 0) {
                    throw new IllegalArgumentException(
                            "سهم هزینه دستگاه نمی‌تواند منفی باشد");
                }
                allocatedSum = allocatedSum.add(input.allocatedAmount());
            }
        }
        if (allocatedSum.compareTo(dto.amount()) > 0) {
            throw new IllegalArgumentException("جمع سهم هزینه دستگاه‌ها "
                    + "از مبلغ کل قرارداد بیشتر است");
        }
        return equipment;
    }

    private void applySave(ServiceContract contract, ContractDtos.Save dto) {
        contract.setContractNo(dto.contractNo().trim());
        contract.setTitle(blankToNull(dto.title()));
        contract.setVendorName(dto.vendorName().trim());
        contract.setVendorContactName(blankToNull(dto.vendorContactName()));
        contract.setVendorPhone(blankToNull(dto.vendorPhone()));
        contract.setVendorEmail(blankToNull(dto.vendorEmail()));
        contract.setStartDate(dto.startDate());
        contract.setEndDate(dto.endDate());
        contract.setAmount(money(dto.amount()));
        contract.setServiceLevel(parseServiceLevel(dto.serviceLevel()));
        contract.setResponseTimeHours(dto.responseTimeHours());
        contract.setCoversParts(Boolean.TRUE.equals(dto.coversParts()));
        contract.setCoversLabor(!Boolean.FALSE.equals(dto.coversLabor()));
        contract.setCoversLoaner(Boolean.TRUE.equals(dto.coversLoaner()));
        contract.setCoversPm(Boolean.TRUE.equals(dto.coversPm()));
        contract.setInstallmentCount(installmentCountOf(dto));
        contract.setNotes(blankToNull(dto.notes()));
    }

    private void replaceEquipment(ServiceContract contract,
                                  List<ContractDtos.EquipmentInput> inputs,
                                  List<Equipment> equipment) {
        List<ServiceContractEquipment> existing =
                itemRepository.findByContractId(contract.getId());
        if (!existing.isEmpty()) {
            itemRepository.deleteAll(existing);
            itemRepository.flush();
        }
        Map<Long, Equipment> byId = equipment.stream()
                .collect(Collectors.toMap(Equipment::getId, e -> e));
        for (ContractDtos.EquipmentInput input : inputs) {
            ServiceContractEquipment item = new ServiceContractEquipment();
            item.setId(new ServiceContractEquipmentId(contract.getId(),
                    input.equipmentId()));
            item.setContract(contract);
            item.setEquipment(byId.get(input.equipmentId()));
            item.setCoverFrom(contract.getStartDate());
            item.setCoverTo(contract.getEndDate());
            item.setAllocatedAmount(input.allocatedAmount() == null ? null
                    : money(input.allocatedAmount()));
            itemRepository.save(item);
        }
    }

    /**
     * ساخت اقساط از مبلغ کل: قسط اول ابتدای قرارداد و بقیه با فاصله
     * برابر در طول قرارداد؛ باقی‌مانده تقسیم روی قسط آخر می‌نشیند.
     */
    private void generateInstallments(ServiceContract contract) {
        List<ServiceContractInstallment> existing = installmentRepository
                .findByContractIdOrderByInstallmentNoAsc(contract.getId());
        if (!existing.isEmpty()) {
            installmentRepository.deleteAll(existing);
            installmentRepository.flush();
        }
        int count = contract.getInstallmentCount();
        BigDecimal amount = amountOf(contract);
        BigDecimal each = amount.divide(BigDecimal.valueOf(count), 2,
                RoundingMode.DOWN);
        long duration = durationDays(contract);
        for (int i = 0; i < count; i++) {
            ServiceContractInstallment installment =
                    new ServiceContractInstallment();
            installment.setContract(contract);
            installment.setInstallmentNo(i + 1);
            installment.setDueDate(contract.getStartDate()
                    .plusDays(duration * i / count));
            installment.setAmount(i == count - 1
                    ? money(amount.subtract(each
                            .multiply(BigDecimal.valueOf(count - 1))))
                    : each);
            installment.setPaid(false);
            installmentRepository.save(installment);
        }
    }

    private void addHistory(ServiceContract contract,
                            ContractHistoryAction action,
                            ServiceContract related, String note) {
        ServiceContractHistory history = new ServiceContractHistory();
        history.setContract(contract);
        history.setAction(action);
        history.setRelatedContract(related);
        history.setChangedBy(currentUser());
        history.setChangedAt(LocalDateTime.now());
        history.setNote(note);
        historyRepository.save(history);
    }

    // ---------- کمک‌کننده‌ها ----------

    /** مسئولان دستگاه‌ها + سرپرست‌های نت. */
    private Set<Long> recipientIds(List<User> responsibleUsers) {
        Set<Long> ids = new LinkedHashSet<>();
        for (User responsible : responsibleUsers) {
            if (responsible != null && responsible.isActive()) {
                ids.add(responsible.getId());
            }
        }
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            ids.add(supervisor.getId());
        }
        return ids;
    }

    private List<User> usersOf(Set<Long> ids) {
        return ids.stream()
                .map(id -> userRepository.findById(id).orElse(null))
                .filter(user -> user != null && user.isActive())
                .toList();
    }

    private ContractDtos.NoticeSummary noticeSummary(
            int inApp, List<ReminderDtos.LogResponse> logs) {
        Map<String, Long> byStatus = logs.stream().collect(
                Collectors.groupingBy(ReminderDtos.LogResponse::status,
                        LinkedHashMap::new, Collectors.counting()));
        String summary = "اعلان داخل برنامه برای " + inApp
                + " نفر ساخته شد؛ " + logs.size()
                + " لاگ ایمیل/پیامک از مسیر یادآوری ثبت شد"
                + (byStatus.isEmpty() ? "."
                        : " (" + byStatus.entrySet().stream()
                                .map(e -> e.getKey() + ": " + e.getValue())
                                .collect(Collectors.joining("، ")) + ").");
        return new ContractDtos.NoticeSummary(inApp, logs.size(), byStatus,
                summary);
    }

    private ServiceContract findContract(Long contractId) {
        return contractRepository.findById(contractId)
                .orElseThrow(() -> new NotFoundException(
                        "قرارداد یافت نشد: " + contractId));
    }

    private Equipment findEquipment(Long equipmentId) {
        return equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException(
                        "دستگاه یافت نشد: " + equipmentId));
    }

    private void requireActive(ServiceContract contract, String action) {
        if (contract.getStatus() != ContractStatus.ACTIVE) {
            throw new ConflictException("قرارداد "
                    + contract.getStatus().label() + " است و " + action
                    + " روی آن ممکن نیست.");
        }
    }

    private static int installmentCountOf(ContractDtos.Save dto) {
        return dto.installmentCount() == null ? 1 : dto.installmentCount();
    }

    private static ServiceLevel parseServiceLevel(String value) {
        if (value == null || value.isBlank()) {
            return ServiceLevel.STANDARD;
        }
        try {
            return ServiceLevel.valueOf(value.trim().toUpperCase());
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "سطح خدمت نامعتبر است: " + value);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private boolean canManage() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> MANAGE_AUTHORITIES.contains(a.getAuthority()));
    }

    private void requireManage() {
        if (!canManage()) {
            throw new ForbiddenException("ثبت و مدیریت قرارداد و گارانتی "
                    + "فقط برای سرپرست نت و مدیر سیستم است.");
        }
    }

    private User currentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof AppUserDetails details) {
            return userRepository.findById(details.getUserId()).orElse(null);
        }
        return null;
    }
}
