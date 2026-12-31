-- کلاس خطر و AEM دستگاه‌ها (گام ۸): کلاس خطر خود دستگاه (I / IIa / IIb / III)
-- و چهار عامل امتیاز AEM (کارکرد از ۳۰، خطر فیزیکی از ۲۵، نیاز نگهداری از ۲۵،
-- سابقه خرابی از ۲۰؛ جمع = امتیاز AEM در ستون risk_score) به ارزیابی‌های خطر
-- اضافه می‌شود. فاصله PM پیشنهادی خودکار و توضیح سرپرست هم در همان سطر
-- می‌ماند. هر ویرایش سرپرست سطر تازه می‌سازد و ارزیابی جاری، تازه‌ترین
-- سطر هر دستگاه است؛ سطرهای قدیمی عامل‌ها را ندارند و خالی می‌مانند.
-- در PostgreSQL داده نمونه نمایشی ساخته نمی‌شود (مثل بقیه گام‌ها)؛
-- ارزیابی‌ها از صفحه «کلاس خطر و AEM» ثبت می‌شوند.
ALTER TABLE risk_assessments ADD COLUMN device_risk_class VARCHAR(10)
    CHECK (device_risk_class IN ('CLASS_I', 'CLASS_IIA', 'CLASS_IIB', 'CLASS_III'));
ALTER TABLE risk_assessments ADD COLUMN function_score INT
    CHECK (function_score BETWEEN 0 AND 30);
ALTER TABLE risk_assessments ADD COLUMN physical_risk_score INT
    CHECK (physical_risk_score BETWEEN 0 AND 25);
ALTER TABLE risk_assessments ADD COLUMN maintenance_need_score INT
    CHECK (maintenance_need_score BETWEEN 0 AND 25);
ALTER TABLE risk_assessments ADD COLUMN failure_history_score INT
    CHECK (failure_history_score BETWEEN 0 AND 20);
ALTER TABLE risk_assessments ADD COLUMN suggested_pm_interval_days INT
    CHECK (suggested_pm_interval_days > 0);
ALTER TABLE risk_assessments ADD COLUMN note VARCHAR(1000);
CREATE INDEX idx_risk_assessments_equipment
    ON risk_assessments (equipment_id, assessed_at);
