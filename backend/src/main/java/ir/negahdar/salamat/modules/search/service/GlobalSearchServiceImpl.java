package ir.negahdar.salamat.modules.search.service;

import ir.negahdar.salamat.common.text.PersianText;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.inventory.model.Part;
import ir.negahdar.salamat.modules.inventory.repository.PartRepository;
import ir.negahdar.salamat.modules.search.web.SearchDtos;
import ir.negahdar.salamat.modules.unplanned.model.RepairRequest;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.repository.RepairRequestRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * پیاده‌سازی جست‌وجوی سراسری. نرمال‌سازی فارسی (ارقام، ي/ك، نیم‌فاصله و
 * جداکننده کد) در PersianText است و روی داده خوانده‌شده انجام می‌شود تا
 * هر دو دیتابیس H2 و PostgreSQL یک رفتار داشته باشند؛ نتیجه هر گروه
 * محدود و بر اساس نزدیکی کد/نام رتبه‌بندی می‌شود.
 *
 * <p>محدوده نقش: مدیر سیستم، سرپرست نت (work_order:manage) و مدیر
 * بیمارستان (report:read) همه را می‌بینند؛ تکنسین (work_order:execute)
 * دستگاه و قطعه و دستور کار ارجاع‌شده به خودش و درخواست همان دستور کار
 * را؛ درخواست‌کننده دستگاه و درخواست و دستور کار خودش را و قطعه انبار
 * را نمی‌بیند. کاربر بدون این مجوزها فقط دستگاه می‌بیند (همان دسترسی
 * فهرست تجهیزات).</p>
 */
@Service
public class GlobalSearchServiceImpl implements GlobalSearchService {

    static final int MAX_LIMIT_PER_GROUP = 10;
    static final int MIN_QUERY_LENGTH = 2;
    private static final int MAX_QUERY_LENGTH = 100;

    private static final Map<String, String> WORK_ORDER_STATUS_LABELS = Map.of(
            "NEW", "جدید",
            "ASSIGNED", "ارجاع شده",
            "IN_PROGRESS", "در حال انجام",
            "WAITING_PART", "در انتظار قطعه",
            "WAITING_DECISION", "در انتظار تصمیم",
            "DONE", "انجام‌شده، در انتظار تأیید بخش",
            "RETURNED", "برگشت برای اصلاح",
            "CLOSED", "بسته شده");
    private static final Map<String, String> WORK_ORDER_TYPE_LABELS = Map.of(
            "REPAIR", "تعمیر",
            "PM", "سرویس دوره‌ای",
            "CALIBRATION", "کالیبراسیون",
            "INSTALLATION", "نصب",
            "INSPECTION", "بازرسی");
    private static final Map<String, String> WORK_ORDER_PRIORITY_LABELS = Map.of(
            "LOW", "کم",
            "MEDIUM", "متوسط",
            "HIGH", "بالا",
            "URGENT", "فوری");
    private static final Map<String, String> REQUEST_STATUS_LABELS = Map.of(
            "NEW", "جدید",
            "TRIAGE", "در بررسی",
            "CONVERTED", "تبدیل به دستور کار",
            "REJECTED", "رد شده");
    private static final Map<String, String> SEVERITY_LABELS = Map.of(
            "FULL_STOP", "توقف کامل",
            "DEGRADED", "کارکرد ناقص",
            "TOLERABLE", "قابل تحمل");

    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final PartRepository partRepository;

    public GlobalSearchServiceImpl(EquipmentRepository equipmentRepository,
                                   WorkOrderRepository workOrderRepository,
                                   RepairRequestRepository repairRequestRepository,
                                   PartRepository partRepository) {
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.partRepository = partRepository;
    }

