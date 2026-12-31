package ir.negahdar.salamat.modules.assistant.service;

import ir.negahdar.salamat.modules.assistant.model.AssistantPendingAction;
import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.service.EquipmentService;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.identity.service.UserService;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import ir.negahdar.salamat.modules.notification.service.InAppNotificationService;
import ir.negahdar.salamat.modules.unplanned.service.RepairRequestService;
import ir.negahdar.salamat.modules.unplanned.service.WorkOrderService;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * اقدام‌های مهم دستیار چتی (گام ۱۸): ساخت دستگاه/کاربر، تخصیص دستور
 * کار، تبدیل/رد درخواست و ویرایش رکورد.
 *
 * <p>قاعده ثابت: هیچ اقدام مهمی مستقیم اجرا نمی‌شود. اول موجودیت‌ها
 * با داده واقعی اعتبارسنجی و مجوز کاربر بررسی می‌شود، بعد پیش‌نمایش
 * نشان داده می‌شود و فقط با «تایید کن» کاربر اجرا می‌شود. در ابهام
 * یا کمبود فیلد، پیش‌نویس نگه داشته و پرسیده می‌شود؛ حدس زده نمی‌شود.
 * هنگام تأیید همه اعتبارسنجی‌ها دوباره انجام می‌شود تا تغییر رکورد
 * در فاصله پیش‌نمایش تا تأیید، اجرای اشتباه نسازد. حذف انجام نمی‌شود
 * و رمز کاربر هرگز در چت، پیش‌نویس یا سابقه نمی‌آید.</p>
 */
@Service
@Transactional
public class AssistantImportantActions {

    private static final Map<String, String> PRIORITY_FA = Map.of(
            "URGENT", "فوری", "HIGH", "بالا", "MEDIUM", "متوسط", "LOW", "پایین");
    private static final Map<String, String> SEVERITY_FA = Map.of(
            "FULL_STOP", "توقف کامل", "DEGRADED", "افت عملکرد",
            "TOLERABLE", "قابل تحمل");
    private static final Map<String, String> REQUEST_STATUS_FA = Map.of(
            "NEW", "جدید", "TRIAGE", "در حال بررسی",
            "CONVERTED", "تبدیل‌شده به دستور کار", "REJECTED", "ردشده");
    private static final Map<String, Set<String>> WO_TRANSITIONS = Map.of(
            "NEW", Set.of("ASSIGNED", "CLOSED"),
            "ASSIGNED", Set.of("IN_PROGRESS", "CLOSED"),
            "IN_PROGRESS", Set.of("WAITING_PART", "WAITING_DECISION", "DONE", "CLOSED"),
            "WAITING_PART", Set.of("IN_PROGRESS", "CLOSED"),
            "WAITING_DECISION", Set.of("IN_PROGRESS", "CLOSED"),
            "DONE", Set.of(),
            "RETURNED", Set.of("IN_PROGRESS", "DONE", "CLOSED"),
            "CLOSED", Set.of());

    private final AssistantTools tools;
    private final AssistantPendingService pendingService;
    private final EquipmentService equipmentService;
    private final UserService userService;
    private final WorkOrderService workOrderService;
    private final RepairRequestService repairRequestService;
    private final InAppNotificationService notificationService;
    private final SecureRandom secureRandom = new SecureRandom();

    public AssistantImportantActions(AssistantTools tools,
                                     AssistantPendingService pendingService,
                                     EquipmentService equipmentService,
                                     UserService userService,
                                     WorkOrderService workOrderService,
                                     RepairRequestService repairRequestService,
                                     InAppNotificationService notificationService) {
        this.tools = tools;
        this.pendingService = pendingService;
        this.equipmentService = equipmentService;
        this.userService = userService;
        this.workOrderService = workOrderService;
        this.repairRequestService = repairRequestService;
        this.notificationService = notificationService;
    }

    /** نتیجه آماده‌سازی: پیش‌نمایش، پرسش تکمیلی یا خطای بدون ذخیره. */
    private record Prepared(String state, Map<String, Object> payload, String text) {
        static Prepared preview(Map<String, Object> payload, String text) {
            return new Prepared(AssistantPendingAction.AWAITING_CONFIRM, payload, text);
        }

        static Prepared ask(Map<String, Object> payload, String text) {
            return new Prepared(AssistantPendingAction.COLLECTING, payload, text);
        }

        static Prepared error(String text) {
            return new Prepared(null, null, text);
        }
    }

    private record Res<T>(T value, String error) {
        static <T> Res<T> ok(T value) { return new Res<>(value, null); }
        static <T> Res<T> err(String error) { return new Res<>(null, error); }
        boolean failed() { return error != null; }
    }

    // ---------- جریان اصلی ----------

    /** شروع اقدام مهم از فرمان تفسیرشده؛ خروجی پیش‌نمایش یا پرسش است. */
    public AssistantDtos.ChatResponse start(Long userId, ParsedCommand cmd) {
        Map<String, Object> payload = payloadFrom(cmd);
        return present(userId, prepare(userId, payload));
    }

    /** ادامه فرمان چندمرحله‌ای با فیلدهای پیام تازه یا پاسخ کوتاه. */
    public AssistantDtos.ChatResponse continueDraft(Long userId, ParsedCommand cmd,
                                                    String raw) {
        AssistantPendingAction pending = pendingService.current(userId);
        if (pending == null) {
            return reply("فرمان ناتمامی در جریان نیست؛ فرمان را کامل بگو یا «راهنما» بزن.",
                    List.of());
        }
        Map<String, Object> payload = pendingService.payloadOf(pending);
        String trimmed = raw == null ? "" : raw.trim();
        if (containsAny(trimmed, "بدون سازنده", "سازنده ندارد", "سازنده نداره")) {
            payload.remove("manufacturerQuery");
            payload.remove("manufacturerId");
            payload.put("manufacturerSkipped", true);
        } else if (containsAny(trimmed, "بدون سریال", "سریال ندارد", "سریال نداره")) {
            payload.remove("serialNo");
            payload.put("serialSkipped", true);
        } else if (containsAny(trimmed, "بدون مسئول", "مسئول ندارد", "مسئول نداره")) {
            payload.remove("personQuery");
            payload.remove("personId");
            payload.put("personSkipped", true);
        } else {
            mergeParsed(payload, cmd);
            if ("UNKNOWN".equals(cmd.intent())) {
                String missing = str(payload, "missingField");
                if (missing != null && !trimmed.isBlank()) {
                    payload.put(missing, answerValue(missing, trimmed));
                }
            }
        }
        payload.remove("missingField");
        return present(userId, prepare(userId, payload));
    }

    /** تأیید صریح کاربر؛ اعتبارسنجی دوباره و بعد اجرا. */
    public AssistantDtos.ChatResponse confirm(Long userId) {
        boolean expired = pendingService.hasExpired(userId);
        AssistantPendingAction pending = pendingService.current(userId);
        if (pending == null) {
            return reply(expired
                    ? "پیش‌نمایش قبلی منقضی شده است (۱۵ دقیقه) و چیزی اجرا نشد؛ فرمان را دوباره بگو."
                    : "اقدامی منتظر تأیید نیست؛ اول فرمان را بگو تا پیش‌نمایشش را نشان بدهم.",
                    List.of());
        }
        if (AssistantPendingAction.COLLECTING.equals(pending.getState())) {
            Map<String, Object> payload = pendingService.payloadOf(pending);
            return present(userId, prepare(userId, payload));
        }
        Map<String, Object> payload = pendingService.payloadOf(pending);
        Prepared prepared = prepare(userId, payload);
        if (prepared.state() == null) {
            pendingService.clear(userId);
            return reply("اجرا نشد؛ در این فاصله وضعیت عوض شده است:\n"
                    + prepared.text(), List.of());
        }
        if (AssistantPendingAction.COLLECTING.equals(prepared.state())) {
            return present(userId, prepared);
        }
        try {
            AssistantDtos.ChatResponse result = execute(userId, prepared.payload());
            pendingService.clear(userId);
            return result;
        } catch (RuntimeException e) {
            pendingService.clear(userId);
            return reply("اجرا نشد: " + safeMessage(e), List.of());
        }
    }

    public AssistantDtos.ChatResponse cancel(Long userId) {
        AssistantPendingAction pending = pendingService.current(userId);
        pendingService.clear(userId);
        return reply(pending == null
                ? "اقدامی در جریان نبود که لغو شود."
                : "لغو شد؛ هیچ تغییری اعمال نشد.", List.of());
    }

    private AssistantDtos.ChatResponse present(Long userId, Prepared prepared) {
        if (prepared.state() == null) {
            return reply(prepared.text(), List.of());
        }
        String intent = str(prepared.payload(), "intent");
        pendingService.save(userId, intent, prepared.state(),
                prepared.payload(), prepared.text());
        rememberFromPayload(userId, prepared.payload());
        if (AssistantPendingAction.AWAITING_CONFIRM.equals(prepared.state())) {
            return reply(prepared.text()
                            + "\n\nاگر درست است بگو «تایید کن»؛ برای لغو بگو «لغو کن». "
                            + "تا تایید نکنی چیزی ثبت نمی‌شود.",
                    List.of(new AssistantDtos.ChatAction(
                                    "confirm", "تایید و اجرا", null, null),
                            new AssistantDtos.ChatAction(
                                    "cancel", "لغو", null, null)));
        }
        return reply(prepared.text(),
                List.of(new AssistantDtos.ChatAction("cancel", "لغو فرمان", null, null)));
    }

    // ---------- آماده‌سازی و پیش‌نمایش ----------

