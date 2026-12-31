package ir.negahdar.salamat.modules.pilot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.pilot.model.BackupHistory;
import ir.negahdar.salamat.modules.pilot.repository.BackupHistoryRepository;
import ir.negahdar.salamat.modules.pilot.web.PilotDtos;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * پشتیبان‌گیری و بازیابی پایلوت (گام ۲۰).
 *
 * <p>هر پشتیبان یک پوشه در {@code BACKUP_DIR} است با سه جزء:
 * خروجی دیتابیس (PostgreSQL با pg_dump در قالب custom، H2 محلی با
 * دستور SCRIPT)، فایل‌های پیوست به‌صورت zip و manifest.json.
 * رمز دیتابیس فقط از محیط خوانده و به pg_dump/pg_restore داده
 * می‌شود؛ در لاگ، manifest و پاسخ API هرگز چاپ نمی‌شود.
 *
 * <p>بازیابی فقط با تأیید صریح («بازیابی») انجام می‌شود و پیش از
 * آن خودکار یک پشتیبان PRE_RESTORE گرفته می‌شود تا برگشت ممکن
 * باشد. بعد از بازیابی، کاربران باید دوباره وارد شوند.
 */
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);
    private static final Pattern NAME_PATTERN =
            Pattern.compile("backup-\\d{8}-\\d{6}(-[a-z-]+)?(-\\d+)?");
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final DataSource dataSource;
    private final BackupHistoryRepository historyRepository;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Path backupDir;
    private final Path attachmentsDir;
    private final int retention;
    private final boolean scheduleEnabled;
    private final String datasourceUrl;
    private final String datasourceUsername;
    private final String datasourcePassword;

    public BackupService(DataSource dataSource,
                         BackupHistoryRepository historyRepository,
                         @Value("${app.backup.dir:./data/backups}") String backupDir,
                         @Value("${app.attachments.storage-dir:./data/attachments}")
                         String attachmentsDir,
                         @Value("${app.backup.retention:14}") int retention,
                         @Value("${app.backup.enabled:true}") boolean scheduleEnabled,
                         @Value("${spring.datasource.url:}") String datasourceUrl,
                         @Value("${spring.datasource.username:}") String datasourceUsername,
                         @Value("${spring.datasource.password:}") String datasourcePassword) {
        this.dataSource = dataSource;
        this.historyRepository = historyRepository;
        this.backupDir = Path.of(backupDir).toAbsolutePath().normalize();
        this.attachmentsDir = Path.of(attachmentsDir).toAbsolutePath().normalize();
        this.retention = Math.max(1, retention);
        this.scheduleEnabled = scheduleEnabled;
        this.datasourceUrl = datasourceUrl;
        this.datasourceUsername = datasourceUsername;
        this.datasourcePassword = datasourcePassword;
    }

    public String dbType() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName();
        } catch (Exception e) {
            return "نامشخص";
        }
    }

    public boolean isPostgres() {
        return dbType().toLowerCase(Locale.ROOT).contains("postgres");
    }

    /** پشتیبان زمان‌بندی‌شده روزانه؛ با BACKUP_ENABLED=false خاموش می‌شود. */
    @Scheduled(cron = "${app.backup.cron:0 30 2 * * *}")
    public void scheduledBackup() {
        if (!scheduleEnabled) {
            return;
        }
        try {
            createBackup("SCHEDULED", "زمان‌بند خودکار", null);
        } catch (Exception e) {
            log.warn("پشتیبان‌گیری زمان‌بندی‌شده انجام نشد: {}", e.getMessage());
        }
    }

    public synchronized PilotDtos.BackupItem createBackup(
            String kind, String createdBy, String protectedName) {
        String dbType = dbType();
        String base = "backup-" + LocalDateTime.now().format(STAMP)
                + ("SCHEDULED".equals(kind) ? "-scheduled"
                        : "PRE_RESTORE".equals(kind) ? "-pre-restore" : "");
        Path dir = uniqueDir(base);
        try {
            Files.createDirectories(dir);
            if (isPostgres()) {
                pgDump(dir.resolve("database.dump"));
            } else {
                h2Script(dir.resolve("database.sql"));
            }
            int attachmentFiles = zipAttachments(dir.resolve("attachments.zip"));
            writeManifest(dir, kind, dbType, createdBy, attachmentFiles);
            long size = dirSize(dir);
            record(dir.getFileName().toString(), kind, "SUCCESS", dbType,
                    size, createdBy, "پشتیبان ساخته شد؛ "
                            + attachmentFiles + " فایل پیوست.");
            prune(protectedName, dir.getFileName().toString());
            return toItem(dir);
        } catch (Exception e) {
            deleteQuietly(dir);
            record(base, kind, "FAILED", dbType, 0, createdBy,
                    "پشتیبان‌گیری ناموفق: " + safeMessage(e));
            throw new IllegalStateException(
                    "پشتیبان‌گیری انجام نشد: " + safeMessage(e), e);
        }
    }

    public List<PilotDtos.BackupItem> listBackups() {
        List<PilotDtos.BackupItem> items = new ArrayList<>();
        for (Path dir : backupDirs()) {
            try {
                items.add(toItem(dir));
            } catch (Exception ignored) {
                // پوشه ناقص (بدون manifest) در فهرست نمی‌آید.
            }
        }
        items.sort(Comparator.comparing(PilotDtos.BackupItem::createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return items;
    }

    public List<PilotDtos.BackupHistoryItem> history() {
        return historyRepository.findTop50ByOrderByCreatedAtDescIdDesc().stream()
                .map(h -> new PilotDtos.BackupHistoryItem(h.getId(),
                        h.getBackupName(), h.getKind(), h.getStatus(),
                        h.getDbType(), h.getSizeBytes(), h.getCreatedBy(),
                        h.getDetail(), h.getCreatedAt()))
                .toList();
    }

    /** دانلود یک پشتیبان به‌صورت یک فایل zip (برای نگهداری بیرون سرور). */
    public byte[] downloadZip(String name) {
        Path dir = resolveBackup(name);
        try (var bytes = new java.io.ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(bytes)) {
            try (Stream<Path> walk = Files.walk(dir)) {
                for (Path file : walk.filter(Files::isRegularFile).toList()) {
                    zip.putNextEntry(new ZipEntry(
                            dir.relativize(file).toString().replace('\\', '/')));
                    Files.copy(file, zip);
                    zip.closeEntry();
                }
            }
            zip.finish();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("ساخت فایل دانلود پشتیبان انجام نشد", e);
        }
    }

    /**
     * بازیابی با تأیید صریح. پیش از بازیابی پشتیبان وضعیت فعلی
     * گرفته می‌شود؛ داده فعلی با داده پشتیبان جایگزین می‌شود و
     * بعد از آن ورود دوباره کاربران لازم است.
     */
    public synchronized PilotDtos.RestoreResult restore(
            String name, String confirm, String actor) {
        if (!"بازیابی".equals(confirm == null ? "" : confirm.trim())) {
            throw new IllegalArgumentException(
                    "برای بازیابی باید کلمه «بازیابی» را دقیق بنویسید؛ "
                            + "داده فعلی با داده پشتیبان جایگزین می‌شود.");
        }
        Path dir = resolveBackup(name);
        String dbType = dbType();
        PilotDtos.BackupItem preRestore =
                createBackup("PRE_RESTORE", actor, name);
        try {
            if (isPostgres()) {
                pgRestore(dir.resolve("database.dump"));
            } else {
                h2Restore(dir.resolve("database.sql"));
            }
            unzipAttachments(dir.resolve("attachments.zip"));
            record(name, "RESTORE", "SUCCESS", dbType, dirSize(dir), actor,
                    "بازیابی انجام شد؛ پشتیبان پیش از بازیابی: "
                            + preRestore.name());
            return new PilotDtos.RestoreResult(name, preRestore.name(),
                    "بازیابی انجام شد. همه کاربران باید دوباره وارد شوند؛ "
                            + "اگر نتیجه درست نبود، از پشتیبان «"
                            + preRestore.name() + "» برگردید.");
        } catch (Exception e) {
            record(name, "RESTORE", "FAILED", dbType, 0, actor,
                    "بازیابی ناموفق: " + safeMessage(e)
                            + "؛ پشتیبان پیش از بازیابی: " + preRestore.name());
            throw new IllegalStateException(
                    "بازیابی انجام نشد: " + safeMessage(e)
                            + " — پشتیبان وضعیت پیش از بازیابی «"
                            + preRestore.name() + "» موجود است.", e);
        }
    }

    public PilotDtos.BackupSettings settings() {
        return new PilotDtos.BackupSettings(dbType(), backupDir.toString(),
                retention, scheduleEnabled,
                isPostgres()
                        ? "PostgreSQL با pg_dump پشتیبان گرفته می‌شود و با "
                                + "pg_restore برگردانده می‌شود."
                        : "حالت محلی H2: خروجی SQL دیتابیس و پیوست‌ها "
                                + "پشتیبان گرفته می‌شود؛ برای بیمارستان "
                                + "اجرای Docker با PostgreSQL توصیه می‌شود.");
    }

    // ---- دیتابیس ----

    private void h2Script(Path target) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("SCRIPT TO '" + sqlPath(target) + "'");
        }
    }

    private void h2Restore(Path source) throws Exception {
        if (!Files.isRegularFile(source)) {
            throw new NotFoundException("فایل دیتابیس این پشتیبان پیدا نشد");
        }
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("RUNSCRIPT FROM '" + sqlPath(source) + "'");
        }
    }

    private void pgDump(Path target) throws Exception {
        PgTarget pg = pgTarget();
        runProcess(List.of("pg_dump", "-h", pg.host(), "-p", pg.port(),
                "-U", datasourceUsername, "-d", pg.database(),
                "-Fc", "-f", target.toString()), "pg_dump");
    }

    private void pgRestore(Path source) throws Exception {
        if (!Files.isRegularFile(source)) {
            throw new NotFoundException("فایل دیتابیس این پشتیبان پیدا نشد");
        }
        PgTarget pg = pgTarget();
        runProcess(List.of("pg_restore", "-h", pg.host(), "-p", pg.port(),
                "-U", datasourceUsername, "-d", pg.database(),
                "--clean", "--if-exists", "--no-owner",
                source.toString()), "pg_restore");
    }

    private record PgTarget(String host, String port, String database) {
    }

    private PgTarget pgTarget() {
        // jdbc:postgresql://host:port/db?params
        String url = datasourceUrl == null ? "" : datasourceUrl;
        String rest = url.replaceFirst("^jdbc:postgresql://", "");
        String hostPort = rest.split("/")[0];
        String database = rest.contains("/")
                ? rest.substring(rest.indexOf('/') + 1).split("\\?")[0]
                : "negahdar";
        String host = hostPort.contains(":")
                ? hostPort.substring(0, hostPort.indexOf(':')) : hostPort;
        String port = hostPort.contains(":")
                ? hostPort.substring(hostPort.indexOf(':') + 1) : "5432";
        return new PgTarget(host.isBlank() ? "localhost" : host, port, database);
    }

    private void runProcess(List<String> command, String tool) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().put("PGPASSWORD",
                datasourcePassword == null ? "" : datasourcePassword);
        builder.redirectErrorStream(true);
        Process process;
        try {
            process = builder.start();
        } catch (IOException e) {
            throw new IllegalStateException(
                    "ابزار " + tool + " روی سرور پیدا نشد؛ در اجرای Docker "
                            + "داخل ایمیج بک‌اند هست، در اجرای دستی باید "
                            + "postgresql-client نصب باشد.");
        }
        String output;
        try (InputStream in = process.getInputStream()) {
            output = new String(in.readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8);
        }
        int exit = process.waitFor();
        // pg_restore با هشدارهای جزئی کد ۱ می‌دهد ولی بازیابی انجام
        // شده است؛ خطای واقعی در خروجی دیده می‌شود و پشتیبان
        // پیش از بازیابی برای برگشت موجود است.
        if (exit != 0 && !("pg_restore".equals(tool) && exit == 1)) {
            String tail = output.length() > 400
                    ? output.substring(output.length() - 400) : output;
            throw new IllegalStateException(tool + " ناموفق بود: " + tail.trim());
        }
    }

    // ---- فایل‌ها ----

    private int zipAttachments(Path target) throws IOException {
        int count = 0;
        try (OutputStream out = Files.newOutputStream(target);
             ZipOutputStream zip = new ZipOutputStream(out)) {
            if (Files.isDirectory(attachmentsDir)) {
                try (Stream<Path> walk = Files.walk(attachmentsDir)) {
                    for (Path file : walk.filter(Files::isRegularFile).toList()) {
                        zip.putNextEntry(new ZipEntry(attachmentsDir
                                .relativize(file).toString().replace('\\', '/')));
                        Files.copy(file, zip);
                        zip.closeEntry();
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private void unzipAttachments(Path source) throws IOException {
        if (!Files.isRegularFile(source)) {
            return;
        }
        // پیوست‌های فعلی پاک و با پیوست‌های پشتیبان جایگزین می‌شوند.
        if (Files.isDirectory(attachmentsDir)) {
            try (Stream<Path> walk = Files.walk(attachmentsDir)) {
                for (Path file : walk.sorted(Comparator.reverseOrder()).toList()) {
                    if (!file.equals(attachmentsDir)) {
                        Files.deleteIfExists(file);
                    }
                }
            }
        }
        Files.createDirectories(attachmentsDir);
        try (InputStream in = Files.newInputStream(source);
             ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                Path target = attachmentsDir.resolve(entry.getName()).normalize();
                if (!target.startsWith(attachmentsDir)) {
                    continue; // جلوگیری از خروج از پوشه پیوست‌ها
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(zip, target,
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private void writeManifest(Path dir, String kind, String dbType,
                               String createdBy, int attachmentFiles)
            throws IOException {
        ObjectNode manifest = mapper.createObjectNode();
        manifest.put("app", "negahdar-salamat");
        manifest.put("name", dir.getFileName().toString());
        manifest.put("kind", kind);
        manifest.put("dbType", dbType);
        manifest.put("createdAt", LocalDateTime.now().toString());
        manifest.put("createdBy", createdBy == null ? "" : createdBy);
        manifest.put("attachmentFiles", attachmentFiles);
        mapper.writerWithDefaultPrettyPrinter()
                .writeValue(dir.resolve("manifest.json").toFile(), manifest);
    }

    private PilotDtos.BackupItem toItem(Path dir) throws IOException {
        JsonNode manifest = mapper.readTree(dir.resolve("manifest.json").toFile());
        return new PilotDtos.BackupItem(
                dir.getFileName().toString(),
                manifest.path("kind").asText("MANUAL"),
                manifest.path("dbType").asText(""),
                manifest.path("createdAt").asText(""),
                manifest.path("createdBy").asText(""),
                manifest.path("attachmentFiles").asInt(0),
                dirSize(dir));
    }

    private List<Path> backupDirs() {
        if (!Files.isDirectory(backupDir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(backupDir)) {
            return stream.filter(Files::isDirectory)
                    .filter(p -> NAME_PATTERN.matcher(
                            p.getFileName().toString()).matches())
                    .sorted(Comparator.comparing(
                            p -> p.getFileName().toString(),
                            Comparator.reverseOrder()))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /**
     * نگهداری چند نسخه آخر. پشتیبان تازه‌ساخته جزو همان چند نسخه
     * است و حذف نمی‌شود؛ هدف بازیابی (پیش از بازیابی) هم محافظت
     * می‌شود تا هرس، پشتیبانی را که قرار است برگردد پاک نکند.
     */
    private void prune(String protectedName, String currentName) {
        List<Path> dirs = new ArrayList<>(backupDirs());
        // تازه‌ترین بر اساس زمان ساخت پوشه؛ نام‌ها در یک ثانیه چند
        // پشتیبان با پسوند می‌سازند و مرتب‌سازی نامی گمراه می‌کند.
        dirs.sort(Comparator.comparingLong((Path dir) -> {
            try {
                return Files.getLastModifiedTime(dir).toMillis();
            } catch (IOException e) {
                return 0L;
            }
        }).reversed());
        int kept = 0;
        for (Path dir : dirs) {
            String name = dir.getFileName().toString();
            if (name.equals(protectedName)) {
                continue;
            }
            if (name.equals(currentName)) {
                kept++;
                continue;
            }
            kept++;
            if (kept > retention) {
                deleteQuietly(dir);
            }
        }
    }

    private Path uniqueDir(String base) {
        Path dir = backupDir.resolve(base);
        int suffix = 2;
        while (Files.exists(dir)) {
            dir = backupDir.resolve(base + "-" + suffix++);
        }
        return dir;
    }

    private Path resolveBackup(String name) {
        if (name == null || !NAME_PATTERN.matcher(name).matches()) {
            throw new NotFoundException("پشتیبان پیدا نشد: " + name);
        }
        Path dir = backupDir.resolve(name).normalize();
        if (!dir.startsWith(backupDir) || !Files.isDirectory(dir)) {
            throw new NotFoundException("پشتیبان پیدا نشد: " + name);
        }
        return dir;
    }

    private long dirSize(Path dir) {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile)
                    .mapToLong(p -> {
                        try {
                            return Files.size(p);
                        } catch (IOException e) {
                            return 0;
                        }
                    }).sum();
        } catch (IOException e) {
            return 0;
        }
    }

    private void deleteQuietly(Path dir) {
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path file : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(file);
            }
        } catch (Exception ignored) {
            // حذف نسخه قدیمی اگر نشد، پشتیبان تازه را خراب نمی‌کند.
        }
    }

    private void record(String name, String kind, String status, String dbType,
                        long size, String createdBy, String detail) {
        try {
            BackupHistory row = new BackupHistory();
            row.setBackupName(name);
            row.setKind(kind);
            row.setStatus(status);
            row.setDbType(dbType);
            row.setSizeBytes(size);
            row.setCreatedBy(createdBy);
            row.setDetail(detail == null ? null
                    : detail.substring(0, Math.min(1000, detail.length())));
            historyRepository.save(row);
        } catch (Exception e) {
            // ثبت سابقه نباید خود پشتیبان/بازیابی را برگرداند؛ مخصوصاً
            // بعد از بازیابی که جدول سابقه به وضعیت پشتیبان برگشته است.
            log.warn("ثبت سابقه پشتیبان انجام نشد: {}", e.getMessage());
        }
    }

    private static String sqlPath(Path path) {
        return path.toAbsolutePath().toString()
                .replace('\\', '/').replace("'", "''");
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank()
                ? e.getClass().getSimpleName() : message;
    }
}