    @Transactional(readOnly = true)
    @Override
    public SearchDtos.Response search(String query, int limit, Long userId,
                                      Set<String> authorities) {
        String q = query == null ? "" : query.trim();
        if (q.length() > MAX_QUERY_LENGTH) {
            q = q.substring(0, MAX_QUERY_LENGTH);
        }
        int perGroup = Math.max(1, Math.min(limit, MAX_LIMIT_PER_GROUP));
        if (PersianText.compact(q).length() < MIN_QUERY_LENGTH) {
            return new SearchDtos.Response(q, List.of(), List.of(), List.of(),
                    List.of(), 0);
        }

        Set<String> auth = authorities == null ? Set.of() : authorities;
        boolean seeAll = auth.contains(SecurityAuthorities.ADMIN)
                || auth.contains("work_order:manage")
                || auth.contains("report:read")
                || auth.contains("dashboard:read");
        boolean technician = auth.contains("work_order:execute");
        boolean requester = auth.contains("repair_request:create");

        List<SearchDtos.Hit> equipment = searchEquipment(q, perGroup);
        List<SearchDtos.Hit> workOrders = (seeAll || technician || requester)
                ? searchWorkOrders(q, perGroup, userId, seeAll, technician, requester)
                : List.of();
        List<SearchDtos.Hit> repairRequests = (seeAll || technician || requester)
                ? searchRepairRequests(q, perGroup, userId, seeAll, technician)
                : List.of();
        // قطعه و موجودی انبار برای درخواست‌کننده نیست.
        List<SearchDtos.Hit> parts = (seeAll || technician)
                ? searchParts(q, perGroup)
                : List.of();

        int total = equipment.size() + workOrders.size()
                + repairRequests.size() + parts.size();
        return new SearchDtos.Response(q, equipment, workOrders,
                repairRequests, parts, total);
    }

    private List<SearchDtos.Hit> searchEquipment(String q, int limit) {
        List<Equipment> matched = new ArrayList<>();
        for (Equipment e : equipmentRepository.findAllForSearch()) {
            if (matchesAny(q, e.getCode(), e.getName(), e.getSerialNo(),
                    e.getModel(), e.getUdi(),
                    e.getCategory() == null ? null : e.getCategory().getName(),
                    e.getManufacturer() == null ? null
                            : e.getManufacturer().getName(),
                    e.getLocation() == null ? null : e.getLocation().getName())) {
                matched.add(e);
            }
        }
        matched.sort(Comparator
                .comparingInt((Equipment e) -> rank(q, e.getCode(), e.getName()))
                .thenComparingInt(e -> "SCRAPPED".equals(e.getStatus().name())
                        ? 1 : 0)
                .thenComparing(Equipment::getName));
        return top(matched, limit, e -> new SearchDtos.Hit(
                "EQUIPMENT", e.getId(), e.getCode(), e.getName(),
                joinParts(
                        e.getLocation() == null ? null
                                : "بخش " + e.getLocation().getName(),
                        e.getModel(),
                        e.getSerialNo() == null ? null
                                : "سریال " + e.getSerialNo()),
                e.getStatus().name(), e.getStatus().label(),
                equipmentTone(e.getStatus().name())));
    }

    private List<SearchDtos.Hit> searchWorkOrders(String q, int limit,
                                                  Long userId, boolean seeAll,
                                                  boolean technician,
                                                  boolean requester) {
        List<WorkOrder> matched = new ArrayList<>();
        for (WorkOrder w : workOrderRepository.findAllForSearch()) {
            if (!seeAll && !workOrderVisible(w, userId, technician, requester)) {
                continue;
            }
            String title = workOrderTitle(w);
            if (matchesAny(q, w.getWoNo(), title,
                    w.getEquipment() == null ? null : w.getEquipment().getName(),
                    w.getEquipment() == null ? null : w.getEquipment().getCode(),
                    w.getRequest() == null ? null : w.getRequest().getRequestNo(),
                    w.getFailureMode() == null ? null
                            : w.getFailureMode().getName(),
                    w.getAssignedTo() == null ? null
                            : w.getAssignedTo().getFullName())) {
                matched.add(w);
            }
        }
        // دستور کار باز قبل از بسته‌شده می‌آید تا زیر سابقه گم نشود.
        matched.sort(Comparator
                .comparingInt((WorkOrder w) -> rank(q, w.getWoNo(),
                        workOrderTitle(w)))
                .thenComparingInt(w -> "CLOSED".equals(w.getStatus().name())
                        ? 1 : 0)
                .thenComparing(Comparator.comparing(WorkOrder::getId).reversed()));
        return top(matched, limit, w -> new SearchDtos.Hit(
                "WORK_ORDER", w.getId(), w.getWoNo(), workOrderTitle(w),
                joinParts(
                        w.getEquipment() == null ? null
                                : w.getEquipment().getCode(),
                        w.getAssignedTo() == null ? "بدون تکنسین"
                                : "تکنسین: " + w.getAssignedTo().getFullName(),
                        "اولویت " + label(WORK_ORDER_PRIORITY_LABELS,
                                w.getPriority().name())),
                w.getStatus().name(),
                label(WORK_ORDER_STATUS_LABELS, w.getStatus().name()),
                workOrderTone(w.getStatus().name())));
    }