    private Prepared prepare(Long userId, Map<String, Object> payload) {
        User actor;
        try {
            actor = userService.findOrThrow(userId);
        } catch (RuntimeException e) {
            return Prepared.error("کاربر واردشده مشخص نیست؛ دوباره وارد برنامه شو.");
        }
        String intent = str(payload, "intent");
        return switch (intent == null ? "" : intent) {
            case "CREATE_EQUIPMENT" -> prepareCreateEquipment(actor, payload);
            case "CREATE_USER" -> prepareCreateUser(actor, payload);
            case "ASSIGN_WORK_ORDER" -> prepareAssign(actor, payload);
            case "CONVERT_REPAIR_REQUEST" -> prepareConvert(actor, payload);
            case "REJECT_REPAIR_REQUEST" -> prepareReject(actor, payload);
            case "EDIT_EQUIPMENT" -> prepareEditEquipment(actor, payload);
            case "EDIT_WORK_ORDER", "UPDATE_WORK_ORDER_STATUS" ->
                    prepareEditWorkOrder(actor, payload);
            case "EDIT_REPAIR_REQUEST" -> prepareEditRequest(actor, payload);
            default -> Prepared.error("این فرمان را نمی‌شناسم؛ «راهنما» بزن.");
        };
    }

    private Prepared prepareCreateEquipment(User actor, Map<String, Object> p) {
        if (!hasAny(actor, "equipment:write")) {
            return Prepared.error("مجوز ساخت دستگاه نداری؛ ساخت دستگاه با چت فقط برای "
                    + "سرپرست نت و مدیر سیستم است. چیزی ثبت نشد.");
        }
        List<String> missing = new ArrayList<>();
        if (isBlank(str(p, "equipmentName"))) missing.add("نام دستگاه");
        if (isBlank(str(p, "categoryQuery"))) missing.add("دسته");
        if (isBlank(str(p, "locationQuery"))) missing.add("محل استقرار");
        if (!missing.isEmpty()) {
            p.put("missingField", isBlank(str(p, "equipmentName")) ? "equipmentName"
                    : isBlank(str(p, "categoryQuery")) ? "categoryQuery" : "locationQuery");
            return Prepared.ask(p, "برای ساخت دستگاه این‌ها را لازم دارم: "
                    + String.join("، ", missing)
                    + ".\nمثلاً بگو: «نام مانیتور تست، دسته مانیتورینگ، محل ICU، "
                    + "سازنده Philips، مدل MX500، سریال SN-123»");
        }
        EquipmentDtos.FormOptions options = equipmentService.formOptions();
        Res<EquipmentDtos.CategoryOption> category =
                resolveCategory(str(p, "categoryQuery"), options);
        if (category.failed()) {
            p.put("missingField", "categoryQuery");
            return Prepared.ask(p, category.error());
        }
        Res<EquipmentDtos.LocationOption> location =
                resolveLocation(str(p, "locationQuery"), options);
        if (location.failed()) {
            p.put("missingField", "locationQuery");
            return Prepared.ask(p, location.error());
        }
        EquipmentDtos.ManufacturerOption manufacturer = null;
        if (!isBlank(str(p, "manufacturerQuery"))) {
            Res<EquipmentDtos.ManufacturerOption> resolved =
                    resolveManufacturer(str(p, "manufacturerQuery"), options);
            if (resolved.failed()) {
                p.put("missingField", "manufacturerQuery");
                return Prepared.ask(p, resolved.error()
                        + "\nاگر سازنده در فهرست نیست بگو «بدون سازنده» تا خالی ثبت شود؛ "
                        + "سازنده تازه از فرم دستگاه اضافه می‌شود.");
            }
            manufacturer = resolved.value();
        }
        UserDtos.Response responsible = null;
        if (!isBlank(str(p, "personQuery"))) {
            Res<UserDtos.Response> resolved = resolvePerson(str(p, "personQuery"), null);
            if (resolved.failed()) {
                p.put("missingField", "personQuery");
                return Prepared.ask(p, resolved.error());
            }
            responsible = resolved.value();
        }
        String serial = str(p, "serialNo");
        if (!isBlank(serial)) {
            boolean duplicate = equipmentService.search(serial).stream()
                    .anyMatch(e -> serial.equalsIgnoreCase(e.serialNo()));
            if (duplicate) {
                p.put("missingField", "serialNo");
                return Prepared.ask(p, "شماره سریال «" + serial
                        + "» قبلاً برای دستگاه دیگری ثبت شده است؛ سریال درست را بگو "
                        + "یا بگو «بدون سریال». چیزی ثبت نشد.");
            }
        }
        p.put("categoryId", category.value().id());
        p.put("locationId", location.value().id());
        if (manufacturer != null) p.put("manufacturerId", manufacturer.id());
        if (responsible != null) p.put("personId", responsible.id());
        long similar = equipmentService.search(str(p, "equipmentName")).stream()
                .filter(e -> str(p, "equipmentName").equals(e.name())
                        && location.value().id().equals(e.locationId()))
                .count();
        String preview = "پیش‌نمایش ساخت دستگاه:\n"
                + "• نام: " + str(p, "equipmentName") + "\n"
                + "• دسته: " + category.value().name() + "\n"
                + "• محل: " + location.value().name() + "\n"
                + "• سازنده: " + (manufacturer == null ? "—" : manufacturer.name()) + "\n"
                + "• مدل: " + orDash(str(p, "model")) + "\n"
                + "• سریال: " + orDash(serial) + "\n"
                + "• مسئول: " + (responsible == null ? "—" : responsible.fullName()) + "\n"
                + "• کد: خودکار ساخته می‌شود"
                + (similar > 0 ? "\n⚠ دستگاهی با همین نام در همین محل از قبل هست ("
                        + similar + " مورد)؛ اگر تکراری نیست تایید کن." : "");
        return Prepared.preview(p, preview);
    }

    private Prepared prepareCreateUser(User actor, Map<String, Object> p) {
        if (!isAdmin(actor)) {
            return Prepared.error("مجوز ساخت کاربر نداری؛ ساخت کاربر فقط برای مدیر سیستم "
                    + "است. چیزی ثبت نشد.");
        }
        List<String> missing = new ArrayList<>();
        if (isBlank(str(p, "fullName"))) missing.add("نام و نام خانوادگی");
        if (isBlank(str(p, "username"))) missing.add("نام کاربری");
        if (isBlank(str(p, "roleQuery"))) missing.add("نقش");
        if (isBlank(str(p, "mobile"))) missing.add("شماره موبایل (در سامانه الزامی است)");
        if (!missing.isEmpty()) {
            p.put("missingField", isBlank(str(p, "fullName")) ? "fullName"
                    : isBlank(str(p, "username")) ? "username"
                    : isBlank(str(p, "roleQuery")) ? "roleQuery" : "mobile");
            return Prepared.ask(p, "برای ساخت کاربر این‌ها را لازم دارم: "
                    + String.join("، ", missing)
                    + ".\nمثلاً بگو: «نام رضا احمدی، نام کاربری reza.ahmadi، نقش تکنسین، "
                    + "بخش ICU، تلفن 09123456789، ایمیل reza@example.ir»"
                    + "\nرمز را در چت نفرست؛ رمز اولیه امن ساخته می‌شود و در چت نشان داده نمی‌شود.");
        }
        String username = str(p, "username").trim();
        if (!username.matches("[A-Za-z0-9._-]{3,64}")) {
            p.put("missingField", "username");
            return Prepared.ask(p, "نام کاربری «" + username + "» معتبر نیست؛ "
                    + "حداقل ۳ کاراکتر لاتین، عدد، نقطه یا زیرخط باشد. نام کاربری درست را بگو.");
        }
        String mobile = str(p, "mobile").replaceAll("[\\s-]", "");
        if (!mobile.matches("09\\d{9}")) {
            p.put("missingField", "mobile");
            return Prepared.ask(p, "شماره موبایل «" + str(p, "mobile")
                    + "» معتبر نیست؛ شماره ۱۱ رقمی با 09 را بگو.");
        }
        p.put("mobile", mobile);
        String email = str(p, "email");
        if (!isBlank(email) && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            p.put("missingField", "email");
            return Prepared.ask(p, "ایمیل «" + email + "» معتبر نیست؛ ایمیل درست را بگو.");
        }
        Res<UserDtos.RoleDto> role = resolveRole(str(p, "roleQuery"));
        if (role.failed()) {
            p.put("missingField", "roleQuery");
            return Prepared.ask(p, role.error());
        }
        if ("مدیر سیستم".equals(role.value().name())) {
            return Prepared.error("ساخت «مدیر سیستم» از چت انجام نمی‌شود تا دسترسی "
                    + "مدیریتی اشتباهی ساخته نشود؛ برای این نقش از صفحه کاربران اقدام کن.");
        }
        List<UserDtos.Response> users = userService.listAll();
        if (users.stream().anyMatch(u -> username.equalsIgnoreCase(u.username()))) {
            p.put("missingField", "username");
            return Prepared.ask(p, "نام کاربری «" + username
                    + "» قبلاً استفاده شده است؛ نام کاربری دیگری بگو.");
        }
        if (users.stream().anyMatch(u -> mobile.equals(u.mobile()))) {
            p.put("missingField", "mobile");
            return Prepared.ask(p, "این شماره موبایل قبلاً برای کاربر دیگری ثبت شده است؛ "
                    + "شماره درست را بگو.");
        }
        p.put("roleId", role.value().id());
        p.put("roleName", role.value().name());
        String preview = "پیش‌نمایش ساخت کاربر:\n"
                + "• نام: " + str(p, "fullName") + "\n"
                + "• نام کاربری: " + username + "\n"
                + "• نقش: " + role.value().name() + "\n"
                + "• بخش: " + orDash(str(p, "department")) + "\n"
                + "• موبایل: " + mobile + "\n"
                + "• ایمیل: " + orDash(email) + "\n"
                + "• رمز: اولیه امن و تصادفی ساخته می‌شود، در چت نشان داده نمی‌شود و "
                + "کاربر در اولین ورود مجبور به تغییر آن است. بعد از ساخت، از صفحه "
                + "کاربران رمز موقت بگذار و امن به کاربر برسان.";
        return Prepared.preview(p, preview);
    }

