-- V5 — امنیت با Spring Security: ورود با نام کاربری (به‌جای موبایل)، رمز BCrypt،
-- نسخه توکن (ابطال همه توکن‌ها با تغییر رمز)، قفل حساب پس از ورودهای ناموفق،
-- و جدول توکن‌های باطل‌شده (خروج).
-- توجه: هش‌های زیر رمز پیش‌فرض 123456 برای کاربران نمونه‌اند؛ پس از ورود عوض شوند.
-- نمک داخل خود هش BCrypt است؛ ستون password_salt دیگر استفاده نمی‌شود.

ALTER TABLE users ADD COLUMN username VARCHAR(64);
ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 1;
ALTER TABLE users ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN locked_until TIMESTAMP NULL;

-- نام کاربری لاتین برای کاربران نمونه
UPDATE users SET username = 'ali.rezaei' WHERE id = 1;
UPDATE users SET username = 'mohammad.karimi' WHERE id = 2;
UPDATE users SET username = 'sara.ahmadi' WHERE id = 3;
UPDATE users SET username = 'maryam.hosseini' WHERE id = 4;

-- کاربر مدیر سیستم (برای مدیریت کاربران؛ رمز پیش‌فرض 123456)
INSERT INTO users (id, full_name, username, mobile, role_id, is_active, password_hash, password_salt)
VALUES (5, 'مدیر سیستم', 'admin', '09120000000', 1, TRUE,
        '$2a$10$lnfM0JLuhtB10DS5/tntYeseC/Vv.IpbS8s8cD1XS9uUX2fU25Lhy', NULL);
SELECT setval(pg_get_serial_sequence('users', 'id'), 5, true);

-- رمزهای نمونه (123456) با BCrypt — جایگزین هش SHA-256 قبلی (V3)
UPDATE users SET password_hash = '$2a$10$Q85L64IJTjthiwuTS72Ec.tVmoIRsvDxNgxLtmoZaRTxzPAG/3LsW' WHERE id = 1;
UPDATE users SET password_hash = '$2a$10$Yrlus/qNfg9MuY6DyV2ALeA0mo/35C83Y1UJyQRCvd9g9e6DWm80K' WHERE id = 2;
UPDATE users SET password_hash = '$2a$10$RBjw10Sl4Ubwlsh6Mf0mYurcq6JnqcVcb.ci406vgp9ZRIGjAAUKe' WHERE id = 3;
UPDATE users SET password_hash = '$2a$10$D3B6z8yXeh/8jRvt/QxKkOjfJSMIZs.t16w.f/vuP..yrVw/hP5GW' WHERE id = 4;

ALTER TABLE users ALTER COLUMN username SET NOT NULL;
ALTER TABLE users ADD CONSTRAINT users_username_unique UNIQUE (username);

-- توکن‌های باطل‌شده با خروج (jti همان شناسه یکتای توکن JWT است)
CREATE TABLE revoked_tokens (
    id BIGSERIAL PRIMARY KEY,
    jti VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    revoked_at TIMESTAMP NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_revoked_tokens_expires_at ON revoked_tokens (expires_at);
CREATE INDEX idx_revoked_tokens_jti ON revoked_tokens (jti);
