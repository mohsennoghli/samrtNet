package ir.negahdar.salamat.modules.assistant.service;

import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** مفسر قانون‌محور فارسی؛ پیام کاربر را به یک ابزار نگاشت می‌کند. */
@Service
public class AssistantServiceImpl implements AssistantService {

    private static final Map<String, String> WO_STATUS_FA = Map.of(
            "NEW", "جدید",
            "ASSIGNED", "تخصیص‌یافته",
            "IN_PROGRESS", "در حال انجام",
            "WAITING_PART", "در انتظار قطعه",
            "WAITING_DECISION", "در انتظار تصمیم",
            "DONE", "انجام‌شده",
            "CLOSED", "بسته‌شده");

    private static final Map<String, String> EQ_STATUS_FA = Map.of(
            "ACTIVE", "فعال",
            "IN_USE", "در حال استفاده",
            "UNDER_MAINTENANCE", "در حال تعمیر",
            "OUT_OF_SERVICE", "خارج از سرویس",
            "SCRAPPED", "اسقاط‌شده");

    private static final String[] COMMAND_WORDS = {
            "دستور", "کار", "بزن", "بساز", "ثبت", "ایجاد", "صادر", "کن",
            "رو", "را", "لطفا", "لطفاً", "یک", "یه", "برای", "واسه", "برا",
            "اطلاعات", "پیدا", "جستجو", "بگو", "نشون", "نمایش", "بده",
            "گزارش", "اعتباربخشی", "سررسید", "عقب", "افتاده", "گذشته",
            "سرویس", "باز", "لیست", "چند", "چی", "چیه", "هست", "کدوم"};

    private final AssistantTools tools;

    public AssistantServiceImpl(AssistantTools tools) {
        this.tools = tools;
    }

    @Override
    public AssistantDtos.ChatResponse chat(Long userId, String message) {
        String raw = message == null ? "" : message.trim();
        if (raw.isEmpty()) {
            return reply("سلام! چه کاری برات انجام بدم؟ " + tools.helpText(), List.of());
        }
        String text = normalize(raw);

        if (text.contains("راهنما") || text.contains("کمک")
                || text.contains("چه کار") || text.contains("چیکار") || text.contains("چی کار")) {
            return reply(tools.helpText(), List.of());
        }
        if ((text.contains("سلام") || text.contains("درود")) && text.length() < 12) {
            return reply("سلام! خوشحالم که اینجایی. " + tools.helpText(), List.of());
        }
        if (text.contains("دستور کار")) {
            if (containsAny(text, "بزن", "بساز", "ثبت", "ایجاد", "صادر", "باز کن")) {
                return createWorkOrder(userId, raw, text);
            }
            return listOpenWorkOrders();
        }
        if (text.contains("گزارش") || text.contains("اعتباربخشی")) {
            return reply(tools.getAccreditationSummary(), List.of(
                    new AssistantDtos.ChatAction("report", "مشاهده گزارش کامل", null, null)));
        }
        if (text.contains("سررسید") || text.contains("عقب افتاده")
                || (text.contains("سرویس") && text.contains("گذشته"))) {
            return listOverduePm();
        }
        if (text.contains("اطلاعات") || text.contains("پیدا کن") || text.contains("جستجو")) {
            return equipmentInfo(stripCommandWords(text));
        }
        return reply("متوجه منظورت نشدم؛ فعلاً این کارها رو بلدم:\n" + tools.helpText(), List.of());
    }

    private AssistantDtos.ChatResponse createWorkOrder(Long userId, String raw, String text) {
        String query = extractEquipmentName(text);
        if (query.isBlank()) {
            return reply("برای کدوم دستگاه دستور کار بزنم؟ اسم دستگاه رو بگو؛ مثلاً «برای ونتیلاتور ICU دستور کار بزن».", List.of());
        }
        List<EquipmentDtos.Response> found = tools.searchEquipment(query);
        if (found.isEmpty()) {
            return reply("دستگاهی به اسم «" + query + "» پیدا نکردم؛ اسمش رو چک کن یا از لیست تجهیزات، کد دستگاه رو بگو.", List.of());
        }
        if (found.size() > 1) {
            String names = found.stream().limit(5)
                    .map(e -> "• " + e.name() + " (" + e.code() + ")")
                    .collect(Collectors.joining("\n"));
            return reply("چند دستگاه شبیه «" + query + "» پیدا شد؛ کدوم‌یکی؟\n" + names, List.of());
        }
        EquipmentDtos.Response eq = found.get(0);
        WorkOrderDtos.Response wo = tools.createWorkOrderForEquipment(
                eq.id(), userId, "درخواست ثبت‌شده از طریق دستیار هوشمند: " + raw);
        return reply("دستور کار " + wo.woNo() + " برای «" + eq.name() + "» صادر شد.",
                List.of(new AssistantDtos.ChatAction(
                        "work-order", "مشاهده دستور کار", wo.id(), eq.id())));
    }

