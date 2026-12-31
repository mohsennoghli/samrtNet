-- گام ۱۷: بسته اسناد اعتباربخشی. نام بیمارستان و واحد روی سربرگ
-- گزارش/اکسل/PDF از این تنظیم تک‌سطری خوانده می‌شود و سرپرست نت و
-- مدیر بیمارستان (مجوز report:manage) ویرایشش می‌کنند. مقدار اولیه
-- نمایشی است و باید با نام واقعی بیمارستان جایگزین شود.
CREATE TABLE accreditation_settings (
    id BIGINT PRIMARY KEY,
    hospital_name VARCHAR(200) NOT NULL,
    unit_name VARCHAR(200) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO accreditation_settings (id, hospital_name, unit_name)
VALUES (1, 'بیمارستان نمونه (نام نمایشی)', 'واحد مهندسی پزشکی');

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
INSERT INTO calibrations (id, equipment_id, work_order_id, performed_at, next_due_date, result, measured_value, tolerance) VALUES
(101, 3, NULL, TIMESTAMPADD(DAY, -120, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 245, CURRENT_DATE) AS DATE), 'GREEN', 'CTDI: 42 mGy', '±10%'),
(102, 4, NULL, TIMESTAMPADD(DAY, -300, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 65, CURRENT_DATE) AS DATE), 'GREEN', 'حجم جاری: 480 ml', '±10%'),
(103, 5, NULL, TIMESTAMPADD(DAY, -340, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 25, CURRENT_DATE) AS DATE), 'YELLOW', 'توان خروجی: 118 W', '±20%'),
(104, 6, NULL, TIMESTAMPADD(DAY, -400, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, -35, CURRENT_DATE) AS DATE), 'GREEN', 'دما: 134°C', '±2°C'),
(105, 7, NULL, TIMESTAMPADD(DAY, -60, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 305, CURRENT_DATE) AS DATE), 'GREEN', 'SpO2: 97%', '±2%'),
(106, 8, NULL, TIMESTAMPADD(DAY, -200, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 165, CURRENT_DATE) AS DATE), 'GREEN', 'فشار: 120 mmHg', '±3 mmHg'),
(107, 10, NULL, TIMESTAMPADD(DAY, -380, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, -15, CURRENT_DATE) AS DATE), 'RED', 'انرژی: 165 J', '±15%'),
(108, 11, NULL, TIMESTAMPADD(DAY, -90, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 275, CURRENT_DATE) AS DATE), 'GREEN', 'فشار گاز: 4.1 bar', '±0.5 bar'),
(109, 12, NULL, TIMESTAMPADD(DAY, -150, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 215, CURRENT_DATE) AS DATE), 'GREEN', 'دبی: 2.0 L/min', '±10%'),
(110, 14, NULL, TIMESTAMPADD(DAY, -30, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 335, CURRENT_DATE) AS DATE), 'GREEN', 'حجم جاری: 495 ml', '±10%'),
(111, 15, NULL, TIMESTAMPADD(DAY, -210, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 155, CURRENT_DATE) AS DATE), 'GREEN', 'دبی: 5.0 ml/h', '±5%'),
(112, 16, NULL, TIMESTAMPADD(DAY, -45, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 320, CURRENT_DATE) AS DATE), 'GREEN', 'ECG: 1 mV', '±5%'),
(113, 17, NULL, TIMESTAMPADD(DAY, -100, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 265, CURRENT_DATE) AS DATE), 'GREEN', 'SpO2: 99%', '±2%'),
(114, 19, NULL, TIMESTAMPADD(DAY, -180, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 185, CURRENT_DATE) AS DATE), 'GREEN', 'دبی: 4.8 ml/h', '±5%'),
(115, 20, NULL, TIMESTAMPADD(DAY, -75, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 290, CURRENT_DATE) AS DATE), 'GREEN', 'حجم جاری: 300 ml', '±10%');