    private List<SearchDtos.Hit> searchRepairRequests(String q, int limit,
                                                      Long userId,
                                                      boolean seeAll,
                                                      boolean technician) {
        // درخواست‌هایی که دستور کارشان به تکنسین ارجاع شده است.
        Set<Long> technicianRequestIds = technician && !seeAll
                ? workOrderRepository.findAllForSearch().stream()
                        .filter(w -> w.getAssignedTo() != null
                                && w.getAssignedTo().getId().equals(userId)
                                && w.getRequest() != null)
                        .map(w -> w.getRequest().getId())
                        .collect(java.util.stream.Collectors.toSet())
                : Set.of();
        List<RepairRequest> matched = new ArrayList<>();
        for (RepairRequest r : repairRequestRepository.findAllForSearch()) {
            boolean visible = seeAll
                    || (r.getRequester() != null
                            && r.getRequester().getId().equals(userId))
                    || technicianRequestIds.contains(r.getId());
            if (!visible) {
                continue;
            }
            if (matchesAny(q, r.getRequestNo(), r.getDescription(),
                    r.getEquipment() == null ? null : r.getEquipment().getName(),
                    r.getEquipment() == null ? null : r.getEquipment().getCode(),
                    r.getRequester() == null ? null
                            : r.getRequester().getFullName())) {
                matched.add(r);
            }
        }
        matched.sort(Comparator
                .comparingInt((RepairRequest r) -> rank(q, r.getRequestNo(),
                        repairRequestTitle(r)))
                .thenComparingInt(r -> switch (r.getStatus().name()) {
                    case "NEW", "TRIAGE" -> 0;
                    default -> 1;
                })
                .thenComparing(Comparator.comparing(RepairRequest::getId)
                        .reversed()));
        return top(matched, limit, r -> new SearchDtos.Hit(
                "REPAIR_REQUEST", r.getId(), r.getRequestNo(),
                repairRequestTitle(r),
                joinParts(
                        r.getEquipment() == null ? null
                                : r.getEquipment().getName() + " ("
                                        + r.getEquipment().getCode() + ")",
                        r.getRequester() == null ? null
                                : "درخواست‌کننده: "
                                        + r.getRequester().getFullName(),
                        "شدت " + label(SEVERITY_LABELS, r.getSeverity().name())),
                r.getStatus().name(),
                label(REQUEST_STATUS_LABELS, r.getStatus().name()),
                requestTone(r.getStatus().name())));
    }

    private List<SearchDtos.Hit> searchParts(String q, int limit) {
        List<Part> matched = new ArrayList<>();
        for (Part p : partRepository.findAllByOrderByCodeAsc()) {
            if (matchesAny(q, p.getCode(), p.getName(), p.getCategory(),
                    p.getCompatibleManufacturer(), p.getCompatibleModel(),
                    p.getStorageLocation(), p.getSupplierName())) {
                matched.add(p);
            }
        }
        matched.sort(Comparator
                .comparingInt((Part p) -> rank(q, p.getCode(), p.getName()))
                .thenComparing(Part::getName));
        return top(matched, limit, p -> {
            String status;
            String statusLabel;
            String tone;
            if (p.getCurrentStock() <= 0) {
                status = "OUT";
                statusLabel = "تمام شده";
                tone = "danger";
            } else if (p.isLowStock()) {
                status = "LOW";
                statusLabel = "زیر حداقل موجودی";
                tone = "warning";
            } else {
                status = "OK";
                statusLabel = "موجود";
                tone = "success";
            }
            return new SearchDtos.Hit(
                    "PART", p.getId(), p.getCode(), p.getName(),
                    joinParts(p.getCategory(),
                            "موجودی " + p.getCurrentStock() + " " + p.getUnit(),
                            p.getStorageLocation()),
                    status, statusLabel, tone);
        });
    }

