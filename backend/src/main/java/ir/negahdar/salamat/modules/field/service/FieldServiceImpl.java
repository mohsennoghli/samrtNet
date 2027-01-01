package ir.negahdar.salamat.modules.field.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.modules.field.web.FieldDtos;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * پیاده‌سازی حالت میدانی با JdbcTemplate و اکسل (POI):
 * بسته اعزام فقط داده لازم دستگاه‌های انتخاب‌شده را دارد و شناسه یکتا
 * می‌گیرد؛ فایل نتیجه میدانی اول پیش‌نمایش می‌شود (تطبیق کد دستگاه و
 * شناسه بسته، تعارض و خطای هر ردیف) و فقط پس از تأیید کاربر ثبت می‌شود.
 * ورود دوباره همان بسته و رویداد تکراری جلوگیری می‌شود و سابقه ورود
 * در field_imported_events می‌ماند. شیت پنهان _field_data داده دقیق
 * ماشین‌خوان را نگه می‌دارد و بقیه شیت‌ها برای خواندن انسان فارسی‌اند.
 */
@Service
public class FieldServiceImpl implements FieldService {

    static final int FORMAT_VERSION = 1;
    static final String DATA_SHEET = "_field_data";
    private static final int CHUNK = 20000;
    private static final Set<String> EQUIPMENT_STATUSES = Set.of(
            "ACTIVE", "IN_REPAIR", "STOPPED", "RESERVED", "MISSING",
            "UNABLE_TO_LOCATE", "SCRAPPED");
    private static final Map<String, String> TYPE_LABELS = Map.of(
            "FAILURE", "ثبت خرابی/درخواست تعمیر",
            "WORK_ORDER_DONE", "اتمام دستور کار",
            "PM_DONE", "سرویس دوره‌ای و چک‌لیست PM",
            "CALIBRATION", "کالیبراسیون",
            "TRANSFER", "جابه‌جایی/تحویل دستگاه",
            "STATUS", "وضعیت نهایی دستگاه",
            "NOTE", "یادداشت و عکس");

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Path storageRoot;

    public FieldServiceImpl(JdbcTemplate jdbc,
                            @Value("${app.attachments.storage-dir:./data/attachments}")
                            String storageDir) {
        this.jdbc = jdbc;
        this.storageRoot = Path.of(storageDir).toAbsolutePath().normalize();
    }

    // ================= صدور بسته میدانی =================

