package ir.negahdar.salamat.modules.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;

/**
 * ارتقا روی دیتابیس موجود کاربر: دیتابیس در وضعیت قبل از V13 است و کاربر
 * خودش ردیف‌هایی با همان شناسه و کد داده نمونه ساخته است (مثل درخواست
 * REQ-0007 و دستور کار WO-0008 محسن). مایگریشن‌ها باید تا آخر اجرا شوند،
 * داده کاربر دست‌نخورده بماند و ردیف نمونه با شناسه تازه و کد پسونددار
 * «-D» کنار آن بنشیند. اجرای نیمه‌کاره V13 (جدول‌ها و سابقه تأیید ساخته
 * شده ولی درج درخواست نمونه شکست خورده) هم شبیه‌سازی می‌شود.
 */
class MigrationUpgradeTest {

    private static final String URL =
            "jdbc:h2:file:" + System.getProperty("java.io.tmpdir")
                    + "/negahdar-upgrade-test-" + System.nanoTime()
                    + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE";

    @Test
    void upgradeWithExistingUserRowsCollidingWithSeed() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(URL, "sa", "")
                .locations("classpath:db/migration/h2")
                .load();

        // وضعیت دیتابیس محسن قبل از گام‌های تازه: تا V12
        Flyway.configure()
                .dataSource(URL, "sa", "")
                .locations("classpath:db/migration/h2")
                .target(MigrationVersion.fromVersion("12"))
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(URL, "sa", "");
             Statement statement = connection.createStatement()) {
            // ردیف‌های خود کاربر با همان شناسه و کد ردیف‌های نمونه بعدی
            statement.execute("INSERT INTO repair_requests (id, request_no, equipment_id, requester_id,"
                    + " severity, description, status) VALUES"
                    + " (7, 'REQ-0007', 1, 5, 'DEGRADED', 'درخواست خود کاربر برای ونتیلاتور ICU', 'CONVERTED')");
            statement.execute("INSERT INTO work_orders (id, wo_no, equipment_id, request_id, type,"
                    + " assigned_to, supervisor_id, priority, status)"
                    + " VALUES (8, 'WO-0008', 1, 7, 'REPAIR', 2, 1, 'HIGH', 'DONE')");
            statement.execute("INSERT INTO equipment_categories (id, code, name, parent_id)"
                    + " VALUES (10, 'INF', 'دسته خود کاربر', 1)");
            statement.execute("INSERT INTO equipment (id, code, name, category_id, manufacturer_id,"
                    + " model, serial_no, location_id, responsible_user_id, status)"
                    + " VALUES (14, 'INF-0014', 'دستگاه خود کاربر', 1, 1, 'X', 'FK-2024-0311', 3, 1, 'ACTIVE')");
            statement.execute("INSERT INTO pm_plans (id, equipment_id, category_id, interval_type,"
                    + " interval_value, next_due_date, is_active)"
                    + " VALUES (7, 1, 1, 'TIME', 30, CURRENT_DATE, TRUE)");
            statement.execute("INSERT INTO locations (id, name, parent_id, type)"
                    + " VALUES (13, 'واحد مهندسی پزشکی', 11, 'ROOM')");
            statement.execute("INSERT INTO parts (id, code, name, unit, min_stock, current_stock)"
                    + " VALUES (7, 'PRT-0007', 'قطعه خود کاربر', 'عدد', 1, 5)");
            statement.execute("INSERT INTO notification_logs (id, trigger_key, recipient_user_id,"
                    + " channel, status, message)"
                    + " VALUES (1, 'USER-LOG', 1, 'SMS', 'DRY_RUN', 'لاگ خود کاربر')");

            // اجرای نیمه‌کاره V13: دستورهای اول فایل (ساخت جدول‌ها و سابقه
            // تأیید) اجرا شده‌اند ولی درج درخواست نمونه شکست خورده است.
            String v13;
            try (InputStream in = getClass().getResourceAsStream("/db/migration/h2/V13__work_order_acceptance.sql")) {
                v13 = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            String halfApplied = v13.substring(0, v13.indexOf("INSERT INTO repair_requests"));
            for (String sql : halfApplied.split(";\\s*\n")) {
                String trimmed = sql.replaceAll("(?m)^--.*$", "").trim();
                if (!trimmed.isEmpty()) {
                    statement.execute(trimmed);
                }
            }
        }

        // همان کاری که FlywayConfig در پروفایل h2 می‌کند
        flyway.repair();
        flyway.migrate();

        try (Connection connection = DriverManager.getConnection(URL, "sa", "");
             Statement statement = connection.createStatement()) {
            // داده کاربر سر جایش است
            assertEquals("درخواست خود کاربر برای ونتیلاتور ICU",
                    queryString(statement, "SELECT description FROM repair_requests WHERE id = 7"));
            assertEquals("WO-0008",
                    queryString(statement, "SELECT wo_no FROM work_orders WHERE id = 8"));
            assertEquals("دستگاه خود کاربر",
                    queryString(statement, "SELECT name FROM equipment WHERE id = 14"));
            assertEquals("قطعه خود کاربر",
                    queryString(statement, "SELECT name FROM parts WHERE id = 7"));

            // ردیف نمونه با کد پسونددار کنار ردیف کاربر نشسته و ارجاعش درست است
            assertEquals(1, queryInt(statement,
                    "SELECT COUNT(*) FROM repair_requests WHERE request_no = 'REQ-0007-D'"));
            assertEquals(1, queryInt(statement,
                    "SELECT COUNT(*) FROM work_orders wo JOIN repair_requests rr ON wo.request_id = rr.id"
                            + " WHERE wo.wo_no = 'WO-0008-D' AND rr.request_no = 'REQ-0007-D'"));
            assertEquals(1, queryInt(statement,
                    "SELECT COUNT(*) FROM equipment WHERE code = 'INF-0014-D'"));
            assertEquals(1, queryInt(statement,
                    "SELECT COUNT(*) FROM parts WHERE code = 'PRT-0007-D'"));

            // سابقه تأیید نیمه‌کاره دوباره درج نشده است
            assertEquals(2, queryInt(statement, "SELECT COUNT(*) FROM work_order_acceptances"));

            // همه مایگریشن‌ها تا آخر اجرا شده‌اند
            assertEquals(0, queryInt(statement,
                    "SELECT COUNT(*) FROM flyway_schema_history WHERE success = FALSE"));
            assertTrue(queryInt(statement,
                    "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '32'") == 1);

            // درج بعدی کاربر با توالی تازه برخورد نمی‌کند
            statement.execute("INSERT INTO repair_requests (request_no, equipment_id, requester_id,"
                    + " severity, description, status) VALUES"
                    + " ('REQ-USER-NEW', 1, 5, 'DEGRADED', 'درخواست تازه بعد از ارتقا', 'NEW')");
            statement.execute("INSERT INTO work_orders (wo_no, equipment_id, type, priority, status)"
                    + " VALUES ('WO-USER-NEW', 1, 'REPAIR', 'MEDIUM', 'NEW')");
            statement.execute("INSERT INTO equipment (code, name, category_id, manufacturer_id,"
                    + " location_id, responsible_user_id, status)"
                    + " VALUES ('USER-NEW-1', 'دستگاه تازه بعد از ارتقا', 1, 1, 3, 1, 'ACTIVE')");
        }
    }

    private int queryInt(Statement statement, String sql) throws Exception {
        try (ResultSet rs = statement.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private String queryString(Statement statement, String sql) throws Exception {
        try (ResultSet rs = statement.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }
}