    private Prepared prepareAssign(User actor, Map<String, Object> p) {
        if (!hasAny(actor, "work_order:manage")) {
            return Prepared.error("مجوز تخصیص دستور کار نداری؛ تخصیص فقط برای سرپرست نت "
                    + "و مدیر سیستم است. چیزی تغییر نکرد.");
        }
        Res<WorkOrderDtos.Response> order = resolveWorkOrder(actor, p);
        if (order.failed()) {
            p.put("missingField", "workOrderNo");
            return Prepared.ask(p, order.error());
        }
        WorkOrderDtos.Response wo = order.value();
        p.put("workOrderId", wo.id());
        p.put("workOrderNo", wo.woNo());
        p.put("equipmentId", wo.equipmentId());
        if ("DONE".equals(wo.status()) || "CLOSED".equals(wo.status())) {
            return Prepared.error("دستور کار " + wo.woNo() + " «"
                    + tools.workOrderStatusFa(wo.status())
                    + "» است و تخصیص آن ممکن نیست.");
        }
        if (isBlank(str(p, "personQuery"))) {
            p.put("missingField", "personQuery");
            return Prepared.ask(p, "دستور کار " + wo.woNo() + " (" + wo.equipmentName()
                    + ") را به کدام تکنسین تخصیص بدهم؟ اسمش را بگو.");
        }
        Res<UserDtos.Response> technician =
                resolvePerson(str(p, "personQuery"), "تکنسین");
        if (technician.failed()) {
            p.put("missingField", "personQuery");
            return Prepared.ask(p, technician.error());
        }
        p.put("personId", technician.value().id());
        String preview = "پیش‌نمایش تخصیص:\n"
                + "• دستور کار: " + wo.woNo() + " — " + wo.equipmentName() + "\n"
                + "• وضعیت: " + tools.workOrderStatusFa(wo.status()) + "\n"
                + "• تکنسین فعلی: " + orDash(wo.assignedToName()) + "\n"
                + "• تکنسین جدید: " + technician.value().fullName() + "\n"
                + "بعد از تایید، به تکنسین اعلان داخل برنامه می‌رود"
                + ("NEW".equals(wo.status()) ? " و وضعیت «ارجاع‌شده» می‌شود." : ".");
        return Prepared.preview(p, preview);
    }

    private Prepared prepareConvert(User actor, Map<String, Object> p) {
        if (!hasAny(actor, "repair_request:triage", "work_order:manage")) {
            return Prepared.error("مجوز تبدیل درخواست نداری؛ تبدیل فقط برای سرپرست نت "
                    + "و مدیر سیستم است. چیزی تغییر نکرد.");
        }
        Res<RepairRequestDtos.Response> request = resolveRequest(actor, p);
        if (request.failed()) {
            p.put("missingField", "repairRequestNo");
            return Prepared.ask(p, request.error());
        }
        RepairRequestDtos.Response req = request.value();
        p.put("repairRequestId", req.id());
        p.put("repairRequestNo", req.requestNo());
        p.put("equipmentId", req.equipmentId());
        if (!"NEW".equals(req.status()) && !"TRIAGE".equals(req.status())) {
            return Prepared.error("درخواست " + req.requestNo() + " «"
                    + REQUEST_STATUS_FA.getOrDefault(req.status(), req.status())
                    + "» است و تبدیل آن ممکن نیست.");
        }
        UserDtos.Response technician = null;
        if (!isBlank(str(p, "personQuery"))) {
            Res<UserDtos.Response> resolved =
                    resolvePerson(str(p, "personQuery"), "تکنسین");
            if (resolved.failed()) {
                p.put("missingField", "personQuery");
                return Prepared.ask(p, resolved.error());
            }
            technician = resolved.value();
            p.put("personId", technician.id());
        }
        String priority = str(p, "priority");
        if (isBlank(priority)) {
            priority = switch (req.severity()) {
                case "FULL_STOP" -> "URGENT";
                case "DEGRADED" -> "HIGH";
                default -> "MEDIUM";
            };
            p.put("priority", priority);
        }
        String preview = "پیش‌نمایش تبدیل درخواست به دستور کار:\n"
                + "• درخواست: " + req.requestNo() + " — " + req.equipmentName() + "\n"
                + "• درخواست‌کننده: " + req.requesterName() + "\n"
                + "• شدت: " + SEVERITY_FA.getOrDefault(req.severity(), req.severity()) + "\n"
                + "• شرح: " + orDash(req.description()) + "\n"
                + "• اولویت دستور کار: " + PRIORITY_FA.getOrDefault(priority, priority) + "\n"
                + "• ارجاع به: " + (technician == null ? "— (بدون تکنسین)"
                        : technician.fullName())
                + "\nوضعیت دستگاه «در حال تعمیر» می‌شود"
                + (technician == null ? "." : " و به تکنسین اعلان می‌رود.");
        return Prepared.preview(p, preview);
    }

    private Prepared prepareReject(User actor, Map<String, Object> p) {
        if (!hasAny(actor, "repair_request:triage", "work_order:manage")) {
            return Prepared.error("مجوز رد درخواست نداری؛ رد فقط برای سرپرست نت "
                    + "و مدیر سیستم است. چیزی تغییر نکرد.");
        }
        Res<RepairRequestDtos.Response> request = resolveRequest(actor, p);
        if (request.failed()) {
            p.put("missingField", "repairRequestNo");
            return Prepared.ask(p, request.error());
        }
        RepairRequestDtos.Response req = request.value();
        p.put("repairRequestId", req.id());
        p.put("repairRequestNo", req.requestNo());
        p.put("equipmentId", req.equipmentId());
        if (!"NEW".equals(req.status()) && !"TRIAGE".equals(req.status())) {
            return Prepared.error("درخواست " + req.requestNo() + " «"
                    + REQUEST_STATUS_FA.getOrDefault(req.status(), req.status())
                    + "» است و رد آن ممکن نیست.");
        }
        if (isBlank(str(p, "description"))) {
            p.put("missingField", "description");
            return Prepared.ask(p, "دلیل رد درخواست " + req.requestNo()
                    + " چیست؟ دلیل را بگو تا برای درخواست‌کننده ثبت شود.");
        }
        String preview = "پیش‌نمایش رد درخواست:\n"
                + "• درخواست: " + req.requestNo() + " — " + req.equipmentName() + "\n"
                + "• درخواست‌کننده: " + req.requesterName() + "\n"
                + "• دلیل رد: " + str(p, "description")
                + "\nبعد از تایید، به درخواست‌کننده اعلان داخل برنامه می‌رود.";
        return Prepared.preview(p, preview);
    }

