package ir.negahdar.salamat.modules.equipment.service;

import ir.negahdar.salamat.modules.equipment.model.EquipmentCategory;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.Location;
import ir.negahdar.salamat.modules.equipment.model.Manufacturer;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentCategoryRepository;
import ir.negahdar.salamat.modules.equipment.repository.EquipmentRepository;
import ir.negahdar.salamat.modules.equipment.repository.LocationRepository;
import ir.negahdar.salamat.modules.equipment.repository.ManufacturerRepository;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;
import ir.negahdar.salamat.modules.equipment.web.EquipmentImportDtos;
import ir.negahdar.salamat.modules.identity.service.UserService;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationConstraint;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * پیاده‌سازی ایمپورت دسته‌ای دستگاه‌ها.
 *
 * <p>فایل xlsx یا csv با سرستون فارسی (یا انگلیسی) خوانده می‌شود؛ ستون‌های
 * «نام دستگاه» و «دسته‌بندی» الزامی‌اند و بقیه اختیاری. دسته، سازنده، مکان و
 * مسئول با نام در سامانه پیدا می‌شوند (مکان با مسیر کامل هم پذیرفته می‌شود،
 * مثل «طبقه ۲ / ICU»). تاریخ شمسی (۱۴۰۳/۰۱/۱۵) و میلادی (2024-04-03) و
 * سلول تاریخی اکسل هر سه پذیرفته می‌شوند. کد خالی یعنی کد خودکار، دقیقاً
 * مثل فرم ثبت دستگاه؛ ثبت نهایی هم از EquipmentService.create می‌گذرد تا
 * ایمپورت و فرم همیشه یک قاعده داشته باشند.</p>
 */
@Service
public class EquipmentImportServiceImpl implements EquipmentImportService {