    private static boolean workOrderVisible(WorkOrder w, Long userId,
                                            boolean technician,
                                            boolean requester) {
        // تکنسین: ارجاع‌شده به خودش؛ درخواست‌کننده: دستور کارِ درخواست خودش.
        boolean assignedToMe = technician && w.getAssignedTo() != null
                && w.getAssignedTo().getId().equals(userId);
        boolean fromMyRequest = requester && w.getRequest() != null
                && w.getRequest().getRequester() != null
                && w.getRequest().getRequester().getId().equals(userId);
        return assignedToMe || fromMyRequest;
    }

    private static String workOrderTitle(WorkOrder w) {
        String type = label(WORK_ORDER_TYPE_LABELS, w.getType().name());
        String equipment = w.getEquipment() == null ? "" : w.getEquipment().getName();
        return equipment.isBlank() ? type : type + " " + equipment;
    }

    private static String repairRequestTitle(RepairRequest r) {
        if (r.getDescription() != null && !r.getDescription().isBlank()) {
            String description = r.getDescription().trim();
            return description.length() > 80
                    ? description.substring(0, 80) + "…"
                    : description;
        }
        return r.getEquipment() == null
                ? "درخواست تعمیر"
                : "درخواست تعمیر " + r.getEquipment().getName();
    }

    /** رتبه نزدیکی: کد دقیق، شروع کد، شروع عنوان، بقیه. */
    private static int rank(String q, String code, String title) {
        String compactQuery = PersianText.compact(q);
        String compactCode = PersianText.compact(code);
        if (compactCode.equals(compactQuery)) {
            return 0;
        }
        if (!compactCode.isEmpty() && compactCode.startsWith(compactQuery)) {
            return 1;
        }
        if (PersianText.normalize(title).startsWith(PersianText.normalize(q))) {
            return 2;
        }
        return 3;
    }

    private static boolean matchesAny(String q, String... values) {
        for (String value : values) {
            if (PersianText.matches(q, value)) {
                return true;
            }
        }
        return false;
    }

    private static <T> List<SearchDtos.Hit> top(List<T> items, int limit,
                                                Function<T, SearchDtos.Hit> map) {
        return items.stream().limit(limit).map(map).toList();
    }

    private static String joinParts(String... parts) {
        List<String> kept = new ArrayList<>();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                kept.add(part.trim());
            }
        }
        return String.join(" • ", kept);
    }

    private static String label(Map<String, String> labels, String key) {
        return labels.getOrDefault(key, key);
    }

    // لحن‌ها همان نظام یکدست وضعیت‌ها در فرانت‌اندند
    // (frontend/src/shared/lib/status.ts): قرمز معوق/خراب، زرد هشدار،
    // سبز انجام‌شده/سالم، آبی در انتظار تأیید/بررسی، خاکستری بسته/اسقاط.
    private static String equipmentTone(String status) {
        return switch (status) {
            case "ACTIVE" -> "success";
            case "IN_REPAIR" -> "warning";
            case "RESERVED" -> "info";
            case "STOPPED", "MISSING", "UNABLE_TO_LOCATE" -> "danger";
            default -> "muted";
        };
    }

    private static String workOrderTone(String status) {
        return switch (status) {
            case "RETURNED" -> "danger";
            case "WAITING_PART", "WAITING_DECISION" -> "warning";
            case "CLOSED" -> "success";
            // NEW/ASSIGNED/IN_PROGRESS و DONE (در انتظار تأیید بخش) آبی‌اند.
            case "NEW", "ASSIGNED", "IN_PROGRESS", "DONE" -> "info";
            default -> "muted";
        };
    }

    private static String requestTone(String status) {
        return switch (status) {
            case "NEW", "TRIAGE" -> "info";
            case "CONVERTED" -> "success";
            case "REJECTED" -> "danger";
            default -> "muted";
        };
    }
}