    private Prepared prepareEditEquipment(User actor, Map<String, Object> p) {
        if (!hasAny(actor, "equipment:write")) {
            return Prepared.error("مجوز ویرایش دستگاه نداری؛ ویرایش دستگاه با چت فقط "
                    + "برای سرپرست نت و مدیر سیستم است. چیزی تغییر نکرد.");
        }
        Res<EquipmentDtos.Response> resolved = resolveEquipment(actor, p);
        if (resolved.failed()) {
            p.put("missingField", "equipmentQuery");
            return Prepared.ask(p, resolved.error());
        }
        EquipmentDtos.Response eq = resolved.value();
        p.put("equipmentId", eq.id());
        String field = str(p, "editField");
        String value = str(p, "editValue");
        EquipmentDtos.FormOptions options = equipmentService.formOptions();
        String fieldFa;
        String oldValue;
        String newValue;
        switch (field == null ? "" : field) {
            case "LOCATION" -> {
                if (eq.missingState() != null) {
                    return Prepared.error("دستگاه «" + eq.name() + "» در گردش کار «"
                            + eq.missingStateLabel() + "» است؛ محلش از چت عوض نمی‌شود، "
                            + "پیدا شدن را در صفحه «دستگاه پیدا نشد و UTL» ثبت کن.");
                }
                if ("IN_USE".equals(eq.loanerState())) {
                    return Prepared.error("دستگاه جایگزین «" + eq.name()
                            + "» در حال استفاده در بخش است؛ محلش از چت عوض نمی‌شود، "
                            + "برگشت آن را در صفحه جایگزین‌ها ثبت کن.");
                }
                String query = !isBlank(str(p, "locationQuery"))
                        ? str(p, "locationQuery") : value;
                if (isBlank(query)) {
                    p.put("missingField", "locationQuery");
                    return Prepared.ask(p, "محل جدید «" + eq.name() + "» کجاست؟");
                }
                Res<EquipmentDtos.LocationOption> location =
                        resolveLocation(query, options);
                if (location.failed()) {
                    p.put("missingField", "locationQuery");
                    return Prepared.ask(p, location.error());
                }
                p.put("locationId", location.value().id());
                p.put("locationQuery", location.value().name());
                fieldFa = "محل استقرار";
                oldValue = orDash(eq.locationName());
                newValue = location.value().name();
            }
            case "STATUS" -> {
                if (isBlank(value)) {
                    p.put("missingField", "editValue");
                    return Prepared.ask(p, "وضعیت جدید «" + eq.name()
                            + "» چه باشد؟ فعال، در حال تعمیر، متوقف یا رزرو شده؟");
                }
                EquipmentStatus target;
                try {
                    target = EquipmentStatus.valueOf(value);
                } catch (IllegalArgumentException e) {
                    return Prepared.error("وضعیت «" + value + "» را نمی‌شناسم.");
                }
                if (target == EquipmentStatus.MISSING
                        || target == EquipmentStatus.UNABLE_TO_LOCATE
                        || target == EquipmentStatus.SCRAPPED) {
                    return Prepared.error("وضعیت «" + target.label()
                            + "» از چت گذاشته نمی‌شود؛ گردش کار و سابقه دارد و در صفحه "
                            + "«دستگاه پیدا نشد و UTL» ثبت می‌شود.");
                }
                if (eq.status() == EquipmentStatus.MISSING
                        || eq.status() == EquipmentStatus.UNABLE_TO_LOCATE
                        || eq.status() == EquipmentStatus.SCRAPPED) {
                    return Prepared.error("دستگاه «" + eq.name() + "» در وضعیت «"
                            + eq.status().label() + "» است و وضعیتش از چت عوض نمی‌شود؛ "
                            + "پیدا شدن یا اسقاط را در صفحه «دستگاه پیدا نشد و UTL» ثبت کن.");
                }
                fieldFa = "وضعیت";
                oldValue = eq.status() == null ? "—" : eq.status().label();
                newValue = target.label();
            }
            case "RESPONSIBLE" -> {
                String query = !isBlank(str(p, "personQuery"))
                        ? str(p, "personQuery") : value;
                if (isBlank(query)) {
                    p.put("missingField", "personQuery");
                    return Prepared.ask(p, "مسئول جدید «" + eq.name() + "» کیست؟");
                }
                Res<UserDtos.Response> person = resolvePerson(query, null);
                if (person.failed()) {
                    p.put("missingField", "personQuery");
                    return Prepared.ask(p, person.error());
                }
                p.put("personId", person.value().id());
                fieldFa = "مسئول دستگاه";
                oldValue = orDash(eq.responsibleUserName());
                newValue = person.value().fullName();
            }
            case "NAME", "MODEL", "SERIAL" -> {
                if (isBlank(value)) {
                    p.put("missingField", "editValue");
                    return Prepared.ask(p, "مقدار جدید را بگو.");
                }
                if ("SERIAL".equals(field)) {
                    boolean duplicate = equipmentService.search(value).stream()
                            .anyMatch(e -> !e.id().equals(eq.id())
                                    && value.equalsIgnoreCase(e.serialNo()));
                    if (duplicate) {
                        p.put("missingField", "editValue");
                        return Prepared.ask(p, "شماره سریال «" + value
                                + "» برای دستگاه دیگری ثبت شده است؛ سریال درست را بگو.");
                    }
                }
                fieldFa = switch (field) {
                    case "NAME" -> "نام دستگاه";
                    case "MODEL" -> "مدل";
                    default -> "شماره سریال";
                };
                oldValue = orDash(switch (field) {
                    case "NAME" -> eq.name();
                    case "MODEL" -> eq.model();
                    default -> eq.serialNo();
                });
                newValue = value;
            }
            case "MANUFACTURER" -> {
                String query = !isBlank(str(p, "manufacturerQuery"))
                        ? str(p, "manufacturerQuery") : value;
                if (isBlank(query)) {
                    p.put("missingField", "manufacturerQuery");
                    return Prepared.ask(p, "سازنده جدید «" + eq.name() + "» چیست؟");
                }
                Res<EquipmentDtos.ManufacturerOption> manufacturer =
                        resolveManufacturer(query, options);
                if (manufacturer.failed()) {
                    p.put("missingField", "manufacturerQuery");
                    return Prepared.ask(p, manufacturer.error());
                }
                p.put("manufacturerId", manufacturer.value().id());
                fieldFa = "سازنده";
                oldValue = orDash(eq.manufacturerName());
                newValue = manufacturer.value().name();
            }
            case "CATEGORY" -> {
                String query = !isBlank(str(p, "categoryQuery"))
                        ? str(p, "categoryQuery") : value;
                if (isBlank(query)) {
                    p.put("missingField", "categoryQuery");
                    return Prepared.ask(p, "دسته جدید «" + eq.name() + "» چیست؟");
                }
                Res<EquipmentDtos.CategoryOption> category =
                        resolveCategory(query, options);
                if (category.failed()) {
                    p.put("missingField", "categoryQuery");
                    return Prepared.ask(p, category.error());
                }
                p.put("categoryId", category.value().id());
                fieldFa = "دسته";
                oldValue = orDash(eq.categoryName());
                newValue = category.value().name();
            }
            default -> {
                return Prepared.error("این ویرایش دستگاه را نمی‌شناسم؛ محل، وضعیت، مسئول، "
                        + "نام، مدل، سریال، سازنده یا دسته را می‌توانم عوض کنم.");
            }
        }
        p.put("oldValue", oldValue);
        p.put("newValue", newValue);
        p.put("fieldFa", fieldFa);
        if (oldValue.equals(newValue)) {
            return Prepared.error("«" + fieldFa + "» دستگاه «" + eq.name()
                    + "» از قبل «" + newValue + "» است؛ تغییری لازم نیست.");
        }
        return Prepared.preview(p, "پیش‌نمایش ویرایش دستگاه:\n"
                + "• دستگاه: " + eq.name() + " (" + eq.code() + ")\n"
                + "• " + fieldFa + ": " + oldValue + " ← " + newValue);
    }

    private Prepared prepareEditWorkOrder(User actor, Map<String, Object> p) {
        Res<WorkOrderDtos.Response> resolved = resolveWorkOrder(actor, p);
        if (resolved.failed()) {
            p.put("missingField", "workOrderNo");
            return Prepared.ask(p, resolved.error());
        }
        WorkOrderDtos.Response wo = resolved.value();
        p.put("workOrderId", wo.id());
        p.put("workOrderNo", wo.woNo());
        p.put("equipmentId", wo.equipmentId());
        String field = str(p, "editField");
        if (field == null && "UPDATE_WORK_ORDER_STATUS".equals(str(p, "intent"))) {
            field = "STATUS";
            p.put("editField", field);
            p.put("editValue", str(p, "targetStatus"));
        }
        boolean manage = hasAny(actor, "work_order:manage");
        boolean ownWork = wo.assignedToId() != null
                && wo.assignedToId().equals(actor.getId());
        if (!manage && !("STATUS".equals(field) && ownWork)) {
            return Prepared.error("مجوز ویرایش این دستور کار را نداری؛ ویرایش دستور کار "
                    + "برای سرپرست نت و مدیر سیستم است و تکنسین فقط وضعیت کار خودش را "
                    + "عوض می‌کند. چیزی تغییر نکرد.");
        }
        String value = str(p, "editValue");
        String fieldFa;
        String oldValue;
        String newValue;
        switch (field == null ? "" : field) {
            case "PRIORITY" -> {
                String priority = !isBlank(str(p, "priority"))
                        ? str(p, "priority") : value;
                if (isBlank(priority) || !PRIORITY_FA.containsKey(priority)) {
                    p.put("missingField", "priority");
                    return Prepared.ask(p, "اولویت جدید دستور کار " + wo.woNo()
                            + " چه باشد؟ فوری، بالا، متوسط یا پایین؟");
                }
                p.put("priority", priority);
                fieldFa = "اولویت";
                oldValue = PRIORITY_FA.getOrDefault(wo.priority(), wo.priority());
                newValue = PRIORITY_FA.get(priority);
            }
            case "SUPERVISOR" -> {
                String query = !isBlank(str(p, "personQuery"))
                        ? str(p, "personQuery") : value;
                if (isBlank(query)) {
                    p.put("missingField", "personQuery");
                    return Prepared.ask(p, "سرپرست جدید دستور کار " + wo.woNo() + " کیست؟");
                }
                Res<UserDtos.Response> person = resolvePerson(query, "سرپرست نت");
                if (person.failed()) {
                    p.put("missingField", "personQuery");
                    return Prepared.ask(p, person.error());
                }
                p.put("personId", person.value().id());
                fieldFa = "سرپرست";
                oldValue = orDash(wo.supervisorName());
                newValue = person.value().fullName();
            }
            case "DELAY_REASON", "COMPLETION_NOTES" -> {
                if (isBlank(value)) {
                    p.put("missingField", "editValue");
                    return Prepared.ask(p, "متن جدید را بگو.");
                }
                fieldFa = "DELAY_REASON".equals(field) ? "علت تأخیر" : "شرح نتیجه";
                oldValue = orDash("DELAY_REASON".equals(field)
                        ? wo.delayReason() : wo.completionNotes());
                newValue = value;
            }
            case "STATUS" -> {
                String target = !isBlank(str(p, "targetStatus"))
                        ? str(p, "targetStatus") : value;
                if (isBlank(target)) {
                    p.put("missingField", "targetStatus");
                    return Prepared.ask(p, "وضعیت جدید دستور کار " + wo.woNo() + " چه باشد؟");
                }
                p.put("targetStatus", target);
                p.put("editValue", target);
                if (!WO_TRANSITIONS.getOrDefault(wo.status(), Set.of()).contains(target)) {
                    return Prepared.error(tools.invalidTransitionMessage(wo, target));
                }
                fieldFa = "وضعیت";
                oldValue = tools.workOrderStatusFa(wo.status());
                newValue = tools.workOrderStatusFa(target)
                        + ("DONE".equals(target) && p.get("laborHours") instanceof Number n
                                ? " (با " + n + " ساعت کارکرد)" : "");
            }
            default -> {
                return Prepared.error("این ویرایش دستور کار را نمی‌شناسم؛ اولویت، سرپرست، "
                        + "علت تأخیر، شرح نتیجه یا وضعیت را می‌توانم عوض کنم و برای "
                        + "تکنسین بگو «تخصیص بده».");
            }
        }
        if ("CLOSED".equals(wo.status()) && !"STATUS".equals(field)) {
            return Prepared.error("دستور کار " + wo.woNo()
                    + " بسته‌شده است و ویرایش آن ممکن نیست.");
        }
        p.put("oldValue", oldValue);
        p.put("newValue", newValue);
        p.put("fieldFa", fieldFa);
        if (oldValue.equals(newValue)) {
            return Prepared.error("«" + fieldFa + "» دستور کار " + wo.woNo()
                    + " از قبل «" + newValue + "» است؛ تغییری لازم نیست.");
        }
        return Prepared.preview(p, "پیش‌نمایش ویرایش دستور کار:\n"
                + "• دستور کار: " + wo.woNo() + " — " + wo.equipmentName() + "\n"
                + "• " + fieldFa + ": " + oldValue + " ← " + newValue);
    }

