-- کلاس خطر و AEM دستگاه‌ها (گام ۸): کلاس خطر خود دستگاه (I / IIa / IIb / III)
-- و چهار عامل امتیاز AEM (کارکرد از ۳۰، خطر فیزیکی از ۲۵، نیاز نگهداری از ۲۵،
-- سابقه خرابی از ۲۰؛ جمع = امتیاز AEM در ستون risk_score) به ارزیابی‌های خطر
-- اضافه می‌شود. فاصله PM پیشنهادی خودکار و توضیح سرپرست هم در همان سطر
-- می‌ماند. هر ویرایش سرپرست سطر تازه می‌سازد و ارزیابی جاری، تازه‌ترین
-- سطر هر دستگاه است؛ سطرهای قدیمی عامل‌ها را ندارند و خالی می‌مانند.
ALTER TABLE risk_assessments ADD COLUMN IF NOT EXISTS device_risk_class VARCHAR(10)
    CHECK (device_risk_class IN ('CLASS_I', 'CLASS_IIA', 'CLASS_IIB', 'CLASS_III'));
ALTER TABLE risk_assessments ADD COLUMN IF NOT EXISTS function_score INT
    CHECK (function_score BETWEEN 0 AND 30);
ALTER TABLE risk_assessments ADD COLUMN IF NOT EXISTS physical_risk_score INT
    CHECK (physical_risk_score BETWEEN 0 AND 25);
ALTER TABLE risk_assessments ADD COLUMN IF NOT EXISTS maintenance_need_score INT
    CHECK (maintenance_need_score BETWEEN 0 AND 25);
ALTER TABLE risk_assessments ADD COLUMN IF NOT EXISTS failure_history_score INT
    CHECK (failure_history_score BETWEEN 0 AND 20);
ALTER TABLE risk_assessments ADD COLUMN IF NOT EXISTS suggested_pm_interval_days INT
    CHECK (suggested_pm_interval_days > 0);
ALTER TABLE risk_assessments ADD COLUMN IF NOT EXISTS note VARCHAR(1000);
CREATE INDEX IF NOT EXISTS idx_risk_assessments_equipment
    ON risk_assessments (equipment_id, assessed_at);

-- ارزیابی‌های قدیمی نمونه (بدون عامل و کلاس دستگاه) سابقه‌اند و نباید
-- روی ارزیابی‌های کامل زیر بنشینند؛ تاریخشان به گذشته برده می‌شود.
UPDATE risk_assessments
SET assessed_at = TIMESTAMPADD(DAY, -90, CURRENT_TIMESTAMP)
WHERE device_risk_class IS NULL;

