-- V10: -- تنظیم سرور ایمیل (SMTP) از داخل برنامه، صفحه «یادآوری سررسید» (فقط مدیر).
-- اگر خالی باشد متغیرهای محیطی SMTP_* نصب داکری پیش‌فرض‌اند.
-- رمز فقط در دیتابیس است و در پاسخ API برنمی‌گردد.

CREATE TABLE email_settings (
    id BIGINT PRIMARY KEY,
    host VARCHAR(200),
    port INT NOT NULL DEFAULT 587,
    username VARCHAR(200),
    password VARCHAR(500),
    mail_from VARCHAR(200),
    security_mode VARCHAR(10) NOT NULL DEFAULT 'STARTTLS'
        CHECK (security_mode IN ('STARTTLS', 'SSL', 'NONE'))
);

INSERT INTO email_settings (id, port, security_mode) VALUES (1, 587, 'STARTTLS');