    private Prepared prepareEditRequest(User actor, Map<String, Object> p) {
        if (!hasAny(actor, "repair_request:triage", "work_order:manage")) {
            return Prepared.error("مجوز ویرایش درخواست را نداری؛ ویرایش درخواست برای "
                    + "سرپرست نت و مدیر سیستم است. چیزی تغییر نکرد.");
        }
        Res<RepairRequestDtos.Response> resolved = resolveRequest(actor, p);
        if (resolved.failed()) {
            p.put("missingField", "repairRequestNo");
            return Prepared.ask(p, resolved.error());
        }
        RepairRequestDtos.Response req = resolved.value();
        p.put("repairRequestId", req.id());
        p.put("repairRequestNo", req.requestNo());
        p.put("equipmentId", req.equipmentId());
        String field = str(p, "editField");
        String value = str(p, "editValue");
        if (!"NEW".equals(req.status()) && !"TRIAGE".equals(req.status())) {
            return Prepared.error("درخواست " + req.requestNo() + " «"
                    + REQUEST_STATUS_FA.getOrDefault(req.status(), req.status())
                    + "» است و ویرایش آن ممکن نیست.");
        }
        String fieldFa;
        String oldValue;
        String newValue;
        switch (field == null ? "" : field) {
            case "SEVERITY" -> {
                String severity = !isBlank(str(p, "severity"))
                        ? str(p, "severity") : value;
                if (isBlank(severity) || !SEVERITY_FA.containsKey(severity)) {
                    p.put("missingField", "severity");
                    return Prepared.ask(p, "شدت جدید درخواست " + req.requestNo()
                            + " چه باشد؟ توقف کامل، افت عملکرد یا قابل تحمل؟");
                }
                p.put("severity", severity);
                fieldFa = "شدت خرابی";
                oldValue = SEVERITY_FA.getOrDefault(req.severity(), req.severity());
                newValue = SEVERITY_FA.get(severity);
            }
            case "DESCRIPTION" -> {
                if (isBlank(value)) {
                    p.put("missingField", "editValue");
                    return Prepared.ask(p, "شرح جدید درخواست را بگو.");
                }
                fieldFa = "شرح درخواست";
                oldValue = orDash(req.description());
                newValue = value;
            }
            case "SUPERVISOR" -> {
                String query = !isBlank(str(p, "personQuery"))
                        ? str(p, "personQuery") : value;
                if (isBlank(query)) {
                    p.put("missingField", "personQuery");
                    return Prepared.ask(p, "درخواست " + req.requestNo()
                            + " به کدام سرپرست ارجاع شود؟");
                }
                Res<UserDtos.Response> person = resolvePerson(query, "سرپرست نت");
                if (person.failed()) {
                    p.put("missingField", "personQuery");
                    return Prepared.ask(p, person.error());
                }
                p.put("personId", person.value().id());
                fieldFa = "سرپرست/ارجاع";
                oldValue = req.supervisorId() == null ? "—"
                        : userName(req.supervisorId());
                newValue = person.value().fullName();
            }
            case "STATUS" -> {
                if ("TRIAGE".equals(req.status())) {
                    return Prepared.error("درخواست " + req.requestNo()
                            + " از قبل «در حال بررسی» است.");
                }
                fieldFa = "وضعیت";
                oldValue = REQUEST_STATUS_FA.getOrDefault(req.status(), req.status());
                newValue = "در حال بررسی";
            }
            default -> {
                return Prepared.error("این ویرایش درخواست را نمی‌شناسم؛ شدت، شرح، "
                        + "سرپرست/ارجاع یا وضعیت «در حال بررسی» را می‌توانم عوض کنم.");
            }
        }
        p.put("oldValue", oldValue);
        p.put("newValue", newValue);
        p.put("fieldFa", fieldFa);
        if (oldValue.equals(newValue)) {
            return Prepared.error("«" + fieldFa + "» درخواست " + req.requestNo()
                    + " از قبل «" + newValue + "» است؛ تغییری لازم نیست.");
        }
        return Prepared.preview(p, "پیش‌نمایش ویرایش درخواست:\n"
                + "• درخواست: " + req.requestNo() + " — " + req.equipmentName() + "\n"
                + "• " + fieldFa + ": " + oldValue + " ← " + newValue);
    }

    // ---------- اجرا (فقط بعد از تأیید) ----------

    private AssistantDtos.ChatResponse execute(Long userId, Map<String, Object> p) {
        String intent = str(p, "intent");
        return switch (intent == null ? "" : intent) {
            case "CREATE_EQUIPMENT" -> executeCreateEquipment(userId, p);
            case "CREATE_USER" -> executeCreateUser(userId, p);
            case "ASSIGN_WORK_ORDER" -> executeAssign(userId, p);
            case "CONVERT_REPAIR_REQUEST" -> executeConvert(userId, p);
            case "REJECT_REPAIR_REQUEST" -> executeReject(userId, p);
            case "EDIT_EQUIPMENT" -> executeEditEquipment(userId, p);
            case "EDIT_WORK_ORDER", "UPDATE_WORK_ORDER_STATUS" ->
                    executeEditWorkOrder(userId, p);
            case "EDIT_REPAIR_REQUEST" -> executeEditRequest(userId, p);
            default -> reply("این اقدام را نمی‌شناسم.", List.of());
        };
    }

    private AssistantDtos.ChatResponse executeCreateEquipment(
            Long userId, Map<String, Object> p) {
        EquipmentDtos.Response created = equipmentService.create(new EquipmentDtos.Create(
                null, str(p, "equipmentName"), lng(p, "categoryId"),
                lng(p, "manufacturerId"), str(p, "model"), str(p, "serialNo"),
                null, lng(p, "locationId"), lng(p, "personId"),
                EquipmentStatus.ACTIVE, null, null));
        pendingService.recordHistory(userId, "EQUIPMENT", created.id(),
                created.name() + " (" + created.code() + ")", "ساخت دستگاه",
                null, created.locationName(),
                "دستگاه «" + created.name() + "» با کد " + created.code()
                        + " از دستیار چتی ساخته شد.");
        pendingService.remember(userId, created.id(), null, null);
        if (created.responsibleUserId() != null) {
            notificationService.notifyEquipment(
                    List.of(created.responsibleUserId()), userId,
                    "دستگاه تازه تحت مسئولیت شما",
                    "دستگاه «" + created.name() + "» (" + created.code() + ") در "
                            + created.locationName() + " ثبت و مسئولیتش به شما داده شد.",
                    created.id(), "assistant-equipment-" + created.id());
        }
        return reply("دستگاه «" + created.name() + "» با کد " + created.code()
                        + " در «" + created.locationName() + "» ثبت شد.",
                List.of(new AssistantDtos.ChatAction(
                        "equipment", "مشاهده پرونده دستگاه", null, created.id())));
    }

    private AssistantDtos.ChatResponse executeCreateUser(
            Long userId, Map<String, Object> p) {
        // رمز اولیه امن و تصادفی؛ هرگز در چت، پیش‌نویس، لاگ یا سابقه نمی‌آید.
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        String initialPassword = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(bytes);
        UserDtos.Response created = userService.create(new UserDtos.Create(
                str(p, "fullName"), str(p, "username"), str(p, "mobile"),
                str(p, "email"), str(p, "department"), lng(p, "roleId"),
                initialPassword));
        pendingService.recordHistory(userId, "USER", created.id(),
                created.fullName() + " (" + created.username() + ")", "ساخت کاربر",
                null, created.roleName(),
                "کاربر «" + created.fullName() + "» با نقش " + created.roleName()
                        + " از دستیار چتی ساخته شد؛ رمز اولیه در چت نمایش داده نشد.");
        return reply("کاربر «" + created.fullName() + "» با نام کاربری "
                        + created.username() + " و نقش «" + created.roleName()
                        + "» ساخته شد.\nرمز اولیه امن ساخته شد ولی در چت نشان داده "
                        + "نمی‌شود؛ از صفحه کاربران برای او رمز موقت بگذار و امن به "
                        + "خودش برسان. در اولین ورود مجبور به تغییر رمز است.",
                List.of(new AssistantDtos.ChatAction(
                        "users", "رفتن به صفحه کاربران", null, null)));
    }