-- داده نمونه کامل: ارزیابی جاری هر ۱۴ دستگاه نمونه با عامل‌های شفاف.
-- امتیاز AEM جمع چهار عامل است؛ سطح خطر: ۷۰+ بالا، ۴۰ تا ۶۹ متوسط، زیر ۴۰ کم.
-- تصمیم AEM: امتیاز ۵۰+ یا کلاس III یعنی PM کامل، وگرنه راهبرد جایگزین.
-- فاصله PM پیشنهادی: AEM هشتاد به بالا ۳۰ روز، ۶۵ تا ۷۹ نود روز،
-- ۵۰ تا ۶۴ صد و هشتاد روز، زیر ۵۰ سیصد و شصت و پنج روز؛ با سقف کلاس
-- III نود روز و IIb صد و هشتاد روز.
INSERT INTO risk_assessments (id, equipment_id, risk_score, risk_class, aem_decision, device_risk_class, function_score, physical_risk_score, maintenance_need_score, failure_history_score, suggested_pm_interval_days, note, assessed_by, assessed_at)
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 5) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 1 ELSE 5 END, 1, 85, 'HIGH', 'FULL_PM', 'CLASS_III', 30, 20, 20, 15, 30, 'پشتیبانی حیات؛ خرابی مستقیم جان بیمار را تهدید می‌کند.', 1, TIMESTAMPADD(DAY, -6, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 5 AND equipment_id = 1)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 6) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 2 ELSE 6 END, 2, 65, 'MEDIUM', 'FULL_PM', 'CLASS_IIB', 20, 15, 15, 15, 90, 'مانیتور CCU با سابقه خرابی سنسور؛ کابل بیمار دوره‌ای بازرسی شود.', 1, TIMESTAMPADD(DAY, -6, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 6 AND equipment_id = 2)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 7) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 3 ELSE 7 END, 3, 80, 'HIGH', 'FULL_PM', 'CLASS_IIB', 25, 25, 20, 10, 30, 'تشعشع یونیزان و تیوب گران؛ PM سازنده عقب نیفتد.', 1, TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 7 AND equipment_id = 3)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 8) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 4 ELSE 8 END, 4, 20, 'LOW', 'ALTERNATIVE', 'CLASS_I', 5, 5, 10, 0, 365, 'چیلر تأسیساتی؛ بازرسی سالانه و آزمون عملکرد کافی است.', 1, TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 8 AND equipment_id = 4)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 9) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 5 ELSE 9 END, 5, 60, 'MEDIUM', 'FULL_PM', 'CLASS_IIA', 15, 15, 20, 10, 180, 'آمبولانس؛ سرویس دوره‌ای خودرو و تجهیزات داخل کابین با هم دیده شود.', 1, TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 9 AND equipment_id = 5)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 10) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 6 ELSE 10 END, 6, 75, 'HIGH', 'FULL_PM', 'CLASS_III', 30, 20, 20, 5, 90, 'ونتیلاتور دوم ICU؛ سابقه خرابی کم ولی کارکرد حیاتی است.', 1, TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 10 AND equipment_id = 6)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 11) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 7 ELSE 11 END, 7, 55, 'MEDIUM', 'FULL_PM', 'CLASS_IIB', 20, 15, 15, 5, 180, NULL, 1, TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 11 AND equipment_id = 7)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 12) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 8 ELSE 12 END, 8, 30, 'LOW', 'ALTERNATIVE', 'CLASS_IIA', 10, 5, 10, 5, 365, 'سونوگرافی غیرتهاجمی؛ آزمون کیفیت تصویر سالانه.', 1, TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 12 AND equipment_id = 8)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 13) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 9 ELSE 13 END, 9, 55, 'MEDIUM', 'FULL_PM', 'CLASS_IIA', 15, 10, 20, 10, 180, 'آنالایزر بیوشیمی؛ کنترل کیفی و کالیبراسیون به PM گره خورده است.', 1, TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 13 AND equipment_id = 9)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 14) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 10 ELSE 14 END, 10, 75, 'HIGH', 'FULL_PM', 'CLASS_IIB', 20, 20, 20, 15, 90, 'اتوکلاو با بخار تحت فشار؛ خرابی المنت سابقه دارد.', 1, TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 14 AND equipment_id = 10)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 15) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 11 ELSE 15 END, 11, 80, 'HIGH', 'FULL_PM', 'CLASS_IIB', 25, 25, 20, 10, 30, 'گاز طبی مرکزی؛ افت فشار همه بخش‌ها را درگیر می‌کند.', 1, TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 15 AND equipment_id = 11)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 16) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 12 ELSE 16 END, 12, 80, 'HIGH', 'FULL_PM', 'CLASS_III', 30, 25, 20, 5, 30, 'دستگاه بیهوشی اتاق عمل؛ گاز بیهوشی و پشتیبانی حیات هم‌زمان.', 1, TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP) WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 16 AND equipment_id = 12)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 17) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 13 ELSE 17 END, 13, 45, 'MEDIUM', 'ALTERNATIVE', 'CLASS_IIA', 15, 10, 10, 10, 365, 'الکتروکاردیوگراف اورژانس؛ آلارم کاذب گاه‌به‌گاه دیده شده است.', 1, CURRENT_TIMESTAMP WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 17 AND equipment_id = 13)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM risk_assessments WHERE id = 18) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM risk_assessments), 18) + 14 ELSE 18 END, (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'INF-0014-D') THEN 'INF-0014-D' ELSE 'INF-0014' END), 60, 'MEDIUM', 'FULL_PM', 'CLASS_IIB', 25, 15, 15, 5, 180, 'پمپ انفوزیون ICU؛ دقت نرخ تزریق با چک‌لیست تصویری سنجیده می‌شود.', 1, CURRENT_TIMESTAMP WHERE NOT EXISTS (SELECT 1 FROM risk_assessments WHERE id = 18 AND equipment_id = (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'INF-0014-D') THEN 'INF-0014-D' ELSE 'INF-0014' END));
ALTER TABLE risk_assessments ALTER COLUMN id RESTART WITH (SELECT COALESCE(MAX(id), 0) + 1 FROM risk_assessments);


-- برنامه PM گاز طبی مرکزی (پرخطر) با سررسید گذشته، تا «PM معوق پرخطرها»
-- در گزارش نمونه خالی نباشد؛ سی‌تی‌اسکن هم از قبل PM معوق دارد.
INSERT INTO pm_plans (id, equipment_id, category_id, interval_type, interval_value, next_due_date, is_active)
SELECT CASE WHEN EXISTS (SELECT 1 FROM pm_plans WHERE id = 8) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM pm_plans), 8) + 1 ELSE 8 END, 11, 7, 'TIME', 90, CAST(TIMESTAMPADD(DAY, -3, CURRENT_DATE) AS DATE), TRUE WHERE NOT EXISTS (SELECT 1 FROM pm_plans WHERE id = 8 AND equipment_id = 11);
ALTER TABLE pm_plans ALTER COLUMN id RESTART WITH (SELECT COALESCE(MAX(id), 0) + 1 FROM pm_plans);
