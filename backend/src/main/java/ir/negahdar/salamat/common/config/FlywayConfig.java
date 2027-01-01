package ir.negahdar.salamat.common.config;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * اجرای محلی روی H2: اگر مایگریشنی قبلاً نیمه‌کاره مانده باشد (مثل برخورد
 * داده نمونه با ردیف موجود کاربر در V13)، ردیف ناموفق Flyway و checksum
 * فایل اصلاح‌شده تعمیر می‌شود تا برنامه بدون پاک‌کردن داده کاربر بالا بیاید.
 * در پروفایل PostgreSQL (بیمارستان) این تعمیر خودکار انجام نمی‌شود.
 */
@Configuration
@Profile("h2")
public class FlywayConfig {

    @Bean
    public FlywayMigrationStrategy repairThenMigrate() {
        return flyway -> {
            flyway.repair();
            flyway.migrate();
        };
    }
}