    private AssistantDtos.ChatResponse executeAssign(
            Long userId, Map<String, Object> p) {
        WorkOrderDtos.Response before = workOrderService.getById(lng(p, "workOrderId"));
        WorkOrderDtos.Response updated = workOrderService.assign(
                before.id(), lng(p, "personId"), userId);
        pendingService.recordHistory(userId, "WORK_ORDER", updated.id(),
                updated.woNo(), "تکنسین", orDash(before.assignedToName()),
                updated.assignedToName(),
                "دستور کار " + updated.woNo() + " از دستیار چتی به «"
                        + updated.assignedToName() + "» تخصیص داده شد.");
        pendingService.remember(userId, updated.equipmentId(), updated.id(), null);
        return reply("دستور کار " + updated.woNo() + " به «"
                        + updated.assignedToName() + "» تخصیص داده شد و اعلان داخل "
                        + "برنامه برایش رفت. وضعیت: "
                        + tools.workOrderStatusFa(updated.status()) + ".",
                List.of(new AssistantDtos.ChatAction("work-order",
                        "مشاهده دستور کار", updated.id(), updated.equipmentId())));
    }

    private AssistantDtos.ChatResponse executeConvert(
            Long userId, Map<String, Object> p) {
        RepairRequestDtos.Response req =
                repairRequestService.getById(lng(p, "repairRequestId"));
        WorkOrderDtos.Response wo = repairRequestService.convertToWorkOrder(
                req.id(), str(p, "priority"), lng(p, "personId"), null);
        pendingService.recordHistory(userId, "REPAIR_REQUEST", req.id(),
                req.requestNo(), "تبدیل به دستور کار", "درخواست تعمیر", wo.woNo(),
                "درخواست " + req.requestNo() + " از دستیار چتی به دستور کار "
                        + wo.woNo() + " تبدیل شد.");
        pendingService.remember(userId, wo.equipmentId(), wo.id(), req.id());
        List<Long> notify = new ArrayList<>();
        if (wo.assignedToId() != null) notify.add(wo.assignedToId());
        if (req.requesterId() != null) notify.add(req.requesterId());
        notificationService.notifyUsers(notify, userId,
                "درخواست به دستور کار تبدیل شد",
                "درخواست " + req.requestNo() + " (" + req.equipmentName()
                        + ") به دستور کار " + wo.woNo() + " با اولویت "
                        + PRIORITY_FA.getOrDefault(wo.priority(), wo.priority())
                        + " تبدیل شد"
                        + (wo.assignedToName() == null ? "."
                                : " و به «" + wo.assignedToName() + "» ارجاع شد."),
                wo.id());
        return reply("درخواست " + req.requestNo() + " به دستور کار " + wo.woNo()
                        + " تبدیل شد؛ اولویت "
                        + PRIORITY_FA.getOrDefault(wo.priority(), wo.priority())
                        + (wo.assignedToName() == null ? "، بدون تکنسین."
                                : " و ارجاع به «" + wo.assignedToName() + "» با اعلان."),
                List.of(new AssistantDtos.ChatAction("work-order",
                        "مشاهده دستور کار", wo.id(), wo.equipmentId())));
    }

    private AssistantDtos.ChatResponse executeReject(
            Long userId, Map<String, Object> p) {
        RepairRequestDtos.Response req =
                repairRequestService.getById(lng(p, "repairRequestId"));
        RepairRequestDtos.Response rejected =
                repairRequestService.reject(req.id(), str(p, "description"));
        pendingService.recordHistory(userId, "REPAIR_REQUEST", req.id(),
                req.requestNo(), "رد درخواست", "درخواست تعمیر", "ردشده",
                "درخواست " + req.requestNo() + " از دستیار چتی رد شد. دلیل: "
                        + str(p, "description"));
        pendingService.remember(userId, req.equipmentId(), null, req.id());
        notificationService.notifyUsers(List.of(req.requesterId()), userId,
                "درخواست تعمیر رد شد",
                "درخواست " + req.requestNo() + " (" + req.equipmentName()
                        + ") رد شد. دلیل: " + str(p, "description"),
                null);
        return reply("درخواست " + rejected.requestNo() + " رد شد و دلیلش برای "
                        + "درخواست‌کننده ثبت و اعلان شد.",
                List.of(new AssistantDtos.ChatAction("repair-request",
                        "مشاهده درخواست‌های تعمیر", null, req.equipmentId(), req.id())));
    }

    private AssistantDtos.ChatResponse executeEditEquipment(
            Long userId, Map<String, Object> p) {
        EquipmentDtos.Response eq = equipmentService.getById(lng(p, "equipmentId"));
        String field = str(p, "editField");
        String value = str(p, "editValue");
        EquipmentDtos.Update update = new EquipmentDtos.Update(
                eq.code(),
                "NAME".equals(field) ? value : eq.name(),
                "CATEGORY".equals(field) ? lng(p, "categoryId") : eq.categoryId(),
                "MANUFACTURER".equals(field) ? lng(p, "manufacturerId")
                        : eq.manufacturerId(),
                "MODEL".equals(field) ? value : eq.model(),
                "SERIAL".equals(field) ? value : eq.serialNo(),
                eq.udi(),
                "LOCATION".equals(field) ? lng(p, "locationId") : eq.locationId(),
                "RESPONSIBLE".equals(field) ? lng(p, "personId")
                        : eq.responsibleUserId(),
                "STATUS".equals(field) ? EquipmentStatus.valueOf(value) : eq.status(),
                eq.purchaseDate(), eq.warrantyEnd());
        EquipmentDtos.Response updated = equipmentService.update(eq.id(), update);
        pendingService.recordHistory(userId, "EQUIPMENT", updated.id(),
                updated.name() + " (" + updated.code() + ")", str(p, "fieldFa"),
                str(p, "oldValue"), str(p, "newValue"),
                str(p, "fieldFa") + " دستگاه «" + updated.name() + "» از دستیار چتی "
                        + "از «" + str(p, "oldValue") + "» به «"
                        + str(p, "newValue") + "» تغییر کرد.");
        pendingService.remember(userId, updated.id(), null, null);
        if ("RESPONSIBLE".equals(field) && updated.responsibleUserId() != null) {
            notificationService.notifyEquipment(
                    List.of(updated.responsibleUserId()), userId,
                    "مسئولیت دستگاه به شما داده شد",
                    "مسئولیت دستگاه «" + updated.name() + "» (" + updated.code()
                            + ") به شما داده شد.",
                    updated.id(),
                    "assistant-responsible-" + updated.id() + "-"
                            + System.currentTimeMillis());
        }
        return reply(str(p, "fieldFa") + " دستگاه «" + updated.name() + "» از «"
                        + str(p, "oldValue") + "» به «" + str(p, "newValue")
                        + "» تغییر کرد و در سابقه ثبت شد.",
                List.of(new AssistantDtos.ChatAction(
                        "equipment", "مشاهده پرونده دستگاه", null, updated.id())));
    }

    private AssistantDtos.ChatResponse executeEditWorkOrder(
            Long userId, Map<String, Object> p) {
        Long id = lng(p, "workOrderId");
        String field = str(p, "editField");
        WorkOrderDtos.Response updated = switch (field == null ? "" : field) {
            case "PRIORITY" -> workOrderService.changePriority(id, str(p, "priority"));
            case "SUPERVISOR" -> workOrderService.changeSupervisor(id, lng(p, "personId"));
            case "DELAY_REASON" ->
                    workOrderService.changeDelayReason(id, str(p, "editValue"));
            case "COMPLETION_NOTES" ->
                    workOrderService.changeCompletionNotes(id, str(p, "editValue"));
            case "STATUS" -> {
                WorkOrderDtos.Response wo = workOrderService.getById(id);
                Double hours = p.get("laborHours") instanceof Number n
                        ? n.doubleValue() : null;
                yield tools.changeWorkOrderStatus(wo, str(p, "targetStatus"), hours);
            }
            default -> throw new IllegalArgumentException("ویرایش نامعتبر دستور کار");
        };
        pendingService.recordHistory(userId, "WORK_ORDER", updated.id(),
                updated.woNo(), str(p, "fieldFa"), str(p, "oldValue"),
                str(p, "newValue"),
                str(p, "fieldFa") + " دستور کار " + updated.woNo()
                        + " از دستیار چتی از «" + str(p, "oldValue") + "» به «"
                        + str(p, "newValue") + "» تغییر کرد.");
        pendingService.remember(userId, updated.equipmentId(), updated.id(), null);
        if (updated.assignedToId() != null && !"STATUS".equals(field)) {
            notificationService.notifyUsers(List.of(updated.assignedToId()), userId,
                    "دستور کار شما ویرایش شد",
                    str(p, "fieldFa") + " دستور کار " + updated.woNo() + " از «"
                            + str(p, "oldValue") + "» به «" + str(p, "newValue")
                            + "» تغییر کرد.",
                    updated.id());
        }
        String note = "STATUS".equals(field) && "DONE".equals(str(p, "targetStatus"))
                && !(p.get("laborHours") instanceof Number)
                ? " ساعت کارکرد ثبت نشده است." : "";
        return reply(str(p, "fieldFa") + " دستور کار " + updated.woNo() + " از «"
                        + str(p, "oldValue") + "» به «" + str(p, "newValue")
                        + "» تغییر کرد و در سابقه ثبت شد." + note,
                List.of(new AssistantDtos.ChatAction("work-order",
                        "مشاهده دستور کار", updated.id(), updated.equipmentId())));
    }

