package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.contract.model.Recall;
import ir.negahdar.salamat.modules.contract.model.RecallActionStatus;
import ir.negahdar.salamat.modules.contract.model.RecallEquipment;
import ir.negahdar.salamat.modules.contract.model.RecallStatus;
import ir.negahdar.salamat.modules.contract.model.ContractStatus;
import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipment;
import ir.negahdar.salamat.modules.contract.repository.RecallEquipmentRepository;
import ir.negahdar.salamat.modules.contract.repository.RecallRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractEquipmentRepository;
import ir.negahdar.salamat.modules.contract.repository.ServiceContractRepository;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.inventory.model.Part;
import ir.negahdar.salamat.modules.inventory.repository.PartPurchaseOrderRepository;
import ir.negahdar.salamat.modules.inventory.repository.PartRepository;
import ir.negahdar.salamat.modules.loaner.model.LoanerAssignment;
import ir.negahdar.salamat.modules.loaner.repository.LoanerAssignmentRepository;
import ir.negahdar.salamat.modules.missing.model.MissingCase;
import ir.negahdar.salamat.modules.missing.model.MissingCaseState;
import ir.negahdar.salamat.modules.missing.repository.MissingCaseRepository;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.notification.model.NotificationChannel;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import ir.negahdar.salamat.modules.notification.model.NotificationStatus;
import ir.negahdar.salamat.modules.notification.model.RecipientMode;
import ir.negahdar.salamat.modules.notification.model.ReminderChannel;
import ir.negahdar.salamat.modules.notification.model.ReminderSettings;
import ir.negahdar.salamat.modules.notification.repository.NotificationLogRepository;
import ir.negahdar.salamat.modules.notification.repository.ReminderSettingsRepository;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.samemodel.model.SameModelGroupAction;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * منطق یادآوری سررسید: هر روز برنامه‌های فعال نت برنامه‌ای بررسی می‌شوند؛
 * اگر فاصله تا سررسید یکی از روزهای تنظیم‌شده باشد (یا برنامه عقب افتاده
 * باشد و نوبت تکرارش رسیده باشد) برای مسئول تجهیز و/یا سرپرست نت،
 * از کانال انتخاب‌شده پیام ساخته می‌شود. هر ارسال در لاگ ثبت می‌شود و
 * همان یادآوری به همان گیرنده از همان کانال دوبار فرستاده نمی‌شود.
 * در حالت تست (dry-run) پیام فقط ثبت می‌شود و ارسال واقعی انجام نمی‌شود.
 */
