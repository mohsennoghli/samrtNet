package ir.negahdar.salamat.modules.pilot.web;

import java.util.Map;
import javax.sql.DataSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * بررسی سلامت برای اسکریپت نصب پایلوت (گام ۲۰): بدون ورود، فقط
 * زنده بودن سرویس و اتصال دیتابیس؛ هیچ داده یا تنظیمی لو نمی‌رود.
 */
@RestController
public class HealthController {

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/api/health")
    public Map<String, String> health() {
        String database = "DOWN";
        try (var connection = dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute("SELECT 1");
            database = "UP";
        } catch (Exception ignored) {
            // وضعیت پایین گزارش می‌شود تا اسکریپت نصب صبر کند.
        }
        return Map.of("status", "UP".equals(database) ? "UP" : "DEGRADED",
                "database", database);
    }
}