    private AssistantDtos.ChatResponse executeEditRequest(
            Long userId, Map<String, Object> p) {
        Long id = lng(p, "repairRequestId");
        String field = str(p, "editField");
        RepairRequestDtos.Response updated = switch (field == null ? "" : field) {
            case "SEVERITY" -> repairRequestService.changeSeverity(id, str(p, "severity"));
            case "DESCRIPTION" ->
                    repairRequestService.changeDescription(id, str(p, "editValue"));
            case "SUPERVISOR" ->
                    repairRequestService.changeSupervisor(id, lng(p, "personId"));
            case "STATUS" -> repairRequestService.markTriage(id);
            default -> throw new IllegalArgumentException("ویرایش نامعتبر درخواست");
        };
        pendingService.recordHistory(userId, "REPAIR_REQUEST", updated.id(),
                updated.requestNo(), str(p, "fieldFa"), str(p, "oldValue"),
                str(p, "newValue"),
                str(p, "fieldFa") + " درخواست " + updated.requestNo()
                        + " از دستیار چتی از «" + str(p, "oldValue") + "» به «"
                        + str(p, "newValue") + "» تغییر کرد.");
        pendingService.remember(userId, updated.equipmentId(), null, updated.id());
        if ("SUPERVISOR".equals(field) && updated.supervisorId() != null) {
            notificationService.notifyUsers(List.of(updated.supervisorId()), userId,
                    "درخواست تعمیر به شما ارجاع شد",
                    "درخواست " + updated.requestNo() + " (" + updated.equipmentName()
                            + ") برای بررسی به شما ارجاع شد.",
                    null);
        }
        return reply(str(p, "fieldFa") + " درخواست " + updated.requestNo() + " از «"
                        + str(p, "oldValue") + "» به «" + str(p, "newValue")
                        + "» تغییر کرد و در سابقه ثبت شد.",
                List.of(new AssistantDtos.ChatAction("repair-request",
                        "مشاهده درخواست‌های تعمیر", null,
                        updated.equipmentId(), updated.id())));
    }

    // ---------- پیدا کردن موجودیت‌ها (ابهام یعنی پرسش، نه حدس) ----------

    private Res<EquipmentDtos.Response> resolveEquipment(
            User actor, Map<String, Object> p) {
        Long id = lng(p, "equipmentId");
        if (id != null) {
            try {
                return Res.ok(equipmentService.getById(id));
            } catch (RuntimeException e) {
                p.remove("equipmentId");
            }
        }
        String query = str(p, "equipmentQuery");
        if (isBlank(query) && Boolean.TRUE.equals(p.get("reference"))) {
            var context = pendingService.context(actor.getId());
            if (context != null && context.getLastEquipmentId() != null) {
                try {
                    return Res.ok(equipmentService.getById(context.getLastEquipmentId()));
                } catch (RuntimeException ignored) {
                    // دستگاه زمینه دیگر نیست؛ پایین پرسیده می‌شود.
                }
            }
            return Res.err("«همون» یعنی کدام دستگاه؟ در این گفتگو دستگاهی مشخص نشده؛ "
                    + "اسم یا کد دستگاه را بگو.");
        }
        if (isBlank(query)) {
            return Res.err("کدام دستگاه؟ اسم یا کد دستگاه را بگو.");
        }
        List<EquipmentDtos.Response> found = tools.searchEquipment(query.trim());
        if (found.isEmpty()) {
            return Res.err("دستگاهی به اسم یا کد «" + query.trim()
                    + "» پیدا نکردم؛ اسم کامل یا کدش را بگو. چیزی اجرا نشد.");
        }
        List<EquipmentDtos.Response> exact = found.stream()
                .filter(e -> query.trim().equalsIgnoreCase(e.code())
                        || query.trim().equals(e.name()))
                .toList();
        if (exact.size() == 1) {
            return Res.ok(exact.get(0));
        }
        if (found.size() > 1) {
            String names = found.stream().limit(5)
                    .map(e -> "• " + e.name() + " (" + e.code() + ")"
                            + (e.locationName() == null ? "" : " — " + e.locationName()))
                    .collect(Collectors.joining("\n"));
            return Res.err("چند دستگاه شبیه «" + query.trim()
                    + "» پیدا شد؛ اجرا نکردم. کدام‌یکی؟ کدش را بگو:\n" + names);
        }
        return Res.ok(found.get(0));
    }

    private Res<WorkOrderDtos.Response> resolveWorkOrder(
            User actor, Map<String, Object> p) {
        Long id = lng(p, "workOrderId");
        if (id != null) {
            try {
                return Res.ok(workOrderService.getById(id));
            } catch (RuntimeException e) {
                p.remove("workOrderId");
            }
        }
        String no = str(p, "workOrderNo");
        if (isBlank(no) && Boolean.TRUE.equals(p.get("reference"))) {
            var context = pendingService.context(actor.getId());
            if (context != null && context.getLastWorkOrderId() != null) {
                try {
                    return Res.ok(workOrderService.getById(context.getLastWorkOrderId()));
                } catch (RuntimeException ignored) {
                    // دستور کار زمینه دیگر نیست.
                }
            }
            return Res.err("«همون» یعنی کدام دستور کار؟ شماره‌اش را بگو، مثلاً WO-0007.");
        }
        if (isBlank(no)) {
            return Res.err("شماره دستور کار را بگو، مثلاً WO-0007.");
        }
        WorkOrderDtos.Response wo = tools.findWorkOrderByNo(normalizeNo(no, "WO"));
        return wo == null
                ? Res.err("دستور کاری با شماره «" + no
                        + "» پیدا نکردم؛ شماره را چک کن. چیزی اجرا نشد.")
                : Res.ok(wo);
    }

    private Res<RepairRequestDtos.Response> resolveRequest(
            User actor, Map<String, Object> p) {
        Long id = lng(p, "repairRequestId");
        if (id != null) {
            try {
                return Res.ok(repairRequestService.getById(id));
            } catch (RuntimeException e) {
                p.remove("repairRequestId");
            }
        }
        String no = str(p, "repairRequestNo");
        if (isBlank(no) && Boolean.TRUE.equals(p.get("reference"))) {
            var context = pendingService.context(actor.getId());
            if (context != null && context.getLastRepairRequestId() != null) {
                try {
                    return Res.ok(repairRequestService.getById(
                            context.getLastRepairRequestId()));
                } catch (RuntimeException ignored) {
                    // درخواست زمینه دیگر نیست.
                }
            }
            return Res.err("«همون» یعنی کدام درخواست؟ شماره‌اش را بگو، مثلاً REQ-0001.");
        }
        if (isBlank(no)) {
            return Res.err("شماره درخواست تعمیر را بگو، مثلاً REQ-0001.");
        }
        String wanted = normalizeNo(no, "REQ");
        return repairRequestService.listAll().stream()
                .filter(r -> wanted.equalsIgnoreCase(r.requestNo()))
                .findFirst()
                .map(Res::ok)
                .orElseGet(() -> Res.err("درخواستی با شماره «" + no
                        + "» پیدا نکردم؛ شماره را چک کن. چیزی اجرا نشد."));
    }

    /**
     * پیدا کردن شخص با نام کامل/بخشی/نام کاربری؛ roleFilter اگر پر باشد
     * شخص باید همان نقش را داشته باشد (تکنسین برای تخصیص، سرپرست نت
     * برای سرپرستی؛ مدیر سیستم هم سرپرست محسوب می‌شود).
     */
    private Res<UserDtos.Response> resolvePerson(String query, String roleFilter) {
        if (isBlank(query)) {
            return Res.err("اسم شخص را بگو.");
        }
        String wanted = query.trim();
        List<UserDtos.Response> active = userService.listAll().stream()
                .filter(UserDtos.Response::active).toList();
        List<UserDtos.Response> exact = active.stream()
                .filter(u -> wanted.equals(u.fullName())
                        || wanted.equalsIgnoreCase(u.username()))
                .toList();
        List<UserDtos.Response> found = exact.size() == 1 ? exact
                : active.stream()
                        .filter(u -> u.fullName().contains(wanted)
                                || wanted.contains(u.fullName()))
                        .toList();
        if (found.isEmpty()) {
            return Res.err("کاربری به اسم «" + wanted
                    + "» پیدا نکردم؛ اسم کاملش را بگو. چیزی اجرا نشد.");
        }
        if (found.size() > 1) {
            String names = found.stream().limit(5)
                    .map(u -> "• " + u.fullName() + " (" + u.roleName() + ")")
                    .collect(Collectors.joining("\n"));
            return Res.err("چند کاربر شبیه «" + wanted
                    + "» پیدا شد؛ اجرا نکردم. کدام‌یکی؟ اسم کامل را بگو:\n" + names);
        }
        UserDtos.Response person = found.get(0);
        if (roleFilter != null && !roleFilter.equals(person.roleName())
                && !("سرپرست نت".equals(roleFilter)
                        && "مدیر سیستم".equals(person.roleName()))) {
            return Res.err("«" + person.fullName() + "» نقش «" + person.roleName()
                    + "» دارد، نه «" + roleFilter + "»؛ شخص دیگری را بگو. "
                    + "چیزی اجرا نشد.");
        }
        return Res.ok(person);
    }

    private Res<EquipmentDtos.CategoryOption> resolveCategory(
            String query, EquipmentDtos.FormOptions options) {
        List<EquipmentDtos.CategoryOption> exact = options.categories().stream()
                .filter(c -> query.trim().equals(c.name())
                        || query.trim().equalsIgnoreCase(c.code()))
                .toList();
        if (exact.size() == 1) {
            return Res.ok(exact.get(0));
        }
        List<EquipmentDtos.CategoryOption> found = options.categories().stream()
                .filter(c -> c.name().contains(query.trim())
                        || query.trim().contains(c.name()))
                .toList();
        if (found.size() == 1) {
            return Res.ok(found.get(0));
        }
        String all = options.categories().stream()
                .map(EquipmentDtos.CategoryOption::name)
                .collect(Collectors.joining("، "));
        return Res.err(found.isEmpty()
                ? "دسته «" + query + "» را پیدا نکردم. دسته‌های موجود: " + all
                        + "\nکدام دسته؟"
                : "چند دسته شبیه «" + query + "» هست؛ کدام‌یکی؟ " + all);
    }

