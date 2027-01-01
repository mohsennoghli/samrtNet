-- تنظیمات عمومی برنامه: آدرس عمومی/شبکه‌ای برای لینک داخل QR برچسب دستگاه
CREATE TABLE IF NOT EXISTS app_settings (
    id BIGINT PRIMARY KEY,
    public_base_url VARCHAR(500)
);
