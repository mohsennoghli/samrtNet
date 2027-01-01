-- گام ۱۷: بسته اسناد اعتباربخشی. نام بیمارستان و واحد روی سربرگ
-- گزارش/اکسل/PDF از این تنظیم تک‌سطری خوانده می‌شود و سرپرست نت و
-- مدیر بیمارستان (مجوز report:manage) ویرایشش می‌کنند. مقدار اولیه
-- نمایشی است و باید با نام واقعی بیمارستان جایگزین شود.
CREATE TABLE IF NOT EXISTS accreditation_settings (
    id BIGINT PRIMARY KEY,
    hospital_name VARCHAR(200) NOT NULL,
    unit_name VARCHAR(200) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);INSERT INTO accreditation_settings (id, hospital_name, unit_name)
SELECT 1, 'بیمارستان نمونه (نام نمایشی)', 'واحد مهندسی پزشکی' WHERE NOT EXISTS (SELECT 1 FROM accreditation_settings WHERE id = 1);


UPDATE roles
SET permissions = REPLACE(permissions, ']', ',"report:manage"]')
WHERE name IN ('سرپرست نت', 'مدیر بیمارستان')
  AND permissions IS NOT NULL
  AND LENGTH(permissions) > 2
  AND permissions NOT LIKE '%report:manage%';

-- ===== داده نمونه کامل کالیبراسیون برای چک‌لیست اعتباربخشی =====
-- تا امروز فقط چهار دستگاه سابقه کالیبراسیون داشتند؛ حالا بیشتر
-- دستگاه‌های فعال سابقه دارند: معتبر، نزدیک سررسید، معوق و یک رد،
-- و چند دستگاه هم عمداً بدون کالیبراسیون می‌مانند تا وضعیت «ناقص»
-- چک‌لیست در داده نمونه دیده شود. تاریخ‌ها نسبی‌اند تا نمونه کهنه نشود.
INSERT INTO calibrations (id, equipment_id, work_order_id, performed_at, next_due_date, result, measured_value, tolerance)
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 101) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 1 ELSE 101 END, 3, NULL, TIMESTAMPADD(DAY, -120, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 245, CURRENT_DATE) AS DATE), 'GREEN', 'CTDI: 42 mGy', '±10%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 101 AND equipment_id = 3)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 102) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 2 ELSE 102 END, 4, NULL, TIMESTAMPADD(DAY, -300, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 65, CURRENT_DATE) AS DATE), 'GREEN', 'حجم جاری: 480 ml', '±10%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 102 AND equipment_id = 4)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 103) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 3 ELSE 103 END, 5, NULL, TIMESTAMPADD(DAY, -340, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 25, CURRENT_DATE) AS DATE), 'YELLOW', 'توان خروجی: 118 W', '±20%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 103 AND equipment_id = 5)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 104) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 4 ELSE 104 END, 6, NULL, TIMESTAMPADD(DAY, -400, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, -35, CURRENT_DATE) AS DATE), 'GREEN', 'دما: 134°C', '±2°C' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 104 AND equipment_id = 6)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 105) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 5 ELSE 105 END, 7, NULL, TIMESTAMPADD(DAY, -60, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 305, CURRENT_DATE) AS DATE), 'GREEN', 'SpO2: 97%', '±2%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 105 AND equipment_id = 7)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 106) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 6 ELSE 106 END, 8, NULL, TIMESTAMPADD(DAY, -200, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 165, CURRENT_DATE) AS DATE), 'GREEN', 'فشار: 120 mmHg', '±3 mmHg' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 106 AND equipment_id = 8)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 107) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 7 ELSE 107 END, 10, NULL, TIMESTAMPADD(DAY, -380, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, -15, CURRENT_DATE) AS DATE), 'RED', 'انرژی: 165 J', '±15%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 107 AND equipment_id = 10)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 108) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 8 ELSE 108 END, 11, NULL, TIMESTAMPADD(DAY, -90, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 275, CURRENT_DATE) AS DATE), 'GREEN', 'فشار گاز: 4.1 bar', '±0.5 bar' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 108 AND equipment_id = 11)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 109) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 9 ELSE 109 END, 12, NULL, TIMESTAMPADD(DAY, -150, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 215, CURRENT_DATE) AS DATE), 'GREEN', 'دبی: 2.0 L/min', '±10%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 109 AND equipment_id = 12)
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 110) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 10 ELSE 110 END, (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'INF-0014-D') THEN 'INF-0014-D' ELSE 'INF-0014' END), NULL, TIMESTAMPADD(DAY, -30, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 335, CURRENT_DATE) AS DATE), 'GREEN', 'حجم جاری: 495 ml', '±10%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 110 AND equipment_id = (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'INF-0014-D') THEN 'INF-0014-D' ELSE 'INF-0014' END))
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 111) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 11 ELSE 111 END, (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'MON-0015-D') THEN 'MON-0015-D' ELSE 'MON-0015' END), NULL, TIMESTAMPADD(DAY, -210, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 155, CURRENT_DATE) AS DATE), 'GREEN', 'دبی: 5.0 ml/h', '±5%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 111 AND equipment_id = (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'MON-0015-D') THEN 'MON-0015-D' ELSE 'MON-0015' END))
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 112) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 12 ELSE 112 END, (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'INF-0016-D') THEN 'INF-0016-D' ELSE 'INF-0016' END), NULL, TIMESTAMPADD(DAY, -45, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 320, CURRENT_DATE) AS DATE), 'GREEN', 'ECG: 1 mV', '±5%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 112 AND equipment_id = (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'INF-0016-D') THEN 'INF-0016-D' ELSE 'INF-0016' END))
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 113) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 13 ELSE 113 END, (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'RES-0017-D') THEN 'RES-0017-D' ELSE 'RES-0017' END), NULL, TIMESTAMPADD(DAY, -100, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 265, CURRENT_DATE) AS DATE), 'GREEN', 'SpO2: 99%', '±2%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 113 AND equipment_id = (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'RES-0017-D') THEN 'RES-0017-D' ELSE 'RES-0017' END))
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 114) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 14 ELSE 114 END, (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'MON-0019-D') THEN 'MON-0019-D' ELSE 'MON-0019' END), NULL, TIMESTAMPADD(DAY, -180, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 185, CURRENT_DATE) AS DATE), 'GREEN', 'دبی: 4.8 ml/h', '±5%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 114 AND equipment_id = (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'MON-0019-D') THEN 'MON-0019-D' ELSE 'MON-0019' END))
UNION ALL
SELECT CASE WHEN EXISTS (SELECT 1 FROM calibrations WHERE id = 115) THEN GREATEST((SELECT COALESCE(MAX(id), 0) FROM calibrations), 115) + 15 ELSE 115 END, (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'MON-0020-D') THEN 'MON-0020-D' ELSE 'MON-0020' END), NULL, TIMESTAMPADD(DAY, -75, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 290, CURRENT_DATE) AS DATE), 'GREEN', 'حجم جاری: 300 ml', '±10%' WHERE NOT EXISTS (SELECT 1 FROM calibrations WHERE id = 115 AND equipment_id = (SELECT id FROM equipment WHERE code = CASE WHEN EXISTS (SELECT 1 FROM equipment WHERE code = 'MON-0020-D') THEN 'MON-0020-D' ELSE 'MON-0020' END));

-- توالی شناسه جدول‌های قدیمی از بیشینه موجود ادامه پیدا می‌کند تا درج بعدی کاربر با داده نمونه برخورد نکند.
ALTER TABLE calibrations ALTER COLUMN id RESTART WITH (SELECT COALESCE(MAX(id), 0) + 1 FROM calibrations);