    private Res<EquipmentDtos.LocationOption> resolveLocation(
            String query, EquipmentDtos.FormOptions options) {
        List<EquipmentDtos.LocationOption> exact = options.locations().stream()
                .filter(l -> query.trim().equalsIgnoreCase(l.name()))
                .toList();
        if (exact.size() == 1) {
            return Res.ok(exact.get(0));
        }
        List<EquipmentDtos.LocationOption> found = options.locations().stream()
                .filter(l -> l.name().contains(query.trim())
                        || query.trim().contains(l.name()))
                .toList();
        if (found.size() == 1) {
            return Res.ok(found.get(0));
        }
        String names = (found.isEmpty() ? options.locations() : found).stream()
                .limit(12).map(EquipmentDtos.LocationOption::name)
                .collect(Collectors.joining("، "));
        return Res.err(found.isEmpty()
                ? "محل «" + query + "» را پیدا نکردم. محل‌های موجود: " + names
                        + "\nکدام محل؟"
                : "چند محل شبیه «" + query + "» هست؛ کدام‌یکی؟ " + names);
    }

    private Res<EquipmentDtos.ManufacturerOption> resolveManufacturer(
            String query, EquipmentDtos.FormOptions options) {
        List<EquipmentDtos.ManufacturerOption> exact = options.manufacturers().stream()
                .filter(m -> query.trim().equalsIgnoreCase(m.name()))
                .toList();
        if (exact.size() == 1) {
            return Res.ok(exact.get(0));
        }
        List<EquipmentDtos.ManufacturerOption> found = options.manufacturers().stream()
                .filter(m -> m.name().toLowerCase().contains(query.trim().toLowerCase())
                        || query.trim().toLowerCase().contains(m.name().toLowerCase()))
                .toList();
        if (found.size() == 1) {
            return Res.ok(found.get(0));
        }
        String names = (found.isEmpty() ? options.manufacturers() : found).stream()
                .map(EquipmentDtos.ManufacturerOption::name)
                .collect(Collectors.joining("، "));
        return Res.err(found.isEmpty()
                ? "سازنده «" + query + "» در فهرست نیست. سازنده‌های موجود: " + names
                : "چند سازنده شبیه «" + query + "» هست؛ کدام‌یکی؟ " + names);
    }

    private Res<UserDtos.RoleDto> resolveRole(String query) {
        String wanted = switch (query.trim()) {
            case "سرپرست" -> "سرپرست نت";
            case "پرستار", "درخواست‌کننده" -> "درخواست‌کننده";
            default -> query.trim();
        };
        List<UserDtos.RoleDto> roles = userService.listRoles();
        return roles.stream()
                .filter(r -> wanted.equals(r.name()))
                .findFirst()
                .map(Res::ok)
                .orElseGet(() -> Res.err("نقش «" + query + "» را پیدا نکردم. نقش‌ها: "
                        + roles.stream().map(UserDtos.RoleDto::name)
                                .collect(Collectors.joining("، "))
                        + "\nکدام نقش؟"));
    }

    // ---------- مجوز و ابزار ----------

    private boolean isAdmin(User actor) {
        return SecurityAuthorities.isAdmin(actor.getRole());
    }

    private boolean hasAny(User actor, String... permissions) {
        if (isAdmin(actor)) {
            return true;
        }
        Set<String> authorities = SecurityAuthorities.of(actor.getRole()).stream()
                .map(a -> a.getAuthority()).collect(Collectors.toSet());
        for (String permission : permissions) {
            if (authorities.contains(permission)) {
                return true;
            }
        }
        return false;
    }

    /** مدیر سیستم و سرپرست نت سابقه تغییر همه کاربران را می‌بینند. */
    public boolean canSeeAllHistory(Long userId) {
        try {
            return hasAny(userService.findOrThrow(userId), "work_order:manage");
        } catch (RuntimeException e) {
            return false;
        }
    }

    public String userDisplayName(Long userId) {
        return userName(userId);
    }

    private String userName(Long userId) {
        return userService.listAll().stream()
                .filter(u -> u.id().equals(userId))
                .map(UserDtos.Response::fullName)
                .findFirst().orElse("—");
    }

    private Map<String, Object> payloadFrom(ParsedCommand cmd) {
        Map<String, Object> p = new LinkedHashMap<>();
        put(p, "intent", cmd.intent());
        put(p, "equipmentQuery", cmd.equipmentQuery());
        put(p, "workOrderNo", cmd.workOrderNo());
        put(p, "repairRequestNo", cmd.repairRequestNo());
        put(p, "targetStatus", cmd.targetStatus());
        put(p, "description", cmd.description());
        if (cmd.laborHours() != null) p.put("laborHours", cmd.laborHours());
        put(p, "equipmentName", cmd.equipmentName());
        put(p, "categoryQuery", cmd.categoryQuery());
        put(p, "locationQuery", cmd.locationQuery());
        put(p, "manufacturerQuery", cmd.manufacturerQuery());
        put(p, "model", cmd.model());
        put(p, "serialNo", cmd.serialNo());
        put(p, "fullName", cmd.fullName());
        put(p, "username", cmd.username());
        put(p, "roleQuery", cmd.roleQuery());
        put(p, "department", cmd.department());
        put(p, "mobile", cmd.mobile());
        put(p, "email", cmd.email());
        put(p, "personQuery", cmd.personQuery());
        put(p, "priority", cmd.priority());
        put(p, "severity", cmd.severity());
        put(p, "editField", cmd.editField());
        put(p, "editValue", cmd.editValue());
        if (cmd.isReference()) p.put("reference", true);
        return p;
    }

    private void mergeParsed(Map<String, Object> p, ParsedCommand cmd) {
        Map<String, Object> fresh = payloadFrom(cmd);
        fresh.remove("intent");
        // نام در پیام ادامه هم برای دستگاه و هم کاربر استخراج می‌شود؛
        // فقط فیلد مربوط به همان پیش‌نویس را نگه می‌داریم.
        if ("CREATE_EQUIPMENT".equals(str(p, "intent"))) {
            fresh.remove("fullName");
        }
        if ("CREATE_USER".equals(str(p, "intent"))) {
            fresh.remove("equipmentName");
        }
        p.putAll(fresh);
    }

    private String answerValue(String missingField, String raw) {
        String value = raw.replaceAll("\\s+(رو|را)$", "").trim();
        return switch (missingField) {
            case "workOrderNo" -> normalizeNo(value, "WO");
            case "repairRequestNo" -> normalizeNo(value, "REQ");
            case "priority" -> priorityAnswer(value);
            case "severity" -> severityAnswer(value);
            case "targetStatus" -> statusAnswer(value);
            case "editValue" -> eqStatusAnswer(value);
            default -> value;
        };
    }

    private String normalizeNo(String value, String prefix) {
        String digits = value.replaceAll("[^0-9]", "");
        if (!digits.isEmpty() && value.replaceAll("[A-Za-z\\-\\s]", "")
                .matches("[0-9]+")) {
            return prefix + "-" + String.format("%04d", Integer.parseInt(digits));
        }
        return value.toUpperCase();
    }

    private String priorityAnswer(String value) {
        if (containsAny(value, "فوری", "بحرانی")) return "URGENT";
        if (value.contains("بالا")) return "HIGH";
        if (value.contains("متوسط")) return "MEDIUM";
        if (value.contains("پایین") || value.contains("کم")) return "LOW";
        return value;
    }

    private String severityAnswer(String value) {
        if (containsAny(value, "توقف کامل", "بحرانی")) return "FULL_STOP";
        if (containsAny(value, "افت عملکرد", "جزئی")) return "DEGRADED";
        if (containsAny(value, "قابل تحمل", "خفیف")) return "TOLERABLE";
        return value;
    }

    private String statusAnswer(String value) {
        if (value.contains("در حال انجام")) return "IN_PROGRESS";
        if (value.contains("انجام")) return "DONE";
        if (value.contains("بسته")) return "CLOSED";
        if (value.contains("قطعه")) return "WAITING_PART";
        if (value.contains("تصمیم")) return "WAITING_DECISION";
        return value;
    }

    private String eqStatusAnswer(String value) {
        if (value.contains("تعمیر")) return "IN_REPAIR";
        if (containsAny(value, "متوقف", "خارج از سرویس")) return "STOPPED";
        if (value.contains("رزرو")) return "RESERVED";
        if (value.contains("فعال")) return "ACTIVE";
        return value;
    }

    private void rememberFromPayload(Long userId, Map<String, Object> p) {
        pendingService.remember(userId, lng(p, "equipmentId"),
                lng(p, "workOrderId"), lng(p, "repairRequestId"));
    }

    private void put(Map<String, Object> p, String key, String value) {
        if (value != null && !value.isBlank()) {
            p.put(key, value);
        }
    }

    private String str(Map<String, Object> p, String key) {
        Object value = p.get(key);
        return value == null ? null : value.toString();
    }

    private Long lng(Map<String, Object> p, String key) {
        Object value = p.get(key);
        return value instanceof Number n ? n.longValue() : null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String orDash(String value) {
        return isBlank(value) ? "—" : value;
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private String safeMessage(RuntimeException e) {
        return e.getMessage() == null || e.getMessage().isBlank()
                ? "خطای نامشخص؛ دوباره تلاش کن." : e.getMessage();
    }

    private AssistantDtos.ChatResponse reply(String text,
                                             List<AssistantDtos.ChatAction> actions) {
        return new AssistantDtos.ChatResponse(text, actions);
    }
}