    @Override
    @Transactional
    public byte[] createPackage(FieldDtos.CreatePackageRequest request, Long userId) {
        if (request.equipmentIds() == null || request.equipmentIds().isEmpty()) {
            throw new IllegalArgumentException("حداقل یک دستگاه برای اعزام میدانی انتخاب کنید");
        }
        List<Long> ids = request.equipmentIds().stream().distinct().toList();
        String title = blank(request.title()) ? "اعزام میدانی تجهیزات" : request.title().trim();
        String origin = blank(request.originHospital()) ? "" : request.originHospital().trim();
        String packageCode = "FLD-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        List<Map<String, Object>> devices = loadDevices(ids);
        if (devices.size() != ids.size()) {
            throw new IllegalArgumentException("یکی از دستگاه‌های انتخاب‌شده پیدا نشد؛ فهرست را تازه کنید");
        }

        KeyHolder key = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO field_packages (package_code, title, origin_hospital, status,"
                            + " device_count, created_by) VALUES (?, ?, ?, 'EXPORTED', ?, ?)",
                    new String[]{"id"});
            ps.setString(1, packageCode);
            ps.setString(2, title);
            ps.setString(3, origin);
            ps.setInt(4, devices.size());
            if (userId == null) ps.setObject(5, null); else ps.setLong(5, userId);
            return ps;
        }, key);
        long packageId = key.getKey().longValue();
        for (Map<String, Object> d : devices) {
            jdbc.update("INSERT INTO field_package_items (package_id, equipment_id,"
                            + " equipment_code, status_at_export, location_at_export)"
                            + " VALUES (?, ?, ?, ?, ?)",
                    packageId, d.get("id"), d.get("code"), d.get("status"), d.get("location"));
        }

        ObjectNode payload = buildPackagePayload(packageCode, title, origin, userId, devices);
        return writePackageWorkbook(payload);
    }

    private List<Map<String, Object>> loadDevices(List<Long> ids) {
        String in = String.join(",", ids.stream().map(String::valueOf).toList());
        return jdbc.queryForList(
                "SELECT e.id, e.code, e.name, c.name AS category, m.name AS manufacturer,"
                        + " e.model, e.serial_no, e.udi, l.name AS location,"
                        + " u.full_name AS responsible, e.status, e.warranty_end,"
                        + " (SELECT MIN(p.next_due_date) FROM pm_plans p"
                        + "   WHERE p.equipment_id = e.id AND p.is_active = TRUE) AS pm_due,"
                        + " (SELECT MAX(cal.next_due_date) FROM calibrations cal"
                        + "   WHERE cal.equipment_id = e.id) AS calibration_due"
                        + " FROM equipment e"
                        + " JOIN equipment_categories c ON c.id = e.category_id"
                        + " LEFT JOIN manufacturers m ON m.id = e.manufacturer_id"
                        + " LEFT JOIN locations l ON l.id = e.location_id"
                        + " LEFT JOIN users u ON u.id = e.responsible_user_id"
                        + " WHERE e.id IN (" + in + ") ORDER BY e.code");
    }

    private ObjectNode buildPackagePayload(String packageCode, String title, String origin,
                                           Long userId, List<Map<String, Object>> devices) {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("kind", "FIELD_PACKAGE");
        payload.put("version", FORMAT_VERSION);
        payload.put("packageCode", packageCode);
        payload.put("title", title);
        payload.put("originHospital", origin);
        payload.put("createdAt", LocalDateTime.now().toString());
        payload.put("createdByName", userName(userId));

        ArrayNode deviceArr = payload.putArray("devices");
        List<Long> ids = new ArrayList<>();
        Map<Long, String> codeById = new HashMap<>();
        for (Map<String, Object> d : devices) {
            long id = ((Number) d.get("id")).longValue();
            ids.add(id);
            codeById.put(id, str(d.get("code")));
            ObjectNode n = deviceArr.addObject();
            n.put("code", str(d.get("code")));
            n.put("name", str(d.get("name")));
            n.put("category", str(d.get("category")));
            n.put("manufacturer", str(d.get("manufacturer")));
            n.put("model", str(d.get("model")));
            n.put("serialNo", str(d.get("serial_no")));
            n.put("udi", str(d.get("udi")));
            n.put("location", str(d.get("location")));
            n.put("responsible", str(d.get("responsible")));
            n.put("status", str(d.get("status")));
            n.put("warrantyEnd", dateStr(d.get("warranty_end")));
            n.put("pmDue", dateStr(d.get("pm_due")));
            n.put("calibrationDue", dateStr(d.get("calibration_due")));
            n.put("qrText", str(d.get("code")));
        }
        String in = String.join(",", ids.stream().map(String::valueOf).toList());

        ArrayNode woArr = payload.putArray("openWorkOrders");
        for (Map<String, Object> w : jdbc.queryForList(
                "SELECT w.wo_no, e.code AS equipment_code, w.type, w.priority, w.status,"
                        + " w.opened_at FROM work_orders w JOIN equipment e ON e.id = w.equipment_id"
                        + " WHERE w.equipment_id IN (" + in + ")"
                        + " AND w.status NOT IN ('DONE', 'CLOSED') ORDER BY w.opened_at")) {
            ObjectNode n = woArr.addObject();
            n.put("woNo", str(w.get("wo_no")));
            n.put("equipmentCode", str(w.get("equipment_code")));
            n.put("type", str(w.get("type")));
            n.put("priority", str(w.get("priority")));
            n.put("status", str(w.get("status")));
            n.put("openedAt", tsStr(w.get("opened_at")));
        }

        ArrayNode partArr = payload.putArray("parts");
        Map<String, ObjectNode> partByCode = new LinkedHashMap<>();
        for (Map<String, Object> p : jdbc.queryForList(
                "SELECT p.code, p.name, p.unit, p.current_stock, e.code AS equipment_code"
                        + " FROM part_equipment pe JOIN parts p ON p.id = pe.part_id"
                        + " JOIN equipment e ON e.id = pe.equipment_id"
                        + " WHERE pe.equipment_id IN (" + in + ") ORDER BY p.code")) {
            ObjectNode n = partByCode.computeIfAbsent(str(p.get("code")), code -> {
                ObjectNode node = partArr.addObject();
                node.put("code", code);
                node.put("name", str(p.get("name")));
                node.put("unit", str(p.get("unit")));
                node.put("stock", p.get("current_stock") == null ? 0
                        : ((Number) p.get("current_stock")).intValue());
                node.putArray("equipmentCodes");
                return node;
            });
            ((ArrayNode) n.get("equipmentCodes")).add(str(p.get("equipment_code")));
        }

        ArrayNode checklistArr = payload.putArray("checklists");
        for (Map<String, Object> d : devices) {
            long equipmentId = ((Number) d.get("id")).longValue();
            List<Map<String, Object>> templates = jdbc.queryForList(
                    "SELECT t.id, t.name FROM pm_checklist_templates t"
                            + " JOIN equipment e ON e.id = ?"
                            + " WHERE t.is_active = TRUE AND (t.category_id = e.category_id"
                            + "   OR (t.model IS NOT NULL AND t.model = e.model))"
                            + " ORDER BY t.id", equipmentId);
            for (Map<String, Object> t : templates) {
                ObjectNode n = checklistArr.addObject();
                n.put("equipmentCode", codeById.get(equipmentId));
                n.put("templateId", ((Number) t.get("id")).longValue());
                n.put("templateName", str(t.get("name")));
                ArrayNode steps = n.putArray("steps");
                for (Map<String, Object> s : jdbc.queryForList(
                        "SELECT id, sort_order, title, result_type, unit, min_value, max_value,"
                                + " photo_required FROM pm_checklist_template_steps"
                                + " WHERE template_id = ? ORDER BY sort_order",
                        ((Number) t.get("id")).longValue())) {
                    ObjectNode sn = steps.addObject();
                    sn.put("stepId", ((Number) s.get("id")).longValue());
                    sn.put("order", ((Number) s.get("sort_order")).intValue());
                    sn.put("title", str(s.get("title")));
                    sn.put("resultType", str(s.get("result_type")));
                    sn.put("unit", str(s.get("unit")));
                    sn.put("min", s.get("min_value") == null ? "" : s.get("min_value").toString());
                    sn.put("max", s.get("max_value") == null ? "" : s.get("max_value").toString());
                    sn.put("photoRequired", Boolean.TRUE.equals(s.get("photo_required")));
                }
            }
        }

        ArrayNode historyArr = payload.putArray("history");
        for (Map<String, Object> h : jdbc.queryForList(
                "SELECT e.code AS equipment_code, w.opened_at AS at, 'دستور کار' AS kind,"
                        + " w.wo_no || ' - ' || w.type || ' - ' || w.status AS summary"
                        + " FROM work_orders w JOIN equipment e ON e.id = w.equipment_id"
                        + " WHERE w.equipment_id IN (" + in + ")"
                        + " UNION ALL"
                        + " SELECT e.code, r.created_at, 'درخواست تعمیر',"
                        + " r.request_no || ' - ' || COALESCE(r.description, '')"
                        + " FROM repair_requests r JOIN equipment e ON e.id = r.equipment_id"
                        + " WHERE r.equipment_id IN (" + in + ")"
                        + " ORDER BY at DESC")) {
            ObjectNode n = historyArr.addObject();
            n.put("equipmentCode", str(h.get("equipment_code")));
            n.put("at", tsStr(h.get("at")));
            n.put("kind", str(h.get("kind")));
            n.put("summary", str(h.get("summary")));
        }
        return payload;
    }

    private byte[] writePackageWorkbook(ObjectNode payload) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle head = headerStyle(wb);
            Sheet info = sheet(wb, "مشخصات بسته");
            row(info, head, "شناسه بسته", payload.path("packageCode").asText());
            row(info, head, "عنوان اعزام", payload.path("title").asText());
            row(info, head, "بیمارستان مبدأ", payload.path("originHospital").asText());
            row(info, head, "تاریخ صدور", payload.path("createdAt").asText());
            row(info, head, "صادرکننده", payload.path("createdByName").asText());
            row(info, head, "نسخه قالب", String.valueOf(FORMAT_VERSION));
            row(info, head, "تعداد دستگاه", String.valueOf(payload.path("devices").size()));
            info.setColumnWidth(0, 28 * 256);
            info.setColumnWidth(1, 60 * 256);

            Sheet devices = sheet(wb, "دستگاه‌ها");
            header(devices, head, "کد دستگاه", "نام", "دسته", "سازنده", "مدل", "شماره سریال",
                    "UDI", "محل استقرار", "مسئول", "وضعیت", "پایان گارانتی", "سررسید PM",
                    "سررسید کالیبراسیون", "متن QR");
            for (JsonNode d : payload.path("devices")) {
                row(devices, null, d.path("code").asText(), d.path("name").asText(),
                        d.path("category").asText(), d.path("manufacturer").asText(),
                        d.path("model").asText(), d.path("serialNo").asText(),
                        d.path("udi").asText(), d.path("location").asText(),
                        d.path("responsible").asText(), d.path("status").asText(),
                        d.path("warrantyEnd").asText(), d.path("pmDue").asText(),
                        d.path("calibrationDue").asText(), d.path("qrText").asText());
            }
            widths(devices, 16, 30, 18, 18, 18, 20, 18, 24, 18, 14, 16, 16, 18, 16);

            Sheet wos = sheet(wb, "دستور کارهای باز");
            header(wos, head, "شماره دستور کار", "کد دستگاه", "نوع", "اولویت", "وضعیت", "تاریخ بازشدن");
            for (JsonNode w : payload.path("openWorkOrders")) {
                row(wos, null, w.path("woNo").asText(), w.path("equipmentCode").asText(),
                        w.path("type").asText(), w.path("priority").asText(),
                        w.path("status").asText(), w.path("openedAt").asText());
            }
            widths(wos, 20, 16, 16, 14, 16, 22);

            Sheet parts = sheet(wb, "قطعات مرتبط");
            header(parts, head, "کد قطعه", "نام قطعه", "واحد", "موجودی هنگام صدور", "دستگاه‌های مرتبط");
            for (JsonNode p : payload.path("parts")) {
                List<String> codes = new ArrayList<>();
                p.path("equipmentCodes").forEach(c -> codes.add(c.asText()));
                row(parts, null, p.path("code").asText(), p.path("name").asText(),
                        p.path("unit").asText(), p.path("stock").asText(),
                        String.join("، ", codes));
            }
            widths(parts, 18, 34, 12, 20, 40);

            Sheet checklists = sheet(wb, "چک‌لیست PM");
            header(checklists, head, "کد دستگاه", "قالب چک‌لیست", "مرحله", "نوع نتیجه",
                    "واحد", "حداقل", "حداکثر", "عکس لازم");
            for (JsonNode c : payload.path("checklists")) {
                for (JsonNode s : c.path("steps")) {
                    row(checklists, null, c.path("equipmentCode").asText(),
                            c.path("templateName").asText(), s.path("title").asText(),
                            s.path("resultType").asText(), s.path("unit").asText(),
                            s.path("min").asText(), s.path("max").asText(),
                            s.path("photoRequired").asBoolean() ? "بله" : "نه");
                }
            }
            widths(checklists, 16, 30, 44, 16, 12, 12, 12, 12);

            Sheet history = sheet(wb, "سابقه اخیر");
            header(history, head, "کد دستگاه", "تاریخ", "نوع رویداد", "شرح");
            int count = 0;
            for (JsonNode h : payload.path("history")) {
                if (++count > 200) break;
                row(history, null, h.path("equipmentCode").asText(), h.path("at").asText(),
                        h.path("kind").asText(), h.path("summary").asText());
            }
            widths(history, 16, 22, 18, 70);

            Sheet guide = sheet(wb, "راهنما");
            row(guide, head, "قدم ۱ ـ آماده‌سازی", "این فایل بسته میدانی است؛ روی تبلت/پی‌سی در حالت میدانی نگهدار سلامت یا برنامه exe میدانی واردش کنید.");
            row(guide, head, "قدم ۲ ـ کار آفلاین", "بدون شبکه پرونده دستگاه، خرابی، دستور کار، PM، کالیبراسیون، جابه‌جایی، وضعیت نهایی و عکس/یادداشت ثبت می‌شود.");
            row(guide, head, "قدم ۳ ـ برگشت", "در پایان از حالت میدانی اکسل «نتیجه عملیات میدانی» بگیرید و در برنامه اصلی بیمارستان اول پیش‌نمایش و بعد ثبت نهایی کنید.");
            row(guide, head, "هشدار", "شیت _field_data را حذف یا ویرایش نکنید؛ داده دقیق بسته در آن است.");
            guide.setColumnWidth(0, 28 * 256);
            guide.setColumnWidth(1, 110 * 256);

            writeDataSheet(wb, payload);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("ساخت فایل اکسل بسته میدانی ناموفق بود", e);
        }
    }

    @Override
    public List<FieldDtos.PackageSummary> listPackages() {
        return jdbc.query(
                "SELECT package_code, title, origin_hospital, status, device_count,"
                        + " created_at, returned_at FROM field_packages ORDER BY id DESC",
                (rs, i) -> new FieldDtos.PackageSummary(
                        rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getInt(5), tsStr(rs.getTimestamp(6)), tsStr(rs.getTimestamp(7))));
    }

    // ================= برگشت: پیش‌نمایش و ثبت =================

    private record Analyzed(JsonNode payload, Map<String, Object> pkg,
                            List<FieldDtos.PreviewRow> rows, List<JsonNode> events) {
    }

    @Override
    public FieldDtos.ReturnPreview previewReturn(MultipartFile file) {
        Analyzed a = analyze(file);
        int ok = 0, conflict = 0, error = 0;
        for (FieldDtos.PreviewRow r : a.rows()) {
            switch (r.status()) {
                case "OK" -> ok++;
                case "CONFLICT" -> conflict++;
                default -> error++;
            }
        }
        boolean found = a.pkg() != null;
        return new FieldDtos.ReturnPreview(
                a.payload().path("packageCode").asText(""),
                found ? str(a.pkg().get("title")) : "",
                found ? str(a.pkg().get("origin_hospital")) : "",
                found,
                found && "RETURNED".equals(str(a.pkg().get("status"))),
                a.rows(), ok, conflict, error);
    }

    @Override
    @Transactional
    public FieldDtos.ReturnCommitResult commitReturn(MultipartFile file, Long userId) {
        Analyzed a = analyze(file);
        String packageCode = a.payload().path("packageCode").asText("");
        if (a.pkg() == null) {
            throw new IllegalArgumentException(
                    "بسته‌ای با شناسه «" + packageCode + "» در برنامه اصلی پیدا نشد؛"
                            + " اکسل نتیجه باید از همان بسته صادرشده ساخته شده باشد");
        }
        if ("RETURNED".equals(str(a.pkg().get("status")))) {
            throw new ConflictException(
                    "نتیجه بسته «" + packageCode + "» قبلاً وارد شده است و ورود دوباره آن مجاز نیست");
        }
        long packageId = ((Number) a.pkg().get("id")).longValue();
        int applied = 0;
        int skipped = 0;
        List<String> messages = new ArrayList<>();
        for (int i = 0; i < a.events().size(); i++) {
            JsonNode event = a.events().get(i);
            FieldDtos.PreviewRow row = a.rows().get(i);
            if ("ERROR".equals(row.status())) {
                skipped++;
                messages.add("ردیف " + row.row() + " ثبت نشد: " + String.join("؛ ", row.messages()));
                continue;
            }
            String ref = applyEvent(event, packageCode, userId);
            jdbc.update("INSERT INTO field_imported_events (event_uid, package_code,"
                            + " equipment_code, event_type, summary, result_ref, imported_by)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                    event.path("uid").asText(), packageCode,
                    event.path("equipmentCode").asText(), event.path("type").asText(),
                    eventSummary(event), ref, userId);
            applied++;
            messages.add("ردیف " + row.row() + " ثبت شد" + (ref.isEmpty() ? "" : ": " + ref));
        }
        jdbc.update("UPDATE field_packages SET status = 'RETURNED', returned_at = CURRENT_TIMESTAMP,"
                + " returned_by = ? WHERE id = ?", userId, packageId);
        jdbc.update("INSERT INTO field_return_imports (package_id, package_code, operator_name,"
                        + " applied_count, skipped_count, imported_by) VALUES (?, ?, ?, ?, ?, ?)",
                packageId, packageCode, a.payload().path("operatorName").asText(""),
                applied, skipped, userId);
        return new FieldDtos.ReturnCommitResult(packageCode, applied, skipped, messages);
    }

    private Analyzed analyze(MultipartFile file) {
        JsonNode payload = readPayload(file);
        if (!"FIELD_RESULT".equals(payload.path("kind").asText())) {
            throw new IllegalArgumentException(
                    "این فایل اکسل «نتیجه عملیات میدانی» نیست؛ فایل خروجی حالت میدانی را انتخاب کنید");
        }
        String packageCode = payload.path("packageCode").asText("");
        List<Map<String, Object>> pkgs = jdbc.queryForList(
                "SELECT id, package_code, title, origin_hospital, status FROM field_packages"
                        + " WHERE package_code = ?", packageCode);
        Map<String, Object> pkg = pkgs.isEmpty() ? null : pkgs.get(0);
        Set<String> packageCodes = new HashSet<>();
        Map<String, String> exportStatus = new HashMap<>();
        if (pkg != null) {
            for (Map<String, Object> item : jdbc.queryForList(
                    "SELECT equipment_code, status_at_export FROM field_package_items"
                            + " WHERE package_id = ?", ((Number) pkg.get("id")).longValue())) {
                packageCodes.add(str(item.get("equipment_code")));
                exportStatus.put(str(item.get("equipment_code")), str(item.get("status_at_export")));
            }
        }
        List<JsonNode> events = new ArrayList<>();
        payload.path("events").forEach(events::add);
        List<FieldDtos.PreviewRow> rows = new ArrayList<>();
        Set<String> seenUids = new HashSet<>();
        for (int i = 0; i < events.size(); i++) {
            JsonNode e = events.get(i);
            List<String> errors = new ArrayList<>();
            List<String> conflicts = new ArrayList<>();
            String type = e.path("type").asText("");
            String code = e.path("equipmentCode").asText("");
            String uid = e.path("uid").asText("");
            if (pkg == null) {
                errors.add("شناسه بسته در برنامه اصلی پیدا نشد");
            } else if (!packageCodes.contains(code)) {
                errors.add("دستگاه «" + code + "» جزو دستگاه‌های این بسته نیست");
            }
            if (!TYPE_LABELS.containsKey(type)) {
                errors.add("نوع رویداد نامعتبر است");
            }
            if (uid.isBlank() || !seenUids.add(uid)) {
                errors.add("شناسه رویداد خالی یا تکراری است");
            } else if (exists("SELECT COUNT(*) FROM field_imported_events WHERE event_uid = ?", uid)) {
                errors.add("این رویداد قبلاً وارد شده است");
            }
            if (pkg != null && "RETURNED".equals(str(pkg.get("status")))) {
                errors.add("نتیجه این بسته قبلاً وارد شده و ورود دوباره مجاز نیست");
            }
            if (errors.isEmpty()) {
                checkEvent(e, type, code, exportStatus, errors, conflicts);
            }
            String status = !errors.isEmpty() ? "ERROR" : !conflicts.isEmpty() ? "CONFLICT" : "OK";
            List<String> messages = new ArrayList<>(errors);
            messages.addAll(conflicts);
            rows.add(new FieldDtos.PreviewRow(i + 1, uid, type,
                    TYPE_LABELS.getOrDefault(type, type), code, eventSummary(e), status, messages));
        }
        return new Analyzed(payload, pkg, rows, events);
    }

    private void checkEvent(JsonNode e, String type, String code,
                            Map<String, String> exportStatus,
                            List<String> errors, List<String> conflicts) {
        List<Map<String, Object>> eq = jdbc.queryForList(
                "SELECT id, status, location_id FROM equipment WHERE code = ?", code);
        if (eq.isEmpty()) {
            errors.add("دستگاه «" + code + "» در دیتابیس اصلی پیدا نشد");
            return;
        }
        String currentStatus = str(eq.get(0).get("status"));
        switch (type) {
            case "FAILURE" -> {
                if (e.path("description").asText("").isBlank()) {
                    errors.add("شرح خرابی خالی است");
                }
            }
            case "WORK_ORDER_DONE" -> {
                String woNo = e.path("woNo").asText("");
                if (!woNo.isBlank() && !woNo.startsWith("FIELD-")) {
                    List<Map<String, Object>> wo = jdbc.queryForList(
                            "SELECT status, equipment_id FROM work_orders WHERE wo_no = ?", woNo);
                    if (wo.isEmpty()) {
                        errors.add("دستور کار «" + woNo + "» در برنامه اصلی پیدا نشد");
                    } else if (!wo.get(0).get("equipment_id").equals(eq.get(0).get("id"))) {
                        errors.add("دستور کار «" + woNo + "» مربوط به دستگاه دیگری است");
                    } else if (Set.of("DONE", "CLOSED").contains(str(wo.get(0).get("status")))) {
                        conflicts.add("دستور کار «" + woNo + "» در برنامه اصلی قبلاً تمام‌شده است؛"
                                + " با تأیید شما نتیجه میدانی روی آن ثبت می‌شود");
                    }
                }
                for (JsonNode p : e.path("parts")) {
                    List<Map<String, Object>> part = jdbc.queryForList(
                            "SELECT current_stock FROM parts WHERE code = ?",
                            p.path("partCode").asText(""));
                    if (part.isEmpty()) {
                        errors.add("قطعه «" + p.path("partCode").asText("") + "» در انبار اصلی پیدا نشد");
                    } else if (((Number) part.get(0).get("current_stock")).intValue()
                            < p.path("qty").asInt(0)) {
                        conflicts.add("موجودی قطعه «" + p.path("partCode").asText("")
                                + "» در انبار اصلی کمتر از مصرف میدانی است؛ مصرف ثبت می‌شود"
                                + " ولی موجودی منفی نمی‌شود و باید انبار اصلاح شود");
                    }
                }
            }
            case "STATUS" -> {
                String finalStatus = e.path("finalStatus").asText("");
                if (!EQUIPMENT_STATUSES.contains(finalStatus)) {
                    errors.add("وضعیت نهایی دستگاه نامعتبر است");
                } else if (!currentStatus.equals(exportStatus.getOrDefault(code, currentStatus))
                        && !currentStatus.equals(finalStatus)) {
                    conflicts.add("وضعیت دستگاه در برنامه اصلی از زمان صدور بسته عوض شده"
                            + " (اکنون " + currentStatus + ")؛ با تأیید شما وضعیت میدانی ثبت می‌شود");
                }
            }
            case "TRANSFER" -> {
                if (e.path("toLocation").asText("").isBlank()) {
                    errors.add("محل تحویل/جابه‌جایی خالی است");
                }
            }
            case "CALIBRATION" -> {
                if (!Set.of("GREEN", "YELLOW", "RED").contains(e.path("calibrationResult").asText(""))) {
                    errors.add("نتیجه کالیبراسیون نامعتبر است");
                }
            }
            default -> {
                // PM_DONE و NOTE بررسی اضافه ندارند.
            }
        }
    }

    private String applyEvent(JsonNode e, String packageCode, Long userId) {
        String type = e.path("type").asText("");
        String code = e.path("equipmentCode").asText("");
        long equipmentId = jdbc.queryForObject(
                "SELECT id FROM equipment WHERE code = ?", Long.class, code);
        Timestamp at = parseTs(e.path("at").asText(""));
        String prefix = "[میدانی " + packageCode + "] ";
        return switch (type) {
            case "FAILURE" -> {
                String requestNo = uniqueNo("repair_requests", "request_no", "REQ-FLD-");
                String severity = Set.of("FULL_STOP", "DEGRADED", "TOLERABLE")
                        .contains(e.path("severity").asText("")) ? e.path("severity").asText() : "TOLERABLE";
                jdbc.update("INSERT INTO repair_requests (request_no, equipment_id, requester_id,"
                                + " severity, description, status, created_at)"
                                + " VALUES (?, ?, ?, ?, ?, 'NEW', ?)",
                        requestNo, equipmentId, userId, severity,
                        prefix + e.path("description").asText(""), at);
                if ("FULL_STOP".equals(severity)) {
                    setEquipmentStatus(equipmentId, "STOPPED", userId,
                            prefix + "توقف کامل در بیمارستان صحرایی");
                } else {
                    setEquipmentStatus(equipmentId, "IN_REPAIR", userId,
                            prefix + "خرابی میدانی ثبت شد");
                }
                yield "درخواست تعمیر " + requestNo;
            }
            case "WORK_ORDER_DONE" -> applyWorkOrderDone(e, equipmentId, userId, at, prefix);
            case "PM_DONE" -> applyPmDone(e, equipmentId, userId, at, prefix);
            case "CALIBRATION" -> {
                jdbc.update("INSERT INTO calibrations (equipment_id, performed_at, next_due_date,"
                                + " result, measured_value) VALUES (?, ?, ?, ?, ?)",
                        equipmentId, at, parseDate(e.path("nextCalibrationDue").asText("")),
                        e.path("calibrationResult").asText("GREEN"),
                        prefix + e.path("measuredValue").asText(""));
                yield "کالیبراسیون دستگاه " + code;
            }
            case "TRANSFER" -> {
                String toName = e.path("toLocation").asText("").trim();
                Long toId = findOrCreateLocation(toName);
                List<Long> from = jdbc.queryForList(
                        "SELECT location_id FROM equipment WHERE id = ?", Long.class, equipmentId);
                jdbc.update("INSERT INTO equipment_transfers (equipment_id, from_location_id,"
                                + " to_location_id, reason, reason_note, receiver_name,"
                                + " transferred_at, created_by)"
                                + " VALUES (?, ?, ?, 'RELOCATION', ?, ?, ?, ?)",
                        equipmentId, from.isEmpty() ? null : from.get(0), toId,
                        prefix + e.path("note").asText(""),
                        e.path("receiverName").asText(""), at, userId);
                jdbc.update("UPDATE equipment SET location_id = ? WHERE id = ?", toId, equipmentId);
                yield "جابه‌جایی به «" + toName + "»";
            }
            case "STATUS" -> {
                setEquipmentStatus(equipmentId, e.path("finalStatus").asText("ACTIVE"), userId,
                        prefix + e.path("note").asText("وضعیت نهایی میدانی"));
                yield "وضعیت دستگاه " + code + " = " + e.path("finalStatus").asText("");
            }
            case "NOTE" -> {
                String photo = e.path("photoDataUrl").asText("");
                if (!photo.isBlank()) {
                    saveFieldPhoto(e, equipmentId, userId, packageCode);
                    yield "یادداشت و عکس دستگاه " + code;
                }
                yield "یادداشت دستگاه " + code;
            }
            default -> "";
        };
    }

    private String applyWorkOrderDone(JsonNode e, long equipmentId, Long userId,
                                      Timestamp at, String prefix) {
        String woNo = e.path("woNo").asText("");
        long workOrderId;
        String notes = prefix + e.path("resultNotes").asText("");
        if (!woNo.isBlank() && !woNo.startsWith("FIELD-")
                && exists("SELECT COUNT(*) FROM work_orders WHERE wo_no = ?", woNo)) {
            workOrderId = jdbc.queryForObject(
                    "SELECT id FROM work_orders WHERE wo_no = ?", Long.class, woNo);
            jdbc.update("UPDATE work_orders SET status = 'DONE', completed_at = ?, closed_at = ?,"
                            + " labor_hours = ?, downtime_hours = ?, completion_notes = ? WHERE id = ?",
                    at, at, numOrNull(e, "laborHours"), numOrNull(e, "downtimeHours"),
                    notes, workOrderId);
        } else {
            woNo = uniqueNo("work_orders", "wo_no", "WO-FLD-");
            KeyHolder key = new GeneratedKeyHolder();
            String newWoNo = woNo;
            jdbc.update(con -> {
                var ps = con.prepareStatement(
                        "INSERT INTO work_orders (wo_no, equipment_id, type, assigned_to, status,"
                                + " downtime_hours, labor_hours, opened_at, closed_at, completed_at,"
                                + " completion_notes) VALUES (?, ?, 'REPAIR', ?, 'DONE', ?, ?, ?, ?, ?, ?)",
                        new String[]{"id"});
                ps.setString(1, newWoNo);
                ps.setLong(2, equipmentId);
                if (userId == null) ps.setObject(3, null); else ps.setLong(3, userId);
                setNum(ps, 4, e, "downtimeHours");
                setNum(ps, 5, e, "laborHours");
                ps.setTimestamp(6, at);
                ps.setTimestamp(7, at);
                ps.setTimestamp(8, at);
                ps.setString(9, notes);
                return ps;
            }, key);
            workOrderId = key.getKey().longValue();
        }
        for (JsonNode p : e.path("parts")) {
            List<Map<String, Object>> part = jdbc.queryForList(
                    "SELECT id, current_stock FROM parts WHERE code = ?",
                    p.path("partCode").asText(""));
            if (part.isEmpty()) continue;
            long partId = ((Number) part.get(0).get("id")).longValue();
            int qty = Math.max(1, p.path("qty").asInt(1));
            jdbc.update("INSERT INTO work_order_parts (work_order_id, part_id, qty)"
                    + " VALUES (?, ?, ?)", workOrderId, partId, qty);
            int stock = ((Number) part.get(0).get("current_stock")).intValue();
            int consumed = Math.min(stock, qty);
            if (consumed > 0) {
                jdbc.update("UPDATE parts SET current_stock = current_stock - ? WHERE id = ?",
                        consumed, partId);
            }
            jdbc.update("INSERT INTO inventory_transactions (part_id, work_order_id, type, qty,"
                            + " created_by, created_at) VALUES (?, ?, 'CONSUME', ?, ?, ?)",
                    partId, workOrderId, qty, userId, at);
        }
        setEquipmentStatus(equipmentId, "ACTIVE", userId, prefix + "دستور کار میدانی تمام شد");
        return "دستور کار " + woNo;
    }

    private String applyPmDone(JsonNode e, long equipmentId, Long userId,
                               Timestamp at, String prefix) {
        long templateId = e.path("templateId").asLong(0);
        boolean templateExists = templateId > 0 && exists(
                "SELECT COUNT(*) FROM pm_checklist_templates WHERE id = ?", templateId);
        String ref;
        if (templateExists) {
            KeyHolder key = new GeneratedKeyHolder();
            jdbc.update(con -> {
                var ps = con.prepareStatement(
                        "INSERT INTO pm_checklist_executions (template_id, equipment_id, status,"
                                + " performed_by, started_at, completed_at, notes)"
                                + " VALUES (?, ?, 'COMPLETED', ?, ?, ?, ?)",
                        new String[]{"id"});
                ps.setLong(1, templateId);
                ps.setLong(2, equipmentId);
                if (userId == null) ps.setObject(3, null); else ps.setLong(3, userId);
                ps.setTimestamp(4, at);
                ps.setTimestamp(5, at);
                ps.setString(6, prefix + e.path("resultNotes").asText(""));
                return ps;
            }, key);
            long executionId = key.getKey().longValue();
            int order = 1;
            for (JsonNode r : e.path("checklistResults")) {
                long stepId = r.path("stepId").asLong(0);
                boolean stepExists = stepId > 0 && exists(
                        "SELECT COUNT(*) FROM pm_checklist_template_steps WHERE id = ?", stepId);
                jdbc.update("INSERT INTO pm_checklist_step_results (execution_id, template_step_id,"
                                + " sort_order, title, result_type, outcome, text_value, recorded_at)"
                                + " VALUES (?, ?, ?, ?, 'PASS_FAIL', ?, ?, ?)",
                        executionId, stepExists ? stepId : null, order++,
                        r.path("title").asText("مرحله"),
                        "FAIL".equals(r.path("result").asText("")) ? "FAILED" : "PASSED",
                        r.path("value").asText(""), at);
            }
            ref = "چک‌لیست PM شماره " + executionId;
        } else {
            String woNo = uniqueNo("work_orders", "wo_no", "WO-FLD-PM-");
            jdbc.update("INSERT INTO work_orders (wo_no, equipment_id, type, assigned_to, status,"
                            + " opened_at, closed_at, completed_at, completion_notes)"
                            + " VALUES (?, ?, 'PM', ?, 'DONE', ?, ?, ?, ?)",
                    woNo, equipmentId, userId, at, at, at,
                    prefix + "سرویس دوره‌ای میدانی: " + e.path("resultNotes").asText(""));
            ref = "دستور کار PM " + woNo;
        }
        Date nextDue = parseDate(e.path("nextPmDue").asText(""));
        if (nextDue != null) {
            jdbc.update("UPDATE pm_plans SET next_due_date = ?"
                    + " WHERE equipment_id = ? AND is_active = TRUE", nextDue, equipmentId);
        }
        return ref;
    }

    private void setEquipmentStatus(long equipmentId, String status, Long userId, String note) {
        jdbc.update("UPDATE equipment SET status = ? WHERE id = ?", status, equipmentId);
        jdbc.update("INSERT INTO equipment_status_history (equipment_id, status, changed_by, note)"
                + " VALUES (?, ?, ?, ?)", equipmentId, status, userId, note);
    }

    private Long findOrCreateLocation(String name) {
        List<Long> found = jdbc.queryForList(
                "SELECT id FROM locations WHERE name = ?", Long.class, name);
        if (!found.isEmpty()) return found.get(0);
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO locations (name, type) VALUES (?, 'ROOM')", new String[]{"id"});
            ps.setString(1, name);
            return ps;
        }, key);
        return key.getKey().longValue();
    }

    private void saveFieldPhoto(JsonNode e, long equipmentId, Long userId, String packageCode) {
        try {
            String dataUrl = e.path("photoDataUrl").asText("");
            int comma = dataUrl.indexOf(',');
            if (comma < 0) return;
            byte[] bytes = Base64.getDecoder().decode(dataUrl.substring(comma + 1));
            Path dir = storageRoot.resolve("field").resolve(packageCode);
            Files.createDirectories(dir);
            String fileName = e.path("uid").asText("photo") + ".jpg";
            Path target = dir.resolve(fileName).normalize();
            if (!target.startsWith(storageRoot)) return;
            Files.write(target, bytes);
            String stored = storageRoot.relativize(target).toString().replace('\\', '/');
            jdbc.update("INSERT INTO attachments (owner_type, owner_id, doc_type, description,"
                            + " original_name, stored_path, content_type, size_bytes, uploaded_by,"
                            + " uploaded_at) VALUES ('EQUIPMENT', ?, 'EQUIPMENT_PHOTO', ?, ?, ?,"
                            + " 'image/jpeg', ?, ?, CURRENT_TIMESTAMP)",
                    equipmentId, "[میدانی " + packageCode + "] " + e.path("note").asText(""),
                    e.path("photoName").asText(fileName), stored, bytes.length, userId);
        } catch (IOException | IllegalArgumentException ex) {
            throw new IllegalStateException("ذخیره عکس میدانی ناموفق بود", ex);
        }
    }

    // ================= خواندن اکسل نتیجه =================

    private JsonNode readPayload(MultipartFile file) {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(file.getBytes()))) {
            Sheet sheet = wb.getSheet(DATA_SHEET);
            if (sheet == null) {
                throw new IllegalArgumentException(
                        "این فایل داده میدانی ندارد؛ اکسل خروجی حالت میدانی نگهدار سلامت را انتخاب کنید");
            }
            StringBuilder json = new StringBuilder();
            for (Row row : sheet) {
                Cell cell = row.getCell(0);
                if (cell != null) json.append(cell.getStringCellValue());
            }
            return mapper.readTree(json.toString());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("خواندن فایل اکسل نتیجه میدانی ناموفق بود؛ فایل را بررسی کنید");
        }
    }

    private void writeDataSheet(Workbook wb, ObjectNode payload) throws IOException {
        String json = mapper.writeValueAsString(payload);
        Sheet sheet = wb.createSheet(DATA_SHEET);
        sheet.setRightToLeft(false);
        for (int i = 0, r = 0; i < json.length(); i += CHUNK, r++) {
            sheet.createRow(r).createCell(0)
                    .setCellValue(json.substring(i, Math.min(json.length(), i + CHUNK)));
        }
        wb.setSheetHidden(wb.getSheetIndex(sheet), true);
    }

    // ================= ابزارها =================

    private String eventSummary(JsonNode e) {
        String summary = e.path("summary").asText("");
        if (!summary.isBlank()) return summary;
        return TYPE_LABELS.getOrDefault(e.path("type").asText(""), e.path("type").asText(""))
                + " ـ " + e.path("equipmentCode").asText("");
    }

    private boolean exists(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n != null && n > 0;
    }

    private String uniqueNo(String table, String column, String prefix) {
        for (int i = 0; i < 50; i++) {
            String no = prefix + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            if (!exists("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", no)) {
                return no;
            }
        }
        throw new IllegalStateException("ساخت شماره یکتا ناموفق بود");
    }

    private String userName(Long userId) {
        if (userId == null) return "";
        List<String> names = jdbc.queryForList(
                "SELECT full_name FROM users WHERE id = ?", String.class, userId);
        return names.isEmpty() ? "" : names.get(0);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String str(Object v) {
        return v == null ? "" : v.toString();
    }

    private static String dateStr(Object v) {
        if (v == null) return "";
        if (v instanceof Date d) return d.toLocalDate().toString();
        if (v instanceof LocalDate d) return d.toString();
        return v.toString();
    }

    private static String tsStr(Object v) {
        if (v == null) return "";
        if (v instanceof Timestamp t) return t.toLocalDateTime().toString();
        return v.toString();
    }

    private static Timestamp parseTs(String s) {
        try {
            return Timestamp.valueOf(LocalDateTime.parse(s));
        } catch (Exception e) {
            return Timestamp.valueOf(LocalDateTime.now());
        }
    }

    private static Date parseDate(String s) {
        try {
            return s == null || s.isBlank() ? null : Date.valueOf(LocalDate.parse(s.substring(0, 10)));
        } catch (Exception e) {
            return null;
        }
    }

    private static Double numOrNull(JsonNode e, String field) {
        JsonNode n = e.path(field);
        return n.isNumber() ? n.asDouble() : null;
    }

    private static void setNum(java.sql.PreparedStatement ps, int idx, JsonNode e, String field)
            throws java.sql.SQLException {
        Double v = numOrNull(e, field);
        if (v == null) ps.setObject(idx, null); else ps.setDouble(idx, v);
    }

    private Sheet sheet(Workbook wb, String name) {
        Sheet s = wb.createSheet(name);
        s.setRightToLeft(true);
        return s;
    }

    private CellStyle headerStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private void header(Sheet sheet, CellStyle style, String... titles) {
        Row row = sheet.createRow(0);
        for (int i = 0; i < titles.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(titles[i]);
            cell.setCellStyle(style);
        }
        sheet.createFreezePane(0, 1);
    }

    private void row(Sheet sheet, CellStyle firstCellStyle, String... values) {
        Row row = sheet.createRow(sheet.getLastRowNum() + 1);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(values[i] == null ? "" : values[i]);
            if (i == 0 && firstCellStyle != null) cell.setCellStyle(firstCellStyle);
        }
    }

    private void widths(Sheet sheet, int... widths) {
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }
}