@Service
@Transactional
public class ReminderServiceImpl implements ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderServiceImpl.class);
    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";
    private static final String EMAIL_SUBJECT = "یادآوری سررسید سرویس دوره‌ای — نگهدار سلامت";

    private final ReminderSettingsRepository settingsRepository;
    private final NotificationLogRepository logRepository;
    private final PmPlanRepository pmPlanRepository;
    private final UserRepository userRepository;
    private final NotificationProperties properties;
    private final EmailSettingsService emailSettings;
    private final RecallRepository recallRepository;
    private final RecallEquipmentRepository recallEquipmentRepository;
    private final ServiceContractRepository contractRepository;
    private final ServiceContractEquipmentRepository contractEquipmentRepository;
    private final EquipmentRepository equipmentRepository;
    private final LoanerAssignmentRepository loanerAssignmentRepository;
    private final MissingCaseRepository missingCaseRepository;
    private final PartRepository partRepository;
    private final PartPurchaseOrderRepository partOrderRepository;
    private final InAppNotificationService inAppNotificationService;
    private final Map<NotificationChannel, ChannelSender> senders;

    public ReminderServiceImpl(ReminderSettingsRepository settingsRepository,
                               NotificationLogRepository logRepository,
                               PmPlanRepository pmPlanRepository,
                               UserRepository userRepository,
                               NotificationProperties properties,
                               EmailSettingsService emailSettings,
                               RecallRepository recallRepository,
                               RecallEquipmentRepository recallEquipmentRepository,
                               ServiceContractRepository contractRepository,
                               ServiceContractEquipmentRepository contractEquipmentRepository,
                               EquipmentRepository equipmentRepository,
                               LoanerAssignmentRepository loanerAssignmentRepository,
                               MissingCaseRepository missingCaseRepository,
                               PartRepository partRepository,
                               PartPurchaseOrderRepository partOrderRepository,
                               InAppNotificationService inAppNotificationService,
                               List<ChannelSender> channelSenders) {
        this.settingsRepository = settingsRepository;
        this.logRepository = logRepository;
        this.pmPlanRepository = pmPlanRepository;
        this.userRepository = userRepository;
        this.properties = properties;
        this.emailSettings = emailSettings;
        this.recallRepository = recallRepository;
        this.recallEquipmentRepository = recallEquipmentRepository;
        this.contractRepository = contractRepository;
        this.contractEquipmentRepository = contractEquipmentRepository;
        this.equipmentRepository = equipmentRepository;
        this.loanerAssignmentRepository = loanerAssignmentRepository;
        this.missingCaseRepository = missingCaseRepository;
        this.partRepository = partRepository;
        this.partOrderRepository = partOrderRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.senders = new EnumMap<>(NotificationChannel.class);
        for (ChannelSender sender : channelSenders) {
            this.senders.put(sender.channel(), sender);
        }
    }

    @Override
    public ReminderDtos.SettingsResponse getSettings() {
        return toSettingsResponse(loadSettings());
    }

    @Override
    public ReminderDtos.SettingsResponse updateSettings(ReminderDtos.SettingsUpdate dto) {
        ReminderSettings settings = loadSettings();
        settings.setEnabled(dto.enabled());
        settings.setChannel(parseEnum(ReminderChannel.class, dto.channel(), "کانال ارسال"));
        settings.setDaysBefore(dto.daysBefore().stream()
                .distinct()
                .sorted((a, b) -> Integer.compare(b, a))
                .map(String::valueOf)
                .collect(Collectors.joining(",")));
        settings.setSendTime(LocalTime.parse(dto.sendTime()));
        settings.setRecipientMode(parseEnum(RecipientMode.class, dto.recipientMode(), "گیرنده یادآوری"));
        settings.setOverdueRepeatDays(dto.overdueRepeatDays());
        settings.setMessageTemplate(dto.messageTemplate().trim());
        settings.setDryRun(dto.dryRun());
        return toSettingsResponse(settingsRepository.save(settings));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReminderDtos.LogResponse> listLogs(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return logRepository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, safeLimit))
                .stream().map(this::toLogResponse).toList();
    }

    @Override
    public ReminderDtos.TestResult sendTest(Long adminUserId) {
        ReminderSettings settings = loadSettings();
        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new NotFoundException("کاربر مدیر پیدا نشد"));
        String message = "پیام آزمایشی نگهدار سلامت: یادآوری سررسید برنامه‌های نت "
                + "در تاریخ " + JalaliDate.format(LocalDate.now()) + " فعال است."
                + (settings.isDryRun() ? " (حالت تست روشن است؛ این پیام ارسال واقعی نشده است)" : "");
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (NotificationChannel channel : settings.getChannel().channels()) {
            NotificationLog entry = dispatch(settings, null, null, "TEST", admin, channel, message);
            logs.add(toLogResponse(entry));
        }
        return new ReminderDtos.TestResult(logs);
    }

    @Override
    public ReminderDtos.RunResult runNow() {
        return runForDate(LocalDate.now());
    }

    @Override
    public ReminderDtos.RunResult runForDate(LocalDate today) {
        ReminderSettings settings = loadSettings();
        if (!settings.isEnabled()) {
            return new ReminderDtos.RunResult(false, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        List<Integer> daysBefore = settings.daysBeforeList();
        int maxDays = daysBefore.stream().mapToInt(Integer::intValue).max().orElse(0);
        List<PmPlan> plans = pmPlanRepository
                .findActiveWithDueDateUpTo(today.plusDays(maxDays));

        Counters counters = new Counters();
        for (PmPlan plan : plans) {
            long daysLeft = ChronoUnit.DAYS.between(today, plan.getNextDueDate());
            String triggerKey = triggerKeyFor(settings, daysBefore, daysLeft, today);
            if (triggerKey == null) {
                continue;
            }
            counters.plansChecked++;
            String message = renderMessage(settings.getMessageTemplate(), plan, daysLeft);
            List<User> recipients = recipientsFor(settings, plan);
            if (recipients.isEmpty()) {
                for (NotificationChannel channel : settings.getChannel().channels()) {
                    if (alreadyLogged(plan, triggerKey, null, channel)) {
                        counters.duplicatesSkipped++;
                        continue;
                    }
                    NotificationLog entry = baseLog(plan, triggerKey, null, channel, message);
                    entry.setStatus(NotificationStatus.SKIPPED);
                    entry.setErrorMessage("گیرنده‌ای مشخص نیست: مسئول تجهیز ثبت نشده و سرپرست نت فعالی هم نیست");
                    logRepository.save(entry);
                    counters.add(entry.getStatus());
                }
                continue;
            }
            for (User recipient : recipients) {
                for (NotificationChannel channel : settings.getChannel().channels()) {
                    if (alreadyLogged(plan, triggerKey, recipient.getId(), channel)) {
                        counters.duplicatesSkipped++;
                        continue;
                    }
                    NotificationLog entry = dispatch(
                            settings, plan, plan.getNextDueDate(), triggerKey, recipient, channel, message);
                    counters.add(entry.getStatus());
                }
            }
        }
        runRecallDeadlineReminders(settings, daysBefore, today, counters);
        runContractExpiryReminders(settings, today, counters);
        runWarrantyExpiryReminders(settings, today, counters);
        runLoanerReturnReminders(settings, today, counters);
        runMissingReminders(settings, today, counters);
        runLowStockReminders(settings, today, counters);
        log.info("Reminder run {}: {} plan(s) due, {} log(s), {} sent, {} dry-run, "
                        + "{} not-configured, {} failed, {} skipped, {} duplicate(s)",
                today, counters.plansChecked, counters.created, counters.sent, counters.dryRun,
                counters.notConfigured, counters.failed, counters.skipped, counters.duplicatesSkipped);
        return new ReminderDtos.RunResult(true, counters.plansChecked, counters.created,
                counters.sent, counters.dryRun, counters.notConfigured, counters.failed,
                counters.skipped, counters.duplicatesSkipped);
    }

    @Override
    public List<ReminderDtos.LogResponse> sendRecallNotice(
            Recall recall, Collection<User> recipients, String subject,
            String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        Map<Long, User> targets = new LinkedHashMap<>();
        for (User recipient : recipients) {
            if (recipient != null && recipient.isActive()) {
                targets.putIfAbsent(recipient.getId(), recipient);
            }
        }
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : targets.values()) {
            for (NotificationChannel channel : settings.getChannel().channels()) {
                if (logRepository.existsByRecallIdAndTriggerKeyAndRecipientUserIdAndChannel(
                        recall.getId(), triggerKey, recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, recall,
                        recall.getDeadline(), triggerKey, recipient, channel,
                        subject, message);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    @Override
    public List<ReminderDtos.LogResponse> sendContractNotice(
            ServiceContract contract, Collection<User> recipients,
            String subject, String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : activeRecipients(recipients).values()) {
            for (NotificationChannel channel : settings.getChannel().channels()) {
                if (logRepository
                        .existsByServiceContractIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                contract.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null,
                        contract, null, contract.getEndDate(), triggerKey,
                        recipient, channel, subject, message);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    @Override
    public List<ReminderDtos.LogResponse> sendWarrantyNotice(
            Equipment equipment, Collection<User> recipients, String subject,
            String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : activeRecipients(recipients).values()) {
            for (NotificationChannel channel : settings.getChannel().channels()) {
                if (logRepository
                        .existsByEquipmentIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                equipment.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null, null,
                        equipment, equipment.getWarrantyEnd(), triggerKey,
                        recipient, channel, subject, message);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    @Override
    public List<ReminderDtos.LogResponse> sendLoanerNotice(
            LoanerAssignment assignment, Collection<User> recipients,
            String subject, String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : activeRecipients(recipients).values()) {
            for (NotificationChannel channel : settings.getChannel().channels()) {
                if (logRepository
                        .existsByLoanerAssignmentIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                assignment.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null, null,
                        null, assignment, assignment.getExpectedReturnDate(),
                        triggerKey, recipient, channel, subject, message);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    @Override
    public List<ReminderDtos.LogResponse> sendMissingNotice(
            MissingCase missingCase, Collection<User> recipients,
            String subject, String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : activeRecipients(recipients).values()) {
            for (NotificationChannel channel : settings.getChannel().channels()) {
                if (logRepository
                        .existsByMissingCaseIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                missingCase.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null, null,
                        null, null, missingCase,
                        missingCase.getSearchDeadline(), triggerKey,
                        recipient, channel, subject, message);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    @Override
    public List<ReminderDtos.LogResponse> sendGroupAlertNotice(
            SameModelGroupAction action, Collection<User> recipients,
            String subject, String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : activeRecipients(recipients).values()) {
            for (NotificationChannel channel : settings.getChannel().channels()) {
                if (logRepository
                        .existsByGroupActionIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                action.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null, null,
                        null, null, null, null, triggerKey,
                        recipient, channel, subject, message, action);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    @Override
    public List<ReminderDtos.LogResponse> sendPartNotice(
            Part part, Collection<User> recipients,
            String subject, String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : activeRecipients(recipients).values()) {
            for (NotificationChannel channel : settings.getChannel().channels()) {
                if (logRepository
                        .existsByPartIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                part.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null, null,
                        null, null, null, null, triggerKey,
                        recipient, channel, subject, message, null, part);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    @Override
    public List<ReminderDtos.LogResponse> sendPredictionNotice(
            Equipment equipment, Collection<User> recipients,
            String subject, String message, String triggerKey) {
        ReminderSettings settings = loadSettings();
        List<ReminderDtos.LogResponse> logs = new ArrayList<>();
        for (User recipient : activeRecipients(recipients).values()) {
            for (NotificationChannel channel
                    : settings.getChannel().channels()) {
                if (logRepository
                        .existsByEquipmentIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                equipment.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null, null,
                        equipment, null, triggerKey,
                        recipient, channel, subject, message);
                logs.add(toLogResponse(entry));
            }
        }
        return logs;
    }

    /**
     * هشدار روزانه قطعات زیر حداقل موجودی و تمام‌شده (گام ۱۴) در همان
     * اجرای روزانه یادآوری: به مسئول انبار قطعه و سرپرست نت، با اعلان
     * داخل برنامه و ایمیل/پیامک از مسیر یادآوری. برای اینکه ارسال
     * تکراری بی‌معنا نشود، اگر از آخرین هشدار همین قطعه (دستی، هنگام
     * عبور از حداقل، یا روزانه) کمتر از تکرار تنظیمات یادآوری گذشته
     * باشد، هشدار تازه ساخته نمی‌شود.
     */
    private void runLowStockReminders(ReminderSettings settings,
                                      LocalDate today, Counters counters) {
        int repeat = settings.getOverdueRepeatDays();
        for (Part part : partRepository.findLowStock()) {
            Map<Long, User> recipients = new LinkedHashMap<>();
            User responsible = part.getWarehouseResponsible();
            if (responsible != null && responsible.isActive()) {
                recipients.put(responsible.getId(), responsible);
            }
            addSupervisors(recipients);
            if (recipients.isEmpty()) {
                continue;
            }
            var last = logRepository
                    .findTopByPartIdOrderByCreatedAtDescIdDesc(part.getId());
            if (last.isPresent() && last.get().getCreatedAt() != null) {
                long sinceLast = ChronoUnit.DAYS.between(
                        last.get().getCreatedAt().toLocalDate(), today);
                if (repeat <= 0 || sinceLast < repeat) {
                    counters.duplicatesSkipped += recipients.size()
                            * settings.getChannel().channels().size();
                    continue;
                }
            }
            String triggerKey = "LOW-" + today;
            String title = lowStockTitle(part);
            String message = lowStockMessage(part, openOrderQty(part));
            inAppNotificationService.notifyPart(recipients.keySet(),
                    title, message, part.getId(), triggerKey);
            for (User recipient : recipients.values()) {
                for (NotificationChannel channel
                        : settings.getChannel().channels()) {
                    if (logRepository
                            .existsByPartIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                    part.getId(), triggerKey,
                                    recipient.getId(), channel)) {
                        counters.duplicatesSkipped++;
                        continue;
                    }
                    NotificationLog entry = dispatch(settings, null, null,
                            null, null, null, null, null, triggerKey,
                            recipient, channel,
                            "هشدار حداقل موجودی انبار قطعات — نگهدار سلامت",
                            message, null, part);
                    counters.add(entry.getStatus());
                }
            }
        }
    }

    private int openOrderQty(Part part) {
        return partOrderRepository.findByPartIdOrderByCreatedAtDescIdDesc(
                        part.getId()).stream()
                .filter(order -> order.getStatus().isOpen())
                .mapToInt(order -> order.remainingQty()).sum();
    }

    public static String lowStockTitle(Part part) {
        return part.getCurrentStock() <= 0
                ? "اتمام موجودی قطعه: " + part.getName()
                        + " (" + part.getCode() + ")"
                : "هشدار حداقل موجودی قطعه: " + part.getName()
                        + " (" + part.getCode() + ")";
    }

    public static String lowStockMessage(Part part, int openOrderQty) {
        StringBuilder message = new StringBuilder();
        message.append("موجودی «").append(part.getName()).append("» (")
                .append(part.getCode()).append(") ")
                .append(part.getCurrentStock()).append(" ")
                .append(part.getUnit()).append(" است و از حداقل موجودی ")
                .append(part.getMinStock()).append(" ")
                .append(part.getUnit()).append(" کمتر شده است");
        if (part.getCurrentStock() <= 0) {
            message.append("؛ قطعه تمام شده است");
        }
        message.append(".");
        if (part.getStorageLocation() != null
                && !part.getStorageLocation().isBlank()) {
            message.append(" محل انبار: ")
                    .append(part.getStorageLocation()).append(".");
        }
        if (openOrderQty > 0) {
            message.append(" برای این قطعه سفارش باز به تعداد ")
                    .append(openOrderQty).append(" ").append(part.getUnit())
                    .append(" در راه است.");
        } else {
            message.append(" سفارش بازی برای این قطعه ثبت نشده است؛")
                    .append(" لطفاً سفارش خرید ثبت کنید.");
        }
        return message.toString();
    }

    private Map<Long, User> activeRecipients(Collection<User> recipients) {
        Map<Long, User> targets = new LinkedHashMap<>();
        for (User recipient : recipients) {
            if (recipient != null && recipient.isActive()) {
                targets.putIfAbsent(recipient.getId(), recipient);
            }
        }
        return targets;
    }

    /**
     * هشدار انقضای قراردادهای سرویس فعال (گام ۱۰) در همان اجرای روزانه
     * یادآوری: ۹۰، ۳۰ و ۷ روز قبل از پایان و روز پایان، و پس از پایان
     * (معوق) با تکرار تنظیمات یادآوری تا ۹۰ روز پس از انقضا؛ گیرنده
     * مسئولان دستگاه‌های تحت پوشش و سرپرست نت‌اند و هم اعلان داخل
     * برنامه می‌گیرند و هم ایمیل/پیامک از مسیر یادآوری.
     */
    private void runContractExpiryReminders(ReminderSettings settings,
                                            LocalDate today,
                                            Counters counters) {
        List<ServiceContract> contracts = contractRepository
                .findByStatusAndEndDateLessThanEqualOrderByEndDateAsc(
                        ContractStatus.ACTIVE, today.plusDays(90));
        for (ServiceContract contract : contracts) {
            long daysLeft = ChronoUnit.DAYS.between(today,
                    contract.getEndDate());
            String triggerKey = expiryTriggerKey(settings, daysLeft, today,
                    "CONTRACT");
            if (triggerKey == null) {
                continue;
            }
            List<ServiceContractEquipment> covered = contractEquipmentRepository
                    .findByContractId(contract.getId());
            Map<Long, User> recipients = new LinkedHashMap<>();
            for (ServiceContractEquipment item : covered) {
                User responsible = item.getEquipment().getResponsibleUser();
                if (responsible != null && responsible.isActive()) {
                    recipients.putIfAbsent(responsible.getId(), responsible);
                }
            }
            addSupervisors(recipients);
            String codes = covered.stream()
                    .map(item -> item.getEquipment().getCode())
                    .collect(Collectors.joining("، "));
            String title = "هشدار انقضای قرارداد: " + contract.getContractNo();
            String message = contractExpiryMessage(contract, codes, daysLeft);
            inAppNotificationService.notifyContract(recipients.keySet(),
                    title, message, contract.getId(), triggerKey);
            for (User recipient : recipients.values()) {
                for (NotificationChannel channel
                        : settings.getChannel().channels()) {
                    if (logRepository
                            .existsByServiceContractIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                    contract.getId(), triggerKey,
                                    recipient.getId(), channel)) {
                        counters.duplicatesSkipped++;
                        continue;
                    }
                    NotificationLog entry = dispatch(settings, null, null,
                            contract, null, contract.getEndDate(), triggerKey,
                            recipient, channel,
                            "هشدار انقضای قرارداد سرویس — نگهدار سلامت",
                            message);
                    counters.add(entry.getStatus());
                }
            }
        }
    }

    /**
     * هشدار انقضای گارانتی دستگاه‌ها (گام ۱۰) با همان آستانه‌های
     * قرارداد: ۹۰/۳۰/۷ روز و روز پایان و معوق تا ۹۰ روز پس از پایان؛
     * دستگاه اسقاط‌شده هشدار نمی‌گیرد.
     */
    private void runWarrantyExpiryReminders(ReminderSettings settings,
                                            LocalDate today,
                                            Counters counters) {
        List<Equipment> equipment = equipmentRepository
                .findByWarrantyEndIsNotNullAndWarrantyEndLessThanEqualOrderByWarrantyEndAsc(
                        today.plusDays(90));
        for (Equipment item : equipment) {
            if (item.getStatus() == EquipmentStatus.SCRAPPED) {
                continue;
            }
            long daysLeft = ChronoUnit.DAYS.between(today,
                    item.getWarrantyEnd());
            String triggerKey = expiryTriggerKey(settings, daysLeft, today,
                    "WARRANTY");
            if (triggerKey == null) {
                continue;
            }
            Map<Long, User> recipients = new LinkedHashMap<>();
            User responsible = item.getResponsibleUser();
            if (responsible != null && responsible.isActive()) {
                recipients.put(responsible.getId(), responsible);
            }
            addSupervisors(recipients);
            String title = "هشدار انقضای گارانتی: " + item.getCode();
            String message = warrantyExpiryMessage(item, daysLeft);
            inAppNotificationService.notifyWarranty(recipients.keySet(),
                    title, message, item.getId(), triggerKey);
            for (User recipient : recipients.values()) {
                for (NotificationChannel channel
                        : settings.getChannel().channels()) {
                    if (logRepository
                            .existsByEquipmentIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                    item.getId(), triggerKey,
                                    recipient.getId(), channel)) {
                        counters.duplicatesSkipped++;
                        continue;
                    }
                    NotificationLog entry = dispatch(settings, null, null,
                            null, item, item.getWarrantyEnd(), triggerKey,
                            recipient, channel,
                            "هشدار انقضای گارانتی دستگاه — نگهدار سلامت",
                            message);
                    counters.add(entry.getStatus());
                }
            }
        }
    }

    /**
     * هشدار برگشت دستگاه جایگزین (گام ۱۱) در همان اجرای روزانه
     * یادآوری: یک روز قبل از برگشت مورد انتظار، روز برگشت و بعد از
     * آن (معوق) با تکرار تنظیمات یادآوری تا وقتی دستگاه برگردد؛
     * گیرنده تحویل‌گیرنده بخش، مسئولان دستگاه اصلی و جایگزین و
     * سرپرست نت‌اند و هم اعلان داخل برنامه می‌گیرند و هم ایمیل/پیامک.
     */
    private void runLoanerReturnReminders(ReminderSettings settings,
                                          LocalDate today,
                                          Counters counters) {
        List<LoanerAssignment> assignments = loanerAssignmentRepository
                .findByReturnedAtIsNullAndExpectedReturnDateIsNotNullAndExpectedReturnDateLessThanEqualOrderByExpectedReturnDateAsc(
                        today.plusDays(1));
        for (LoanerAssignment assignment : assignments) {
            long daysLeft = ChronoUnit.DAYS.between(today,
                    assignment.getExpectedReturnDate());
            String triggerKey = loanerTriggerKey(settings, daysLeft, today);
            if (triggerKey == null) {
                continue;
            }
            Map<Long, User> recipients = new LinkedHashMap<>();
            if (assignment.getReceiverUser() != null
                    && assignment.getReceiverUser().isActive()) {
                recipients.put(assignment.getReceiverUser().getId(),
                        assignment.getReceiverUser());
            }
            User brokenResponsible = assignment.getBrokenEquipment()
                    .getResponsibleUser();
            if (brokenResponsible != null && brokenResponsible.isActive()) {
                recipients.putIfAbsent(brokenResponsible.getId(),
                        brokenResponsible);
            }
            User loanerResponsible = assignment.getLoanerEquipment()
                    .getResponsibleUser();
            if (loanerResponsible != null && loanerResponsible.isActive()) {
                recipients.putIfAbsent(loanerResponsible.getId(),
                        loanerResponsible);
            }
            addSupervisors(recipients);
            String title = "هشدار برگشت دستگاه جایگزین: "
                    + assignment.getLoanerEquipment().getCode();
            String message = loanerReturnMessage(assignment, daysLeft);
            inAppNotificationService.notifyLoaner(recipients.keySet(),
                    title, message, assignment.getId(), triggerKey);
            for (User recipient : recipients.values()) {
                for (NotificationChannel channel
                        : settings.getChannel().channels()) {
                    if (logRepository
                            .existsByLoanerAssignmentIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                    assignment.getId(), triggerKey,
                                    recipient.getId(), channel)) {
                        counters.duplicatesSkipped++;
                        continue;
                    }
                    NotificationLog entry = dispatch(settings, null, null,
                            null, null, assignment,
                            assignment.getExpectedReturnDate(), triggerKey,
                            recipient, channel,
                            "هشدار برگشت دستگاه جایگزین — نگهدار سلامت",
                            message);
                    counters.add(entry.getStatus());
                }
            }
        }
    }

    /**
     * کلید ماشه هشدار برگشت جایگزین: یک روز قبل و روز برگشت
     * «LOANER-D<روز>» و معوق «LOANER-OVERDUE-<امروز>» با تکرار
     * تنظیمات یادآوری؛ برخلاف انقضای قرارداد سقف ندارد چون دستگاه
     * جایگزین باید برگردد.
     */
    static String loanerTriggerKey(ReminderSettings settings, long daysLeft,
                                   LocalDate today) {
        if (daysLeft == 1 || daysLeft == 0) {
            return "LOANER-D" + daysLeft;
        }
        if (daysLeft > 0) {
            return null;
        }
        int repeat = settings.getOverdueRepeatDays();
        if (repeat <= 0) {
            return null;
        }
        long overdueDays = -daysLeft;
        return (overdueDays - 1) % repeat == 0
                ? "LOANER-OVERDUE-" + today : null;
    }

    public static String loanerReturnMessage(LoanerAssignment assignment,
                                             long daysLeft) {
        Equipment loaner = assignment.getLoanerEquipment();
        Equipment broken = assignment.getBrokenEquipment();
        String department = assignment.getDepartmentLocation() == null
                ? "—" : assignment.getDepartmentLocation().getName();
        return loaner.getName() + " (" + loaner.getCode()
                + ") جایگزین " + broken.getName() + " (" + broken.getCode()
                + ") در " + department + " است و برگشت مورد انتظار آن "
                + JalaliDate.format(assignment.getExpectedReturnDate())
                + (daysLeft > 0
                        ? " است (فردا)؛ لطفاً برای برگشت آماده کنید."
                        : daysLeft == 0
                                ? " امروز است؛ لطفاً دستگاه جایگزین را به واحد مهندسی پزشکی برگردانید."
                                : " بوده و برگشت آن " + (-daysLeft)
                                        + " روز معوق شده است؛ لطفاً دستگاه جایگزین را به واحد مهندسی پزشکی برگردانید.")
                + (assignment.getReceiverName() == null
                        || assignment.getReceiverName().isBlank()
                        ? ""
                        : " تحویل‌گیرنده بخش: "
                                + assignment.getReceiverName() + ".");
    }

    /**
     * هشدار دستگاه پیدا‌نشده و UTL (گام ۱۲) در همان اجرای روزانه
     * یادآوری: یک روز قبل از مهلت جستجو، روز مهلت و بعد از آن
     * (معوق) با تکرار تنظیمات یادآوری تا وقتی دستگاه پیدا شود یا
     * UTL شود؛ برای UTL هم با همان تکرار تا پیدا شدن یا اسقاط.
     * گیرنده مسئول جستجو، مسئول دستگاه و سرپرست نت‌اند و هم اعلان
     * داخل برنامه می‌گیرند و هم ایمیل/پیامک از مسیر یادآوری.
     */
    private void runMissingReminders(ReminderSettings settings,
                                     LocalDate today,
                                     Counters counters) {
        List<MissingCase> searching = missingCaseRepository
                .findByStateAndSearchDeadlineLessThanEqualOrderBySearchDeadlineAsc(
                        MissingCaseState.SEARCHING, today.plusDays(1));
        for (MissingCase missingCase : searching) {
            long daysLeft = ChronoUnit.DAYS.between(today,
                    missingCase.getSearchDeadline());
            String triggerKey = missingTriggerKey(settings, daysLeft, today);
            if (triggerKey == null) {
                continue;
            }
            sendMissingReminder(settings, missingCase, triggerKey,
                    "هشدار مهلت جستجوی دستگاه پیدا‌نشده: "
                            + missingCase.getEquipment().getCode(),
                    missingSearchMessage(missingCase, daysLeft), counters);
        }
        for (MissingCase missingCase : missingCaseRepository
                .findByStateOrderByUtlAtAsc(MissingCaseState.UTL)) {
            if (missingCase.getUtlAt() == null) {
                continue;
            }
            long utlDays = ChronoUnit.DAYS.between(
                    missingCase.getUtlAt().toLocalDate(), today);
            int repeat = settings.getOverdueRepeatDays();
            if (repeat <= 0 || utlDays <= 0 || utlDays % repeat != 0) {
                continue;
            }
            sendMissingReminder(settings, missingCase,
                    "UTL-" + today,
                    "هشدار UTL — دستگاه پیدا نشد: "
                            + missingCase.getEquipment().getCode(),
                    utlMessage(missingCase), counters);
        }
    }

    private void sendMissingReminder(ReminderSettings settings,
                                     MissingCase missingCase,
                                     String triggerKey, String title,
                                     String message, Counters counters) {
        Map<Long, User> recipients = new LinkedHashMap<>();
        if (missingCase.getSearchResponsible() != null
                && missingCase.getSearchResponsible().isActive()) {
            recipients.put(missingCase.getSearchResponsible().getId(),
                    missingCase.getSearchResponsible());
        }
        User responsible = missingCase.getEquipment().getResponsibleUser();
        if (responsible != null && responsible.isActive()) {
            recipients.putIfAbsent(responsible.getId(), responsible);
        }
        addSupervisors(recipients);
        inAppNotificationService.notifyMissing(recipients.keySet(),
                title, message, missingCase.getId(), triggerKey);
        for (User recipient : recipients.values()) {
            for (NotificationChannel channel
                    : settings.getChannel().channels()) {
                if (logRepository
                        .existsByMissingCaseIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                missingCase.getId(), triggerKey,
                                recipient.getId(), channel)) {
                    counters.duplicatesSkipped++;
                    continue;
                }
                NotificationLog entry = dispatch(settings, null, null,
                        null, null, null, missingCase,
                        missingCase.getSearchDeadline(), triggerKey,
                        recipient, channel,
                        "هشدار دستگاه پیدا‌نشده و UTL — نگهدار سلامت",
                        message);
                counters.add(entry.getStatus());
            }
        }
    }

    /**
     * کلید ماشه هشدار جستجو: یک روز قبل و روز مهلت «MISSING-D<روز>»
     * و معوق «MISSING-OVERDUE-<امروز>» با تکرار تنظیمات یادآوری.
     */
    static String missingTriggerKey(ReminderSettings settings,
                                    long daysLeft, LocalDate today) {
        if (daysLeft == 1 || daysLeft == 0) {
            return "MISSING-D" + daysLeft;
        }
        if (daysLeft > 0) {
            return null;
        }
        int repeat = settings.getOverdueRepeatDays();
        if (repeat <= 0) {
            return null;
        }
        long overdueDays = -daysLeft;
        return (overdueDays - 1) % repeat == 0
                ? "MISSING-OVERDUE-" + today : null;
    }

    public static String missingSearchMessage(MissingCase missingCase,
                                              long daysLeft) {
        Equipment equipment = missingCase.getEquipment();
        String lastKnown = missingCase.getLastKnownLocation() == null
                ? "—" : missingCase.getLastKnownLocation().getName();
        return equipment.getName() + " (" + equipment.getCode()
                + ") پیدا نشده است؛ آخرین محل مشاهده " + lastKnown
                + " و مهلت جستجو "
                + JalaliDate.format(missingCase.getSearchDeadline())
                + (daysLeft > 0
                        ? " است (فردا)؛ لطفاً جستجو را تمام و نتیجه را ثبت کنید."
                        : daysLeft == 0
                                ? " امروز است؛ اگر پیدا نشد، پرونده برای تأیید UTL نزد سرپرست نت می‌رود."
                                : " بوده و جستجو " + (-daysLeft)
                                        + " روز معوق شده است؛ لطفاً تلاش‌های جستجو را ثبت کنید یا پرونده را برای تأیید UTL نزد سرپرست نت ببرید.")
                + (missingCase.getSearchResponsible() == null ? ""
                        : " مسئول جستجو: "
                                + missingCase.getSearchResponsible()
                                        .getFullName() + ".");
    }

    public static String utlMessage(MissingCase missingCase) {
        Equipment equipment = missingCase.getEquipment();
        long days = missingCase.getReportedAt() == null ? 0
                : ChronoUnit.DAYS.between(
                        missingCase.getReportedAt().toLocalDate(),
                        LocalDate.now());
        return equipment.getName() + " (" + equipment.getCode()
                + ") در وضعیت UTL (Unable To Locate) است؛ "
                + days + " روز از گزارش پیدا نشدن گذشته و دستگاه هنوز "
                + "پیدا نشده است. اگر پیدا شد همان‌جا ثبتش کنید و اگر "
                + "نه، برای حذف از دارایی درخواست اسقاط بدهید.";
    }

    private void addSupervisors(Map<Long, User> recipients) {
        for (User supervisor : userRepository
                .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
            recipients.putIfAbsent(supervisor.getId(), supervisor);
        }
    }

    /**
     * کلید ماشه هشدار انقضا (گام ۱۰): ۹۰/۳۰/۷ روز قبل و روز پایان
     * «<پیشوند>-D<روز>» و معوق «<پیشوند>-OVERDUE-<امروز>» با تکرار
     * تنظیمات یادآوری، فقط تا ۹۰ روز پس از پایان تا گارانتی یا قرارداد
     * قدیمی برای همیشه هشدار ندهد؛ بعد از آن در گزارش «منقضی» می‌ماند.
     */
    static String expiryTriggerKey(ReminderSettings settings, long daysLeft,
                                   LocalDate today, String prefix) {
        if (daysLeft == 90 || daysLeft == 30 || daysLeft == 7
                || daysLeft == 0) {
            return prefix + "-D" + daysLeft;
        }
        if (daysLeft >= 0 || daysLeft < -90) {
            return null;
        }
        int repeat = settings.getOverdueRepeatDays();
        if (repeat <= 0) {
            return null;
        }
        long overdueDays = -daysLeft;
        return (overdueDays - 1) % repeat == 0
                ? prefix + "-OVERDUE-" + today : null;
    }

    public static String contractExpiryMessage(ServiceContract contract, String codes,
                                        long daysLeft) {
        String name = contract.getTitle() == null
                || contract.getTitle().isBlank()
                ? "قرارداد سرویس" : contract.getTitle();
        return "قرارداد «" + name + "» (" + contract.getContractNo()
                + ") با " + contract.getVendorName() + " در تاریخ "
                + JalaliDate.format(contract.getEndDate())
                + (daysLeft > 0
                        ? " منقضی می‌شود (" + daysLeft + " روز مانده)"
                        : daysLeft == 0
                                ? " امروز منقضی می‌شود"
                                : " منقضی شده و هنوز تمدید نشده است ("
                                        + (-daysLeft) + " روز گذشته)")
                + ". دستگاه‌های تحت پوشش: "
                + (codes == null || codes.isBlank() ? "—" : codes) + ".";
    }

    public static String warrantyExpiryMessage(Equipment equipment, long daysLeft) {
        return "گارانتی " + equipment.getName() + " (" + equipment.getCode()
                + ")"
                + (equipment.getWarrantyProvider() == null
                        || equipment.getWarrantyProvider().isBlank()
                        ? "" : " نزد " + equipment.getWarrantyProvider())
                + " در تاریخ " + JalaliDate.format(equipment.getWarrantyEnd())
                + (daysLeft > 0
                        ? " تمام می‌شود (" + daysLeft + " روز مانده)"
                        : daysLeft == 0
                                ? " امروز تمام می‌شود"
                                : " تمام شده است (" + (-daysLeft)
                                        + " روز گذشته)")
                + ".";
    }

    /**
     * یادآوری مهلت فراخوان‌های باز (گام ۹) در همان اجرای روزانه یادآوری
     * سررسید: روزهای قبل از مهلت طبق تنظیمات و بعد از مهلت با همان تکرار
     * عقب‌افتاده؛ گیرنده مسئول دستگاه‌های تمام‌نشده و سرپرست نت است.
     */
    private void runRecallDeadlineReminders(ReminderSettings settings,
                                            List<Integer> daysBefore,
                                            LocalDate today, Counters counters) {
        int maxDays = daysBefore.stream().mapToInt(Integer::intValue).max().orElse(0);
        List<Recall> recalls = recallRepository
                .findByStatusAndDeadlineIsNotNullAndDeadlineLessThanEqualOrderByDeadlineAsc(
                        RecallStatus.OPEN, today.plusDays(maxDays));
        for (Recall recall : recalls) {
            long daysLeft = ChronoUnit.DAYS.between(today, recall.getDeadline());
            String triggerKey = triggerKeyFor(settings, daysBefore, daysLeft, today);
            if (triggerKey == null) {
                continue;
            }
            List<RecallEquipment> pending = recallEquipmentRepository
                    .findByRecallIdOrderByIdAsc(recall.getId()).stream()
                    .filter(item -> item.getActionStatus()
                            != RecallActionStatus.RETURNED_TO_SERVICE)
                    .toList();
            if (pending.isEmpty()) {
                continue;
            }
            Map<Long, User> recipients = new LinkedHashMap<>();
            for (RecallEquipment item : pending) {
                User responsible = item.getResponsibleUser() != null
                        ? item.getResponsibleUser()
                        : item.getEquipment().getResponsibleUser();
                if (responsible != null && responsible.isActive()) {
                    recipients.putIfAbsent(responsible.getId(), responsible);
                }
            }
            for (User supervisor : userRepository
                    .findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
                recipients.putIfAbsent(supervisor.getId(), supervisor);
            }
            String codes = pending.stream()
                    .map(item -> item.getEquipment().getCode())
                    .collect(Collectors.joining("، "));
            String message = "یادآوری مهلت فراخوان «" + recall.getTitle()
                    + "» (اطلاعیه " + recall.getReferenceNo() + "، شدت خطر "
                    + recall.getSeverity().label() + "): مهلت اقدام "
                    + JalaliDate.format(recall.getDeadline())
                    + (daysLeft >= 0
                            ? " (" + daysLeft + " روز مانده)"
                            : " (" + (-daysLeft) + " روز گذشته)")
                    + " است و اقدام روی دستگاه‌های " + codes
                    + " هنوز تمام نشده است."
                    + (recall.getRequiredAction() == null ? ""
                            : " اقدام لازم: " + recall.getRequiredAction());
            String recallTrigger = "RECALL-" + triggerKey;
            for (User recipient : recipients.values()) {
                for (NotificationChannel channel : settings.getChannel().channels()) {
                    if (logRepository
                            .existsByRecallIdAndTriggerKeyAndRecipientUserIdAndChannel(
                                    recall.getId(), recallTrigger,
                                    recipient.getId(), channel)) {
                        counters.duplicatesSkipped++;
                        continue;
                    }
                    NotificationLog entry = dispatch(settings, null, recall,
                            recall.getDeadline(), recallTrigger, recipient,
                            channel,
                            "یادآوری مهلت فراخوان — نگهدار سلامت", message);
                    counters.add(entry.getStatus());
                }
            }
        }
    }

    @Override
    public void runScheduledIfDue() {
        ReminderSettings settings = loadSettings();
        if (!settings.isEnabled()) {
            return;
        }
        if (LocalTime.now().getHour() != settings.getSendTime().getHour()) {
            return;
        }
        runForDate(LocalDate.now());
    }

    /**
     * کلید ماشه یادآوری امروز برای یک برنامه، یا null اگر امروز نوبتش نیست:
     * روزهای قبل از سررسید «D<روز>» و عقب‌افتاده «OVERDUE-<تاریخ امروز>»
     * (روز اول عقب‌افتادگی و بعد هر overdueRepeatDays روز یک بار).
     */
    static String triggerKeyFor(ReminderSettings settings, List<Integer> daysBefore,
                                long daysLeft, LocalDate today) {
        if (daysLeft >= 0) {
            return daysBefore.contains((int) daysLeft) ? "D" + daysLeft : null;
        }
        int repeat = settings.getOverdueRepeatDays();
        if (repeat <= 0) {
            return null;
        }
        long overdueDays = -daysLeft;
        return (overdueDays - 1) % repeat == 0 ? "OVERDUE-" + today : null;
    }

    private List<User> recipientsFor(ReminderSettings settings, PmPlan plan) {
        Map<Long, User> recipients = new LinkedHashMap<>();
        if (settings.getRecipientMode() != RecipientMode.SUPERVISOR) {
            User responsible = plan.getEquipment().getResponsibleUser();
            if (responsible != null && responsible.isActive()) {
                recipients.put(responsible.getId(), responsible);
            }
        }
        if (settings.getRecipientMode() != RecipientMode.RESPONSIBLE) {
            for (User supervisor : userRepository.findByRoleNameAndActiveTrue(SUPERVISOR_ROLE_NAME)) {
                recipients.putIfAbsent(supervisor.getId(), supervisor);
            }
        }
        return new ArrayList<>(recipients.values());
    }

    /** ساخت لاگ و ارسال (یا ثبت وضعیت تست/پیکربندی‌نشده/بدون مقصد) برای یک گیرنده و کانال. */
    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan, LocalDate dueDate,
                                     String triggerKey, User recipient,
                                     NotificationChannel channel, String message) {
        return dispatch(settings, plan, null, null, null, dueDate, triggerKey,
                recipient, channel, EMAIL_SUBJECT, message);
    }

    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan, Recall recall,
                                     LocalDate dueDate, String triggerKey, User recipient,
                                     NotificationChannel channel, String subject,
                                     String message) {
        return dispatch(settings, plan, recall, null, null, dueDate,
                triggerKey, recipient, channel, subject, message);
    }

    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan,
                                     Recall recall, ServiceContract contract,
                                     Equipment equipment, LocalDate dueDate,
                                     String triggerKey, User recipient,
                                     NotificationChannel channel, String subject,
                                     String message) {
        return dispatch(settings, plan, recall, contract, equipment, null,
                dueDate, triggerKey, recipient, channel, subject, message);
    }

    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan,
                                     Recall recall, ServiceContract contract,
                                     Equipment equipment,
                                     LoanerAssignment loanerAssignment,
                                     MissingCase missingCase,
                                     LocalDate dueDate,
                                     String triggerKey, User recipient,
                                     NotificationChannel channel, String subject,
                                     String message) {
        NotificationLog entry = dispatch(settings, plan, recall, contract,
                equipment, loanerAssignment, dueDate, triggerKey, recipient,
                channel, subject, message, missingCase);
        return entry;
    }

    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan,
                                     Recall recall, ServiceContract contract,
                                     Equipment equipment,
                                     LoanerAssignment loanerAssignment,
                                     LocalDate dueDate,
                                     String triggerKey, User recipient,
                                     NotificationChannel channel, String subject,
                                     String message) {
        return dispatch(settings, plan, recall, contract, equipment,
                loanerAssignment, dueDate, triggerKey, recipient, channel,
                subject, message, null);
    }

    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan,
                                     Recall recall, ServiceContract contract,
                                     Equipment equipment,
                                     LoanerAssignment loanerAssignment,
                                     LocalDate dueDate,
                                     String triggerKey, User recipient,
                                     NotificationChannel channel, String subject,
                                     String message, MissingCase missingCase) {
        return dispatch(settings, plan, recall, contract, equipment,
                loanerAssignment, missingCase, dueDate, triggerKey,
                recipient, channel, subject, message, null);
    }

    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan,
                                     Recall recall, ServiceContract contract,
                                     Equipment equipment,
                                     LoanerAssignment loanerAssignment,
                                     MissingCase missingCase,
                                     LocalDate dueDate,
                                     String triggerKey, User recipient,
                                     NotificationChannel channel, String subject,
                                     String message,
                                     SameModelGroupAction groupAction) {
        return dispatch(settings, plan, recall, contract, equipment,
                loanerAssignment, missingCase, dueDate, triggerKey,
                recipient, channel, subject, message, groupAction, null);
    }

    private NotificationLog dispatch(ReminderSettings settings, PmPlan plan,
                                     Recall recall, ServiceContract contract,
                                     Equipment equipment,
                                     LoanerAssignment loanerAssignment,
                                     MissingCase missingCase,
                                     LocalDate dueDate,
                                     String triggerKey, User recipient,
                                     NotificationChannel channel, String subject,
                                     String message,
                                     SameModelGroupAction groupAction,
                                     Part part) {
        NotificationLog entry = baseLog(plan, triggerKey, recipient, channel, message);
        entry.setRecall(recall);
        entry.setServiceContract(contract);
        entry.setEquipment(equipment);
        entry.setLoanerAssignment(loanerAssignment);
        entry.setMissingCase(missingCase);
        entry.setGroupAction(groupAction);
        entry.setPart(part);
        entry.setDueDate(dueDate);
        String destination = channel == NotificationChannel.SMS
                ? recipient.getMobile() : recipient.getEmail();
        entry.setDestination(destination);

        if (destination == null || destination.isBlank()) {
            entry.setStatus(NotificationStatus.SKIPPED);
            entry.setErrorMessage(channel == NotificationChannel.SMS
                    ? "شماره موبایل گیرنده ثبت نشده است"
                    : "ایمیل گیرنده ثبت نشده است");
        } else if (settings.isDryRun()) {
            entry.setStatus(NotificationStatus.DRY_RUN);
        } else {
            ChannelSender sender = senders.get(channel);
            if (sender == null || !sender.isConfigured()) {
                entry.setStatus(NotificationStatus.NOT_CONFIGURED);
                entry.setErrorMessage(channel == NotificationChannel.SMS
                        ? "پنل پیامک پیکربندی نشده است (KAVENEGAR_API_KEY)"
                        : "سرور ایمیل پیکربندی نشده است؛ در همین صفحه تنظیمش کنید");
            } else {
                try {
                    sender.send(destination, subject, message);
                    entry.setStatus(NotificationStatus.SENT);
                } catch (Exception ex) {
                    entry.setStatus(NotificationStatus.FAILED);
                    entry.setErrorMessage(truncate(ex.getMessage()));
                    log.warn("Reminder send failed channel={} destination={}: {}",
                            channel, destination, ex.getMessage());
                }
            }
        }
        return logRepository.save(entry);
    }

    private NotificationLog baseLog(PmPlan plan, String triggerKey, User recipient,
                                    NotificationChannel channel, String message) {
        NotificationLog entry = new NotificationLog();
        entry.setPmPlan(plan);
        entry.setDueDate(plan == null ? null : plan.getNextDueDate());
        entry.setTriggerKey(triggerKey);
        entry.setRecipientUser(recipient);
        entry.setRecipientName(recipient == null ? null : recipient.getFullName());
        entry.setChannel(channel);
        entry.setMessage(message);
        return entry;
    }

    private boolean alreadyLogged(PmPlan plan, String triggerKey, Long recipientId,
                                  NotificationChannel channel) {
        if (recipientId == null) {
            // لاگ «بدون گیرنده» کلید یکتا ندارد؛ با همان ترکیب برنامه/ماشه/کانال چک می‌شود.
            return logRepository.existsByPmPlanIdAndDueDateAndTriggerKeyAndRecipientUserIdAndChannel(
                    plan.getId(), plan.getNextDueDate(), triggerKey, null, channel);
        }
        return logRepository.existsByPmPlanIdAndDueDateAndTriggerKeyAndRecipientUserIdAndChannel(
                plan.getId(), plan.getNextDueDate(), triggerKey, recipientId, channel);
    }

    static String renderMessage(String template, PmPlan plan, long daysLeft) {
        Equipment equipment = plan.getEquipment();
        String location = equipment.getLocation() == null ? "—" : equipment.getLocation().getName();
        String responsible = equipment.getResponsibleUser() == null
                ? "—" : equipment.getResponsibleUser().getFullName();
        return template
                .replace("{equipment}", equipment.getName())
                .replace("{code}", equipment.getCode())
                .replace("{location}", location)
                .replace("{dueDate}", JalaliDate.format(plan.getNextDueDate()))
                .replace("{daysLeft}", String.valueOf(daysLeft))
                .replace("{responsible}", responsible);
    }

    private ReminderSettings loadSettings() {
        return settingsRepository.findById(ReminderSettings.SINGLETON_ID)
                .orElseGet(() -> settingsRepository.save(new ReminderSettings()));
    }

    private ReminderDtos.SettingsResponse toSettingsResponse(ReminderSettings settings) {
        return new ReminderDtos.SettingsResponse(
                settings.isEnabled(),
                settings.getChannel().name(),
                settings.daysBeforeList(),
                String.format("%02d:%02d", settings.getSendTime().getHour(),
                        settings.getSendTime().getMinute()),
                settings.getRecipientMode().name(),
                settings.getOverdueRepeatDays(),
                settings.getMessageTemplate(),
                settings.isDryRun(),
                emailSettings.isConfigured(),
                properties.isSmsConfigured());
    }

    private ReminderDtos.LogResponse toLogResponse(NotificationLog entry) {
        PmPlan plan = entry.getPmPlan();
        return new ReminderDtos.LogResponse(
                entry.getId(),
                plan == null ? null : plan.getId(),
                plan == null ? null : plan.getEquipment().getName(),
                plan == null ? null : plan.getEquipment().getCode(),
                entry.getDueDate() == null ? null : entry.getDueDate().toString(),
                entry.getTriggerKey(),
                entry.getRecipientName(),
                entry.getDestination(),
                entry.getChannel().name(),
                entry.getStatus().name(),
                entry.getMessage(),
                entry.getErrorMessage(),
                entry.getCreatedAt() == null ? null : entry.getCreatedAt().toString());
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value, String label) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (Exception ex) {
            throw new IllegalArgumentException(label + " نامعتبر است: " + value);
        }
    }

    private static String truncate(String text) {
        if (text == null) {
            return "خطای نامشخص در ارسال";
        }
        return text.length() > 500 ? text.substring(0, 500) : text;
    }

    private static final class Counters {
        int plansChecked;
        int created;
        int sent;
        int dryRun;
        int notConfigured;
        int failed;
        int skipped;
        int duplicatesSkipped;

        void add(NotificationStatus status) {
            created++;
            switch (status) {
                case SENT -> sent++;
                case DRY_RUN -> dryRun++;
                case NOT_CONFIGURED -> notConfigured++;
                case FAILED -> failed++;
                case SKIPPED -> skipped++;
            }
        }
    }
}