    private static final int MAX_ROWS = 2000;
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]*$");

    /** ستون‌های فایل ایمپورت: کلید، سرستون فارسی قالب و نام‌های پذیرفته‌شده سرستون */
    private enum Field {
        CODE("code", "کد دستگاه", "کد", "code"),
        NAME("name", "نام دستگاه", "نام", "name"),
        CATEGORY("category", "دسته‌بندی", "دسته", "category"),
        MANUFACTURER("manufacturer", "سازنده", "manufacturer"),
        MODEL("model", "مدل", "model"),
        SERIAL("serialNo", "شماره سریال", "سریال", "serial", "serialno", "serial number"),
        UDI("udi", "UDI", "شناسه یکتا", "udi"),
        LOCATION("location", "محل استقرار", "مکان", "بخش", "location"),
        RESPONSIBLE("responsible", "مسئول دستگاه", "مسئول", "responsible"),
        STATUS("status", "وضعیت", "status"),
        PURCHASE("purchaseDate", "تاریخ خرید", "purchase date", "purchasedate"),
        WARRANTY("warrantyEnd", "تاریخ پایان گارانتی", "پایان گارانتی", "warranty end", "warrantyend");

        final String key;
        final String header;
        final List<String> aliases;

        Field(String key, String header, String... aliases) {
            this.key = key;
            this.header = header;
            this.aliases = List.of(aliases);
        }
    }

    /** برچسب فارسی وضعیت‌ها؛ همان برچسب‌های فرم و فهرست تجهیزات */
    private static final Map<EquipmentStatus, String> STATUS_LABELS = Map.of(
            EquipmentStatus.ACTIVE, "فعال",
            EquipmentStatus.IN_REPAIR, "در حال تعمیر",
            EquipmentStatus.STOPPED, "متوقف",
            EquipmentStatus.RESERVED, "رزرو شده",
            EquipmentStatus.SCRAPPED, "اسقاط شده");

    private final EquipmentRepository equipmentRepository;
    private final EquipmentCategoryRepository categoryRepository;
    private final ManufacturerRepository manufacturerRepository;
    private final LocationRepository locationRepository;
    private final EquipmentService equipmentService;
    private final UserService userService;

    public EquipmentImportServiceImpl(EquipmentRepository equipmentRepository,
                                      EquipmentCategoryRepository categoryRepository,
                                      ManufacturerRepository manufacturerRepository,
                                      LocationRepository locationRepository,
                                      EquipmentService equipmentService,
                                      UserService userService) {
        this.equipmentRepository = equipmentRepository;
        this.categoryRepository = categoryRepository;
        this.manufacturerRepository = manufacturerRepository;
        this.locationRepository = locationRepository;
        this.equipmentService = equipmentService;
        this.userService = userService;
    }

    // ---------- پیش‌نمایش و ثبت ----------

    @Override
    public EquipmentImportDtos.Preview preview(MultipartFile file) {
        ParsedFile parsed = parse(file);
        List<ValidatedRow> rows = validate(parsed.rows());
        int valid = (int) rows.stream().filter(r -> r.create() != null).count();
        return new EquipmentImportDtos.Preview(
                parsed.fileName(), rows.size(), valid, rows.size() - valid,
                parsed.warnings(),
                rows.stream().map(ValidatedRow::preview).toList());
    }

    @Override
    public EquipmentImportDtos.CommitResult commit(MultipartFile file, List<Integer> rowNumbers) {
        ParsedFile parsed = parse(file);
        List<ValidatedRow> rows = validate(parsed.rows());
        Set<Integer> selected = rowNumbers == null || rowNumbers.isEmpty()
                ? null : Set.copyOf(rowNumbers);

        List<EquipmentImportDtos.CreatedRow> created = new ArrayList<>();
        List<EquipmentImportDtos.SkippedRow> skipped = new ArrayList<>();
        int notSelected = 0;
        for (ValidatedRow row : rows) {
            int rowNumber = row.preview().rowNumber();
            String name = row.preview().values().getOrDefault(Field.NAME.key, "");
            if (row.create() == null) {
                skipped.add(new EquipmentImportDtos.SkippedRow(rowNumber, name, row.preview().errors()));
                continue;
            }
            if (selected != null && !selected.contains(rowNumber)) {
                notSelected++;
                continue;
            }
            try {
                // ثبت از همان مسیر فرم: کد خودکار، سابقه وضعیت و بررسی تکراری آنجا انجام می‌شود.
                EquipmentDtos.Response saved = equipmentService.create(row.create());
                created.add(new EquipmentImportDtos.CreatedRow(
                        rowNumber, saved.id(), saved.code(), saved.name()));
            } catch (RuntimeException ex) {
                // بین پیش‌نمایش و ثبت چیزی عوض شده (مثلاً کد توسط دیگری ثبت شده)؛
                // فقط همین ردیف رد می‌شود و بقیه ادامه پیدا می‌کنند.
                skipped.add(new EquipmentImportDtos.SkippedRow(
                        rowNumber, name, List.of(ex.getMessage())));
            }
        }
        return new EquipmentImportDtos.CommitResult(
                created.size(), skipped.size(), notSelected, created, skipped);
    }

    // ---------- خواندن فایل ----------

    private record ParsedFile(String fileName, List<ParsedRow> rows, List<String> warnings) {
    }

    private record ParsedRow(int rowNumber, EnumMap<Field, String> values) {
    }

    private record ValidatedRow(EquipmentImportDtos.PreviewRow preview, EquipmentDtos.Create create) {
    }

    private ParsedFile parse(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("فایلی انتخاب نشده است؛ فایل اکسل (xlsx) یا CSV دستگاه‌ها را انتخاب کنید");
        }
        String fileName = file.getOriginalFilename() == null ? "فایل" : file.getOriginalFilename();
        String lower = fileName.toLowerCase();
        List<List<String>> grid;
        try {
            if (lower.endsWith(".xlsx")) {
                grid = readXlsx(file.getInputStream());
            } else if (lower.endsWith(".csv") || lower.endsWith(".txt")) {
                grid = readCsv(new String(file.getBytes(), StandardCharsets.UTF_8));
            } else if (lower.endsWith(".xls")) {
                throw new IllegalArgumentException(
                        "قالب قدیمی xls پشتیبانی نمی‌شود؛ فایل را در اکسل با قالب xlsx ذخیره کنید و دوباره بفرستید");
            } else {
                throw new IllegalArgumentException(
                        "قالب فایل پشتیبانی نمی‌شود؛ فقط فایل اکسل xlsx یا CSV پذیرفته می‌شود");
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("خواندن فایل ممکن نشد؛ فایل سالم است؟ دوباره تلاش کنید");
        }
        return toParsedFile(fileName, grid);
    }

    /** شبکه سلول‌ها به ردیف‌های داده تبدیل می‌شود؛ سرستون اولین ردیف غیرخالی است */
    private ParsedFile toParsedFile(String fileName, List<List<String>> grid) {
        int headerIndex = -1;
        for (int i = 0; i < grid.size(); i++) {
            if (grid.get(i).stream().anyMatch(v -> v != null && !v.isBlank())) {
                headerIndex = i;
                break;
            }
        }
        if (headerIndex < 0) {
            throw new IllegalArgumentException("فایل خالی است؛ قالب نمونه را دانلود کنید و ردیف‌های دستگاه را در آن بنویسید");
        }

        List<String> warnings = new ArrayList<>();
        Map<Field, Integer> columns = new EnumMap<>(Field.class);
        List<String> header = grid.get(headerIndex);
        for (int col = 0; col < header.size(); col++) {
            String title = header.get(col) == null ? "" : header.get(col).trim();
            if (title.isBlank()) {
                continue;
            }
            Field field = fieldForHeader(title);
            if (field == null) {
                warnings.add("ستون «" + title + "» شناخته نشد و نادیده گرفته شد");
            } else if (columns.containsKey(field)) {
                warnings.add("ستون «" + title + "» تکراری است و نادیده گرفته شد");
            } else {
                columns.put(field, col);
            }
        }
        List<String> missing = new ArrayList<>();
        if (!columns.containsKey(Field.NAME)) {
            missing.add("«نام دستگاه»");
        }
        if (!columns.containsKey(Field.CATEGORY)) {
            missing.add("«دسته‌بندی»");
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("ستون الزامی " + String.join(" و ", missing)
                    + " در فایل نیست؛ قالب نمونه را دانلود کنید و سرستون‌ها را همان‌طور نگه دارید");
        }

        List<ParsedRow> rows = new ArrayList<>();
        for (int i = headerIndex + 1; i < grid.size(); i++) {
            List<String> cells = grid.get(i);
            EnumMap<Field, String> values = new EnumMap<>(Field.class);
            boolean anyValue = false;
            for (Map.Entry<Field, Integer> entry : columns.entrySet()) {
                int col = entry.getValue();
                String value = col < cells.size() && cells.get(col) != null ? cells.get(col).trim() : "";
                values.put(entry.getKey(), value);
                if (!value.isBlank()) {
                    anyValue = true;
                }
            }
            if (!anyValue) {
                continue; // ردیف کاملاً خالی شمرده نمی‌شود
            }
            rows.add(new ParsedRow(i + 1, values));
            if (rows.size() > MAX_ROWS) {
                throw new IllegalArgumentException("فایل بیش از " + MAX_ROWS
                        + " ردیف دارد؛ آن را به چند فایل کوچک‌تر تقسیم کنید");
            }
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("در فایل هیچ ردیف دستگاهی نیست؛ زیر سرستون‌ها دست‌کم یک ردیف بنویسید");
        }
        return new ParsedFile(fileName, rows, warnings);
    }

    private Field fieldForHeader(String title) {
        String normalized = normalize(title);
        for (Field field : Field.values()) {
            if (normalize(field.header).equals(normalized)) {
                return field;
            }
            for (String alias : field.aliases) {
                if (normalize(alias).equals(normalized)) {
                    return field;
                }
            }
        }
        return null;
    }

    private List<List<String>> readXlsx(InputStream input) throws IOException {
        List<List<String>> grid = new ArrayList<>();
        try (Workbook workbook = new XSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                // ردیف‌های جاافتاده در اکسل هم شماره ردیف واقعی خودشان را نگه می‌دارند.
                while (grid.size() < row.getRowNum()) {
                    grid.add(List.of());
                }
                List<String> cells = new ArrayList<>();
                for (int col = 0; col < row.getLastCellNum(); col++) {
                    cells.add(cellText(row.getCell(col)));
                }
                grid.add(cells);
            }
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(
                    "فایل اکسل خوانده نشد؛ مطمئن شوید فایل xlsx سالم است (نه xls با پسوند عوض‌شده)");
        }
        return grid;
    }

    /** مقدار سلول به متن: عدد صحیح بدون «.0»، سلول تاریخی به تاریخ میلادی ISO */
    private String cellText(Cell cell) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA
                ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getLocalDateTimeCellValue().toLocalDate().toString();
                }
                double value = cell.getNumericCellValue();
                yield value == Math.rint(value) && Math.abs(value) < 1e15
                        ? String.valueOf((long) value)
                        : String.valueOf(value);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    /** CSV با جداکننده کاما/نقطه‌ویرگول/تب و پشتیبانی از نقل‌قول */
    private List<List<String>> readCsv(String text) {
        String content = text.startsWith("\uFEFF") ? text.substring(1) : text;
        String firstLine = content.lines().findFirst().orElse("");
        char delimiter = firstLine.contains(";") ? ';' : firstLine.contains("\t") ? '\t' : ',';
        List<List<String>> grid = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == delimiter) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString());
                cell.setLength(0);
                grid.add(row);
                row = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            grid.add(row);
        }
        return grid;
    }

    // ---------- اعتبارسنجی ردیف‌ها (همان قواعد فرم ثبت دستگاه) ----------

    /** داده‌های مرجع سامانه برای پیدا کردن دسته/سازنده/مکان/مسئول با نام */
    private record Lookups(
            Map<String, List<EquipmentCategory>> categoriesByName,
            Map<String, EquipmentCategory> categoriesByCode,
            Map<String, Manufacturer> manufacturersByName,
            List<Location> locations,
            Map<Long, Location> locationsById,
            Map<String, List<UserDtos.Response>> usersByName,
            Map<String, UserDtos.Response> usersByUsername) {
    }

    private Lookups lookups() {
        Map<String, List<EquipmentCategory>> categoriesByName = new HashMap<>();
        Map<String, EquipmentCategory> categoriesByCode = new HashMap<>();
        for (EquipmentCategory category : categoryRepository.findAll()) {
            categoriesByName.computeIfAbsent(normalize(category.getName()), k -> new ArrayList<>()).add(category);
            categoriesByCode.put(normalize(category.getCode()), category);
        }
        Map<String, Manufacturer> manufacturersByName = new HashMap<>();
        for (Manufacturer manufacturer : manufacturerRepository.findAll()) {
            manufacturersByName.put(normalize(manufacturer.getName()), manufacturer);
        }
        List<Location> locations = locationRepository.findAll();
        Map<Long, Location> locationsById = new HashMap<>();
        locations.forEach(l -> locationsById.put(l.getId(), l));
        Map<String, List<UserDtos.Response>> usersByName = new HashMap<>();
        Map<String, UserDtos.Response> usersByUsername = new HashMap<>();
        for (UserDtos.Response user : userService.listAll()) {
            usersByName.computeIfAbsent(normalize(user.fullName()), k -> new ArrayList<>()).add(user);
            usersByUsername.put(normalize(user.username()), user);
        }
        return new Lookups(categoriesByName, categoriesByCode, manufacturersByName,
                locations, locationsById, usersByName, usersByUsername);
    }

    private List<ValidatedRow> validate(List<ParsedRow> parsedRows) {
        Lookups lookups = lookups();
        Map<String, Integer> firstCodeRow = new HashMap<>();
        Map<String, Integer> firstSerialRow = new HashMap<>();
        List<ValidatedRow> result = new ArrayList<>();
        for (ParsedRow parsed : parsedRows) {
            result.add(validateRow(parsed, lookups, firstCodeRow, firstSerialRow));
        }
        return result;
    }

    private ValidatedRow validateRow(ParsedRow parsed, Lookups lookups,
                                     Map<String, Integer> firstCodeRow,
                                     Map<String, Integer> firstSerialRow) {
        EnumMap<Field, String> v = parsed.values();
        List<String> errors = new ArrayList<>();

        String name = value(v, Field.NAME);
        if (name.isBlank()) {
            errors.add("نام دستگاه خالی است");
        } else if (name.length() > 300) {
            errors.add("نام دستگاه حداکثر ۳۰۰ کاراکتر باشد");
        }

        // کد: خالی یعنی کد خودکار؛ پر باشد الگو و یکتا بودن (فایل و دیتابیس) بررسی می‌شود
        String code = toLatinDigits(value(v, Field.CODE));
        if (!code.isBlank()) {
            if (code.length() > 50) {
                errors.add("کد دستگاه حداکثر ۵۰ کاراکتر باشد");
            } else if (!CODE_PATTERN.matcher(code).matches()) {
                errors.add("کد دستگاه «" + code + "» درست نیست؛ فقط حروف و عدد لاتین، خط تیره و زیرخط، بدون فاصله");
            }
            Integer first = firstCodeRow.putIfAbsent(code.toLowerCase(), parsed.rowNumber());
            if (first != null) {
                errors.add("کد دستگاه «" + code + "» داخل همین فایل تکراری است (ردیف " + first + ")");
            } else if (equipmentRepository.existsByCodeIgnoreCase(code)) {
                errors.add("کد دستگاه «" + code + "» قبلاً در سامانه ثبت شده است");
            }
        }

        String serial = value(v, Field.SERIAL);
        if (!serial.isBlank()) {
            if (serial.length() > 200) {
                errors.add("شماره سریال حداکثر ۲۰۰ کاراکتر باشد");
            }
            Integer first = firstSerialRow.putIfAbsent(serial.toLowerCase(), parsed.rowNumber());
            if (first != null) {
                errors.add("شماره سریال «" + serial + "» داخل همین فایل تکراری است (ردیف " + first + ")");
            } else if (equipmentRepository.existsBySerialNoIgnoreCase(serial)) {
                errors.add("شماره سریال «" + serial + "» قبلاً برای دستگاه دیگری در سامانه ثبت شده است");
            }
        }

        String model = value(v, Field.MODEL);
        if (model.length() > 200) {
            errors.add("مدل حداکثر ۲۰۰ کاراکتر باشد");
        }
        String udi = value(v, Field.UDI);
        if (udi.length() > 200) {
            errors.add("UDI حداکثر ۲۰۰ کاراکتر باشد");
        }

        EquipmentCategory category = resolveCategory(value(v, Field.CATEGORY), lookups, errors);
        Manufacturer manufacturer = resolveManufacturer(value(v, Field.MANUFACTURER), lookups, errors);
        Location location = resolveLocation(value(v, Field.LOCATION), lookups, errors);
        UserDtos.Response responsible = resolveResponsible(value(v, Field.RESPONSIBLE), lookups, errors);
        EquipmentStatus status = resolveStatus(value(v, Field.STATUS), errors);
        LocalDate purchaseDate = parseDate(value(v, Field.PURCHASE), "تاریخ خرید", errors);
        LocalDate warrantyEnd = parseDate(value(v, Field.WARRANTY), "تاریخ پایان گارانتی", errors);
        if (purchaseDate != null && purchaseDate.isAfter(LocalDate.now())) {
            errors.add("تاریخ خرید نمی‌تواند در آینده باشد");
        }
        if (purchaseDate != null && warrantyEnd != null && warrantyEnd.isBefore(purchaseDate)) {
            errors.add("تاریخ پایان گارانتی نمی‌تواند قبل از تاریخ خرید باشد");
        }

        Map<String, String> display = new LinkedHashMap<>();
        for (Field field : Field.values()) {
            display.put(field.key, value(v, field));
        }
        if (status != null) {
            display.put(Field.STATUS.key, STATUS_LABELS.get(status));
        }
        EquipmentImportDtos.PreviewRow preview = new EquipmentImportDtos.PreviewRow(
                parsed.rowNumber(), errors.isEmpty(), List.copyOf(errors), display);
        EquipmentDtos.Create create = errors.isEmpty()
                ? new EquipmentDtos.Create(
                        code.isBlank() ? null : code,
                        name,
                        category.getId(),
                        manufacturer == null ? null : manufacturer.getId(),
                        model.isBlank() ? null : model,
                        serial.isBlank() ? null : serial,
                        udi.isBlank() ? null : udi,
                        location == null ? null : location.getId(),
                        responsible == null ? null : responsible.id(),
                        status,
                        purchaseDate,
                        warrantyEnd)
                : null;
        return new ValidatedRow(preview, create);
    }

    private EquipmentCategory resolveCategory(String raw, Lookups lookups, List<String> errors) {
        if (raw.isBlank()) {
            errors.add("دسته‌بندی خالی است");
            return null;
        }
        List<EquipmentCategory> byName = lookups.categoriesByName().getOrDefault(normalize(raw), List.of());
        if (byName.size() == 1) {
            return byName.get(0);
        }
        if (byName.size() > 1) {
            errors.add("چند دسته با نام «" + raw + "» در سامانه هست؛ کد دسته را بنویسید (مثلاً "
                    + byName.get(0).getCode() + ")");
            return null;
        }
        EquipmentCategory byCode = lookups.categoriesByCode().get(normalize(raw));
        if (byCode != null) {
            return byCode;
        }
        errors.add("دسته‌بندی «" + raw + "» در سامانه وجود ندارد؛ نام یا کد یکی از دسته‌های موجود را بنویسید");
        return null;
    }

    private Manufacturer resolveManufacturer(String raw, Lookups lookups, List<String> errors) {
        if (raw.isBlank()) {
            return null;
        }
        Manufacturer manufacturer = lookups.manufacturersByName().get(normalize(raw));
        if (manufacturer == null) {
            errors.add("سازنده «" + raw + "» در سامانه وجود ندارد؛ اول سازنده را در سامانه بسازید یا نام درست را بنویسید");
        }
        return manufacturer;
    }

    private Location resolveLocation(String raw, Lookups lookups, List<String> errors) {
        if (raw.isBlank()) {
            return null;
        }
        String normalized = normalize(raw);
        List<Location> matches = lookups.locations().stream()
                .filter(l -> normalize(l.getName()).equals(normalized)
                        || normalize(locationPath(l, lookups)).equals(normalized)
                        || normalize(locationPath(l, lookups)).endsWith(" / " + normalized))
                .toList();
        // اگر مسیر کامل داده شده، تطابق دقیق مسیر بر تطابق نام تنها مقدم است.
        List<Location> exactPath = matches.stream()
                .filter(l -> normalize(locationPath(l, lookups)).equals(normalized))
                .toList();
        if (exactPath.size() == 1) {
            return exactPath.get(0);
        }
        if (matches.size() == 1) {
            return matches.get(0);
        }
        if (matches.isEmpty()) {
            errors.add("محل استقرار «" + raw + "» در سامانه وجود ندارد؛ نام مکان موجود یا مسیر کامل آن را بنویسید");
        } else {
            List<String> paths = matches.stream().limit(3).map(l -> locationPath(l, lookups)).toList();
            errors.add("چند مکان با نام «" + raw + "» در سامانه هست (" + String.join("، ", paths)
                    + ")؛ مسیر کامل مکان را بنویسید");
        }
        return null;
    }

    private String locationPath(Location location, Lookups lookups) {
        List<String> parts = new ArrayList<>();
        Location current = location;
        while (current != null) {
            parts.add(0, current.getName());
            current = current.getParent() == null
                    ? null : lookups.locationsById().get(current.getParent().getId());
        }
        return String.join(" / ", parts);
    }

    private UserDtos.Response resolveResponsible(String raw, Lookups lookups, List<String> errors) {
        if (raw.isBlank()) {
            return null;
        }
        List<UserDtos.Response> matches = new ArrayList<>(
                lookups.usersByName().getOrDefault(normalize(raw), List.of()));
        if (matches.isEmpty() && lookups.usersByUsername().containsKey(normalize(raw))) {
            matches.add(lookups.usersByUsername().get(normalize(raw)));
        }
        if (matches.isEmpty()) {
            errors.add("مسئول دستگاه «" + raw + "» در سامانه وجود ندارد؛ نام کامل یا نام کاربری یکی از کاربران را بنویسید");
            return null;
        }
        List<UserDtos.Response> active = matches.stream().filter(UserDtos.Response::active).toList();
        if (active.isEmpty()) {
            errors.add("کاربر «" + raw + "» فعال نیست و نمی‌تواند مسئول دستگاه باشد");
            return null;
        }
        if (active.size() > 1) {
            errors.add("چند کاربر با نام «" + raw + "» در سامانه هست؛ نام کاربری مسئول را بنویسید");
            return null;
        }
        return active.get(0);
    }

    private EquipmentStatus resolveStatus(String raw, List<String> errors) {
        if (raw.isBlank()) {
            return null; // پیش‌فرض فرم: فعال
        }
        String normalized = normalize(raw);
        for (Map.Entry<EquipmentStatus, String> entry : STATUS_LABELS.entrySet()) {
            if (normalize(entry.getValue()).equals(normalized)
                    || entry.getKey().name().equalsIgnoreCase(raw.trim())) {
                return entry.getKey();
            }
        }
        errors.add("وضعیت «" + raw + "» شناخته نشد؛ یکی از این‌ها را بنویسید: "
                + String.join("، ", STATUS_LABELS.values()));
        return null;
    }

    // ---------- تاریخ: شمسی، میلادی و سلول تاریخی اکسل ----------

    /**
     * تاریخ خالی یعنی بدون تاریخ. قالب‌های پذیرفته‌شده: شمسی ۱۴۰۳/۰۱/۱۵،
     * میلادی 2024-04-03 یا 2024/04/03 و سلول تاریخی اکسل (که ISO می‌شود).
     * سال کمتر از ۱۷۰۰ شمسی حساب می‌شود.
     */
    private LocalDate parseDate(String raw, String label, List<String> errors) {
        if (raw.isBlank()) {
            return null;
        }
        String text = toLatinDigits(raw).trim().replace('.', '/').replace('-', '/');
        String[] parts = text.split("/");
        try {
            if (parts.length != 3) {
                throw new IllegalArgumentException();
            }
            int year = Integer.parseInt(parts[0].trim());
            int month = Integer.parseInt(parts[1].trim());
            int day = Integer.parseInt(parts[2].trim());
            if (year < 1200 || year > 2100 || month < 1 || month > 12 || day < 1 || day > 31) {
                throw new IllegalArgumentException();
            }
            return year < 1700 ? jalaliToGregorian(year, month, day) : LocalDate.of(year, month, day);
        } catch (RuntimeException ex) {
            errors.add(label + " «" + raw + "» نامعتبر است؛ به شکل شمسی ۱۴۰۳/۰۱/۱۵ یا میلادی 2024-04-03 بنویسید");
            return null;
        }
    }

    /** تبدیل تاریخ شمسی به میلادی (الگوریتم jalaali) با بررسی درستی روز و ماه */
    private LocalDate jalaliToGregorian(int jy, int jm, int jd) {
        int[] monthDays = {31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 29};
        boolean leap = isJalaliLeap(jy);
        int maxDay = jm == 12 && leap ? 30 : monthDays[jm - 1];
        if (jd > maxDay) {
            throw new IllegalArgumentException();
        }
        int gy = jy + 621;
        int[] breaks = {-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
                1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178};
        int leapJ = -14;
        int jp = breaks[0];
        int jump = 0;
        for (int i = 1; i < breaks.length; i++) {
            int jmBreak = breaks[i];
            jump = jmBreak - jp;
            if (jy < jmBreak) {
                break;
            }
            leapJ += (jump / 33) * 8 + (jump % 33) / 4;
            jp = jmBreak;
        }
        int n = jy - jp;
        leapJ += (n / 33) * 8 + ((n % 33) + 3) / 4;
        if (jump % 33 == 4 && jump - n == 4) {
            leapJ++;
        }
        int leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150;
        int march = 20 + leapJ - leapG;
        LocalDate farvardin1 = LocalDate.of(gy, 3, march);
        int dayOfYear = (jm - 1) * 31 - (jm > 7 ? jm - 7 : 0) + jd - 1;
        return farvardin1.plusDays(dayOfYear);
    }

    private boolean isJalaliLeap(int jy) {
        int[] breaks = {-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
                1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178};
        int jp = breaks[0];
        int jump = 0;
        for (int i = 1; i < breaks.length; i++) {
            int jmBreak = breaks[i];
            jump = jmBreak - jp;
            if (jy < jmBreak) {
                break;
            }
            jp = jmBreak;
        }
        int n = jy - jp;
        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33;
        }
        int leap = (((n + 1) % 33) - 1) % 4;
        if (leap == -1) {
            leap = 4;
        }
        return leap == 0;
    }

    // ---------- نرمال‌سازی متن فارسی ----------

    private static String value(EnumMap<Field, String> values, Field field) {
        String value = values.get(field);
        return value == null ? "" : value.trim();
    }

    /** یکدست‌سازی برای مقایسه نام‌ها: ی/ک عربی، نیم‌فاصله، فاصله‌های اضافه و حروف لاتین */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return toLatinDigits(text)
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace('ة', 'ه')
                .replace('\u200c', ' ')
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase();
    }

    /** رقم‌های فارسی و عربی به لاتین (برای کد و تاریخ) */
    static String toLatinDigits(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c >= '۰' && c <= '۹') {
                result.append((char) ('0' + c - '۰'));
            } else if (c >= '٠' && c <= '٩') {
                result.append((char) ('0' + c - '٠'));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    // ---------- قالب نمونه و گزارش خطا ----------

    @Override
    public byte[] template() {
        Lookups lookups = lookups();
        List<EquipmentCategory> categories = categoryRepository.findAll();
        List<Manufacturer> manufacturers = manufacturerRepository.findAll();
        List<UserDtos.Response> activeUsers = userService.listAll().stream()
                .filter(UserDtos.Response::active).toList();

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("دستگاه‌ها");
            sheet.setRightToLeft(true);
            CellStyle headerStyle = headerStyle(workbook);
            Field[] fields = Field.values();
            int[] widths = {16, 28, 18, 18, 20, 20, 18, 24, 20, 16, 16, 20};
            Row header = sheet.createRow(0);
            for (int i = 0; i < fields.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(fields[i].header);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, widths[i] * 256);
            }
            sheet.createFreezePane(0, 1);

            // ردیف‌های نمونه با نام‌های واقعی سامانه تا خود قالب هم قابل ایمپورت باشد
            String category = categories.isEmpty() ? "تجهیزات پزشکی" : categories.get(0).getName();
            String category2 = categories.size() > 1 ? categories.get(1).getName() : category;
            String manufacturer = manufacturers.isEmpty() ? "" : manufacturers.get(0).getName();
            String location = lookups.locations().isEmpty() ? ""
                    : locationPath(lookups.locations().get(lookups.locations().size() - 1), lookups);
            String responsible = activeUsers.isEmpty() ? "" : activeUsers.get(0).fullName();
            String[][] samples = {
                    {"", "مانیتور علائم حیاتی (نمونه)", category, manufacturer, "Model X1",
                            "SAMPLE-SN-001", "", location, responsible, "فعال", "1403/01/15", "1406/01/15"},
                    {"HOSP-DEV-002", "پمپ تزریق (نمونه)", category2, manufacturer, "Model Y2",
                            "SAMPLE-SN-002", "", location, responsible, "فعال", "2024-04-03", ""},
                    {"", "دستگاه نمونه سوم", category, "", "", "", "", "", "", "", "", ""},
            };
            for (int r = 0; r < samples.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < samples[r].length; c++) {
                    row.createCell(c).setCellValue(samples[r][c]);
                }
            }

            addDropdowns(workbook, sheet, categories, manufacturers, lookups, activeUsers);
            addGuideSheet(workbook, categories, manufacturers, lookups, activeUsers);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("ساخت قالب اکسل ممکن نشد", ex);
        }
    }

    /** فهرست انتخاب کشویی ستون‌های دسته/سازنده/مکان/مسئول/وضعیت در قالب */
    private void addDropdowns(Workbook workbook, Sheet sheet,
                              List<EquipmentCategory> categories,
                              List<Manufacturer> manufacturers,
                              Lookups lookups,
                              List<UserDtos.Response> activeUsers) {
        Sheet lists = workbook.createSheet("فهرست‌ها");
        List<List<String>> columns = List.of(
                categories.stream().map(EquipmentCategory::getName).toList(),
                manufacturers.stream().map(Manufacturer::getName).toList(),
                lookups.locations().stream().map(l -> locationPath(l, lookups)).toList(),
                activeUsers.stream().map(UserDtos.Response::fullName).toList(),
                new ArrayList<>(STATUS_LABELS.values()));
        String[] listHeaders = {"دسته‌بندی", "سازنده", "محل استقرار", "مسئول دستگاه", "وضعیت"};
        for (int c = 0; c < columns.size(); c++) {
            lists.createRow(0).createCell(c).setCellValue(listHeaders[c]);
            for (int r = 0; r < columns.get(c).size(); r++) {
                Row row = lists.getRow(r + 1) == null ? lists.createRow(r + 1) : lists.getRow(r + 1);
                row.createCell(c).setCellValue(columns.get(c).get(r));
            }
        }
        // ستون هر فیلد در شیت اصلی و ستون فهرستش در شیت فهرست‌ها
        Map<Field, Integer> dropdownColumns = Map.of(
                Field.CATEGORY, 0, Field.MANUFACTURER, 1, Field.LOCATION, 2,
                Field.RESPONSIBLE, 3, Field.STATUS, 4);
        DataValidationHelper helper = sheet.getDataValidationHelper();
        Field[] fields = Field.values();
        for (Map.Entry<Field, Integer> entry : dropdownColumns.entrySet()) {
            int listCol = entry.getValue();
            int size = columns.get(listCol).size();
            if (size == 0) {
                continue;
            }
            int sheetCol = List.of(fields).indexOf(entry.getKey());
            String columnLetter = String.valueOf((char) ('A' + listCol));
            DataValidationConstraint constraint = helper.createFormulaListConstraint(
                    "'فهرست‌ها'!$" + columnLetter + "$2:$" + columnLetter + "$" + (size + 1));
            DataValidation validation = helper.createValidation(constraint,
                    new CellRangeAddressList(1, 500, sheetCol, sheetCol));
            validation.setSuppressDropDownArrow(false);
            sheet.addValidationData(validation);
        }
        workbook.setSheetVisibility(workbook.getSheetIndex(lists), org.apache.poi.ss.usermodel.SheetVisibility.HIDDEN);
    }

    private void addGuideSheet(Workbook workbook, List<EquipmentCategory> categories,
                               List<Manufacturer> manufacturers, Lookups lookups,
                               List<UserDtos.Response> activeUsers) {
        Sheet guide = workbook.createSheet("راهنما");
        guide.setRightToLeft(true);
        guide.setColumnWidth(0, 110 * 256);
        CellStyle titleStyle = headerStyle(workbook);
        List<String> lines = new ArrayList<>(List.of(
                "راهنمای ایمپورت دسته‌ای دستگاه‌ها",
                "۱. در شیت «دستگاه‌ها» هر ردیف یک دستگاه است؛ سرستون‌ها را عوض نکنید.",
                "۲. «نام دستگاه» و «دسته‌بندی» الزامی‌اند؛ بقیه ستون‌ها اختیاری‌اند.",
                "۳. ردیف‌های نمونه را قبل از ایمپورت حذف کنید یا با دستگاه‌های واقعی جایگزین کنید.",
                "۴. «کد دستگاه» را خالی بگذارید تا کد خودکار یکتا ساخته شود؛ کد دستی فقط حروف و عدد لاتین، خط تیره و زیرخط باشد.",
                "۵. دسته‌بندی، سازنده، محل استقرار و مسئول باید در سامانه وجود داشته باشند؛ از فهرست کشویی هر ستون انتخاب کنید.",
                "۶. تاریخ شمسی (1403/01/15) و میلادی (2024-04-03) هر دو پذیرفته می‌شوند.",
                "۷. بعد از آپلود، اول پیش‌نمایش و خطای هر ردیف را می‌بینید؛ فقط ردیف‌های سالم ثبت می‌شوند.",
                "",
                "دسته‌های موجود: " + joinNames(categories.stream()
                        .map(c -> c.getName() + " (" + c.getCode() + ")").toList()),
                "سازندگان موجود: " + joinNames(manufacturers.stream().map(Manufacturer::getName).toList()),
                "مکان‌های موجود: " + joinNames(lookups.locations().stream()
                        .map(l -> locationPath(l, lookups)).toList()),
                "مسئولان (کاربران فعال): " + joinNames(activeUsers.stream()
                        .map(UserDtos.Response::fullName).toList()),
                "وضعیت‌ها: " + String.join("، ", STATUS_LABELS.values()) + " (خالی یعنی فعال)"));
        for (int i = 0; i < lines.size(); i++) {
            Row row = guide.createRow(i);
            Cell cell = row.createCell(0);
            cell.setCellValue(lines.get(i));
            if (i == 0) {
                cell.setCellStyle(titleStyle);
            }
            row.setHeightInPoints(i == 0 ? 24 : 30);
        }
    }

    private String joinNames(List<String> names) {
        return names.isEmpty() ? "—" : String.join("، ", names);
    }

    @Override
    public byte[] errorReport(MultipartFile file) {
        ParsedFile parsed = parse(file);
        List<ValidatedRow> rows = validate(parsed.rows()).stream()
                .filter(r -> r.create() == null).toList();
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("گزارش خطاها");
            sheet.setRightToLeft(true);
            CellStyle headerStyle = headerStyle(workbook);
            CellStyle wrapStyle = workbook.createCellStyle();
            wrapStyle.setWrapText(true);
            wrapStyle.setVerticalAlignment(VerticalAlignment.TOP);

            Field[] fields = Field.values();
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("ردیف در فایل");
            header.getCell(0).setCellStyle(headerStyle);
            sheet.setColumnWidth(0, 14 * 256);
            for (int i = 0; i < fields.length; i++) {
                Cell cell = header.createCell(i + 1);
                cell.setCellValue(fields[i].header);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i + 1, 20 * 256);
            }
            Cell errorHeader = header.createCell(fields.length + 1);
            errorHeader.setCellValue("دلیل خطا");
            errorHeader.setCellStyle(headerStyle);
            sheet.setColumnWidth(fields.length + 1, 60 * 256);
            sheet.createFreezePane(0, 1);

            for (int r = 0; r < rows.size(); r++) {
                EquipmentImportDtos.PreviewRow preview = rows.get(r).preview();
                Row row = sheet.createRow(r + 1);
                row.createCell(0).setCellValue(preview.rowNumber());
                for (int i = 0; i < fields.length; i++) {
                    row.createCell(i + 1).setCellValue(
                            preview.values().getOrDefault(fields[i].key, ""));
                }
                Cell errorCell = row.createCell(fields.length + 1);
                errorCell.setCellValue(String.join("\n", preview.errors()));
                errorCell.setCellStyle(wrapStyle);
                row.setHeightInPoints(Math.max(30, preview.errors().size() * 18));
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("ساخت گزارش خطا ممکن نشد", ex);
        }
    }

    private CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(org.apache.poi.ss.usermodel.IndexedColors.WHITE.getIndex());
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        // رنگ اصلی سامانه (همان --primary در فرانت‌اند)
        style.setFillForegroundColor(new XSSFColor(new byte[]{0x20, 0x6B, (byte) 0xC4}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }
}