    private AssistantDtos.ChatResponse listOpenWorkOrders() {
        List<WorkOrderDtos.Response> open = tools.listOpenWorkOrders();
        if (open.isEmpty()) {
            return reply("در حال حاضر هیچ دستور کار بازی نیست. همه‌چیز تحت کنترله.", List.of());
        }
        String lines = open.stream().limit(5)
                .map(w -> "• " + w.woNo() + " — " + w.equipmentName()
                        + " (" + WO_STATUS_FA.getOrDefault(w.status(), w.status()) + ")")
                .collect(Collectors.joining("\n"));
        String more = open.size() > 5 ? "\nو " + (open.size() - 5) + " مورد دیگر…" : "";
        return reply(open.size() + " دستور کار باز داریم:\n" + lines + more, List.of(
                new AssistantDtos.ChatAction("work-order", "مشاهده دستور کارها", null, null)));
    }

    private AssistantDtos.ChatResponse listOverduePm() {
        List<PmPlanDtos.Response> overdue = tools.listOverduePm();
        if (overdue.isEmpty()) {
            return reply("هیچ سرویس سررسیدگذشته‌ای نیست؛ برنامه‌های PM سر وقت هستن.", List.of());
        }
        String lines = overdue.stream().limit(5)
                .map(p -> "• " + p.equipmentName() + " — سررسید " + p.nextDueDate())
                .collect(Collectors.joining("\n"));
        String more = overdue.size() > 5 ? "\nو " + (overdue.size() - 5) + " مورد دیگر…" : "";
        return reply(overdue.size() + " سرویس سررسیدگذشته داریم:\n" + lines + more, List.of());
    }

    private AssistantDtos.ChatResponse equipmentInfo(String query) {
        if (query.isBlank()) {
            return reply("اطلاعات کدوم دستگاه رو می‌خوای؟ اسمش رو بگو؛ مثلاً «اطلاعات مانیتور بیمار رو بگو».", List.of());
        }
        List<EquipmentDtos.Response> found = tools.searchEquipment(query);
        if (found.isEmpty()) {
            return reply("دستگاهی به اسم «" + query + "» پیدا نکردم.", List.of());
        }
        if (found.size() > 1) {
            String names = found.stream().limit(5)
                    .map(e -> "• " + e.name() + " (" + e.code() + ")")
                    .collect(Collectors.joining("\n"));
            return reply("چند دستگاه شبیه «" + query + "» پیدا شد:\n" + names, List.of());
        }
        EquipmentDtos.Response e = found.get(0);
        String status = e.status() == null ? "نامشخص"
                : EQ_STATUS_FA.getOrDefault(e.status().name(), e.status().name());
        String replyText = "«" + e.name() + "»\n"
                + "کد: " + e.code() + "\n"
                + "وضعیت: " + status + "\n"
                + (e.categoryName() != null ? "دسته: " + e.categoryName() + "\n" : "")
                + (e.model() != null ? "مدل: " + e.model() + "\n" : "")
                + (e.locationName() != null ? "مکان: " + e.locationName() : "");
        return reply(replyText.strip(), List.of(new AssistantDtos.ChatAction(
                "equipment", "مشاهده پرونده کامل تجهیز", null, e.id())));
    }

    /** نام تجهیز بعد از «برای/واسه»؛ اگر نبود، کل پیام منهای کلمات دستوری. */
    private String extractEquipmentName(String text) {
        int idx = -1;
        for (String marker : new String[]{"برای", "واسه", "برا"}) {
            int i = text.indexOf(marker);
            if (i >= 0) {
                idx = i + marker.length();
                break;
            }
        }
        String part = idx >= 0 ? text.substring(idx) : text;
        return stripCommandWords(part);
    }

    private String stripCommandWords(String text) {
        String result = " " + text + " ";
        for (String word : COMMAND_WORDS) {
            result = result.replace(" " + word + " ", " ");
        }
        return result.trim().replaceAll("\\s+", " ");
    }

    private boolean containsAny(String text, String... words) {
        for (String w : words) {
            if (text.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** یکسان‌سازی ی/ک عربی و فارسی و فاصله‌ها. */
    private String normalize(String text) {
        return text.replace('ي', 'ی').replace('ك', 'ک')
                .replaceAll("\\s+", " ").trim();
    }

    private AssistantDtos.ChatResponse reply(String text, List<AssistantDtos.ChatAction> actions) {
        return new AssistantDtos.ChatResponse(text, actions == null ? List.of() : actions);
    }
}
