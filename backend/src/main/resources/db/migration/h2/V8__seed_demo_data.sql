-- نگهدار سلامت — داده‌های نمونه پیش‌فرض برای اجرای محلی با H2
-- این مایگریشن فقط در پوشه h2 است تا دیتابیس PostgreSQL (Docker/تولید)
-- با داده نمایشی پر نشود. روی داده پایه V2 سوار می‌شود و همه بخش‌های
-- سامانه (داشبورد، دستور کار، PM، کالیبراسیون، انبار، قرارداد، فراخوان،
-- اعلام اشکالات) را با نمونه واقعی بیمارستانی پر می‌کند.
-- تاریخ‌ها نسبت به روز اجرا هستند تا نمونه همیشه تازه بماند.
-- رمز همه کاربران نمونه: 123456

-- مکان‌های بیشتر
INSERT INTO locations (id, name, parent_id, type) VALUES
(7, 'آزمایشگاه', 2, 'ROOM'),
(8, 'اورژانس', 2, 'WARD'),
(9, 'بخش داخلی', 2, 'WARD'),
(10, 'استریل مرکزی', 2, 'ROOM'),
(11, 'طبقه ۱', 1, 'FLOOR'),
(12, 'داروخانه', 11, 'ROOM');

-- سازندگان بیشتر
INSERT INTO manufacturers (id, name, country) VALUES
(4, 'GE Healthcare', 'آمریکا'),
(5, 'Dräger', 'آلمان'),
(6, 'Mindray', 'چین'),
(7, 'Fresenius', 'آلمان'),
(8, 'Getinge', 'سوئد');

-- کاربران بیشتر (تکنسین و درخواست‌کننده؛ رمز 123456)
INSERT INTO users (id, full_name, username, mobile, role_id, is_active, password_hash) VALUES
(6, 'رضا محمدی', 'reza.mohammadi', '09120000005', 3, TRUE,
    '$2a$10$Q85L64IJTjthiwuTS72Ec.tVmoIRsvDxNgxLtmoZaRTxzPAG/3LsW'),
(7, 'زهرا کریمی', 'zahra.karimi', '09120000006', 4, TRUE,
    '$2a$10$Yrlus/qNfg9MuY6DyV2ALeA0mo/35C83Y1UJyQRCvd9g9e6DWm80K');

-- علت خرابی برای حالت‌هایی که در V2 علت نداشتند
INSERT INTO failure_causes (id, mode_id, code, name) VALUES
(21, 3, 'IMG-03-C1', 'خرابی هارددیسک'),
(22, 6, 'MON-03-C1', 'فرسودگی کانکتور سنسور'),
(23, 9, 'RES-03-C1', 'سوختن موتور کمپرسور'),
(24, 11, 'LAB-02-C1', 'گرفتگی مسیر نمونه'),
(25, 13, 'STR-02-C1', 'خرابی واشر درب اتوکلاو');

-- تجهیزات بیشتر (کد = پیشوند دسته + شماره دنباله)
INSERT INTO equipment (id, code, name, category_id, manufacturer_id, model, serial_no, udi, location_id, responsible_user_id, status, purchase_date, warranty_end) VALUES
(6, 'RES-0006', 'ونتیلاتور ICU دوم', 4, 1, 'Hamilton C6', 'HM-2024-0205', NULL, 3, 1, 'ACTIVE', '2024-07-01', '2027-07-01'),
(7, 'MON-0007', 'مانیتور علائم حیاتی CCU', 3, 2, 'IntelliVue MX450', 'PH-2023-1102', NULL, 4, 2, 'ACTIVE', '2023-09-15', '2026-09-15'),
(8, 'IMG-0008', 'دستگاه سونوگرافی', 2, 4, 'Logiq P9', 'GE-2022-0451', NULL, 6, 1, 'ACTIVE', '2022-11-20', '2025-11-20'),
(9, 'LAB-0009', 'آنالایزر بیوشیمی', 5, 6, 'BS-240', 'MR-2023-0773', NULL, 7, 3, 'ACTIVE', '2023-04-10', '2026-04-10'),
(10, 'STR-0010', 'اتوکلاو استریل مرکزی', 6, 8, 'HS66', 'GT-2021-0098', NULL, 10, 2, 'IN_REPAIR', '2021-08-25', NULL),
(11, 'GAS-0011', 'سیستم گاز طبی مرکزی', 7, 5, 'Medical Gas Plant', 'DR-2020-0012', NULL, 1, 1, 'ACTIVE', '2020-05-05', NULL),
(12, 'RES-0012', 'دستگاه بیهوشی اتاق عمل', 4, 5, 'Fabius Plus', 'DR-2022-0330', NULL, 5, 1, 'ACTIVE', '2022-06-18', '2025-06-18'),
(13, 'MON-0013', 'الکتروکاردیوگراف اورژانس', 3, 6, 'BeneHeart R12', 'MR-2024-0519', NULL, 8, 2, 'RESERVED', '2024-02-14', '2027-02-14');

-- سابقه وضعیت تجهیزات جدید
INSERT INTO equipment_status_history (id, equipment_id, status, changed_by, changed_at, note) VALUES
(2, 6, 'ACTIVE', 1, TIMESTAMPADD(DAY, -180, CURRENT_TIMESTAMP), 'نصب و راه‌اندازی در ICU'),
(3, 7, 'ACTIVE', 1, TIMESTAMPADD(DAY, -150, CURRENT_TIMESTAMP), 'نصب در CCU'),
(4, 8, 'ACTIVE', 1, TIMESTAMPADD(DAY, -140, CURRENT_TIMESTAMP), 'تحویل به بخش تصویربرداری'),
(5, 9, 'ACTIVE', 3, TIMESTAMPADD(DAY, -120, CURRENT_TIMESTAMP), 'راه‌اندازی در آزمایشگاه'),
(6, 10, 'IN_REPAIR', 2, TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), 'عدم رسیدن به دمای استریل؛ از سرویس خارج شد'),
(7, 11, 'ACTIVE', 1, TIMESTAMPADD(DAY, -100, CURRENT_TIMESTAMP), 'بازرسی سالانه گاز طبی انجام شد'),
(8, 12, 'ACTIVE', 1, TIMESTAMPADD(DAY, -90, CURRENT_TIMESTAMP), 'تحویل به اتاق عمل'),
(9, 13, 'RESERVED', 2, TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), 'به‌عنوان دستگاه جایگزین اورژانس نگه داشته شد');

-- اسناد تجهیزات
INSERT INTO equipment_documents (id, equipment_id, doc_type, file_path, expiry_date) VALUES
(1, 1, 'دفترچه راهنمای کاربری', 'sample-docs/hamilton-c1-manual.pdf', NULL),
(2, 3, 'گواهی کالیبراسیون', 'sample-docs/ct-calibration-cert.pdf', CAST(TIMESTAMPADD(DAY, 90, CURRENT_DATE) AS DATE)),
(3, 6, 'دفترچه راهنمای کاربری', 'sample-docs/hamilton-c6-manual.pdf', NULL),
(4, 9, 'قرارداد سرویس', 'sample-docs/analyzer-service-contract.pdf', CAST(TIMESTAMPADD(DAY, 200, CURRENT_DATE) AS DATE)),
(5, 10, 'گزارش بازرسی ایمنی', 'sample-docs/autoclave-safety-report.pdf', CAST(TIMESTAMPADD(DAY, -30, CURRENT_DATE) AS DATE));

-- درخواست‌های تعمیر بیشتر
INSERT INTO repair_requests (id, request_no, equipment_id, requester_id, supervisor_id, system_id, mode_id, cause_id, severity, description, status, rejection_reason, created_at) VALUES
(3, 'REQ-0003', 10, 7, 1, 5, 12, 15, 'FULL_STOP', 'اتوکلاو به دمای استریل نمی‌رسد و چرخه متوقف می‌شود.', 'CONVERTED', NULL, TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP)),
(4, 'REQ-0004', 9, 4, 1, 4, 10, 13, 'DEGRADED', 'نتایج کنترل کیفی آنالایزر از محدوده خارج شده است.', 'TRIAGE', NULL, TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP)),
(5, 'REQ-0005', 13, 7, 1, 2, 5, 7, 'TOLERABLE', 'آلارم کاذب گاه‌به‌گاه در الکتروکاردیوگراف اورژانس.', 'NEW', NULL, CURRENT_TIMESTAMP),
(6, 'REQ-0006', 3, 4, 1, 1, 1, 1, 'DEGRADED', 'افت کیفیت تصویر سی‌تی در برش‌های نازک.', 'REJECTED', 'در قرارداد سرویس شرکت نماینده پیگیری می‌شود.', TIMESTAMPADD(DAY, -20, CURRENT_TIMESTAMP));

-- برنامه‌های PM (یکی سررسیدگذشته برای دیدن هشدار داشبورد)
INSERT INTO pm_plans (id, equipment_id, category_id, interval_type, interval_value, next_due_date, is_active) VALUES
(2, 2, 3, 'TIME', 180, CAST(TIMESTAMPADD(DAY, 15, CURRENT_DATE) AS DATE), TRUE),
(3, 3, 2, 'TIME', 90, CAST(TIMESTAMPADD(DAY, -5, CURRENT_DATE) AS DATE), TRUE),
(4, 10, 6, 'TIME', 30, CAST(TIMESTAMPADD(DAY, 7, CURRENT_DATE) AS DATE), TRUE),
(5, 9, 5, 'TIME', 90, CAST(TIMESTAMPADD(DAY, 45, CURRENT_DATE) AS DATE), TRUE),
(6, 12, 4, 'TIME', 180, CAST(TIMESTAMPADD(DAY, 60, CURRENT_DATE) AS DATE), TRUE);

-- دستورهای کار: تعمیر، PM، کالیبراسیون و بازرسی در وضعیت‌های مختلف
INSERT INTO work_orders (id, wo_no, equipment_id, request_id, pm_plan_id, type, assigned_to, supervisor_id, failure_mode_id, failure_cause_id, priority, status, downtime_hours, labor_hours, opened_at, closed_at, completed_at, completion_notes) VALUES
(2, 'WO-0002', 10, 3, NULL, 'REPAIR', 2, 1, 12, 15, 'HIGH', 'IN_PROGRESS', NULL, NULL, TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), NULL, NULL, NULL),
(3, 'WO-0003', 1, NULL, 1, 'PM', 3, 1, NULL, NULL, 'MEDIUM', 'DONE', 0, 2, TIMESTAMPADD(DAY, -11, CURRENT_TIMESTAMP), NULL, TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'سرویس دوره‌ای ۹۰ روزه کامل انجام شد؛ فیلتر تنفسی تعویض شد.'),
(4, 'WO-0004', 3, NULL, NULL, 'REPAIR', 6, 1, 2, 3, 'URGENT', 'CLOSED', 5, 4, TIMESTAMPADD(DAY, -42, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -40, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -40, CURRENT_TIMESTAMP), 'منبع تغذیه تعویض و دستگاه تست شد.'),
(5, 'WO-0005', 2, NULL, 2, 'PM', 2, 1, NULL, NULL, 'MEDIUM', 'DONE', 0, 1.5, TIMESTAMPADD(DAY, -21, CURRENT_TIMESTAMP), NULL, TIMESTAMPADD(DAY, -20, CURRENT_TIMESTAMP), 'سرویس دوره‌ای مانیتور انجام شد.'),
(6, 'WO-0006', 9, 4, NULL, 'CALIBRATION', 3, 1, 10, 13, 'MEDIUM', 'ASSIGNED', NULL, NULL, TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), NULL, NULL, NULL),
(7, 'WO-0007', 4, NULL, NULL, 'INSPECTION', 6, 1, NULL, NULL, 'LOW', 'NEW', NULL, NULL, CURRENT_TIMESTAMP, NULL, NULL, NULL);

-- چک‌لیست دستورهای کار
INSERT INTO work_order_checklist_items (id, work_order_id, title, is_done, done_by, done_at) VALUES
(4, 2, 'بررسی المنت حرارتی و سنسور دما', TRUE, 2, TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP)),
(5, 2, 'تعویض المنت معیوب', FALSE, NULL, NULL),
(6, 2, 'تست چرخه استریل و تحویل به بخش', FALSE, NULL, NULL),
(7, 3, 'تعویض فیلتر تنفسی', TRUE, 3, TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP)),
(8, 3, 'تست آلارم‌ها و باتری', TRUE, 3, TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP)),
(9, 6, 'اجرای کنترل کیفی سه‌سطحی', FALSE, NULL, NULL);

-- کالیبراسیون‌ها (سبز، زرد و یکی سررسیدگذشته)
INSERT INTO calibrations (id, equipment_id, work_order_id, performed_at, next_due_date, result, measured_value, tolerance) VALUES
(2, 2, 5, TIMESTAMPADD(DAY, -20, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 160, CURRENT_DATE) AS DATE), 'GREEN', 'SpO2: 98%', '±2%'),
(3, 9, NULL, TIMESTAMPADD(DAY, -70, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, 20, CURRENT_DATE) AS DATE), 'YELLOW', 'گلوکز: 102 mg/dL', '±5%'),
(4, 13, NULL, TIMESTAMPADD(DAY, -190, CURRENT_TIMESTAMP), CAST(TIMESTAMPADD(DAY, -10, CURRENT_DATE) AS DATE), 'GREEN', '1 mV', '±5%');

-- ارزیابی ریسک
INSERT INTO risk_assessments (id, equipment_id, risk_score, risk_class, aem_decision, assessed_by, assessed_at) VALUES
(2, 3, 70, 'HIGH', 'FULL_PM', 1, TIMESTAMPADD(DAY, -30, CURRENT_TIMESTAMP)),
(3, 10, 60, 'MEDIUM', 'FULL_PM', 1, TIMESTAMPADD(DAY, -15, CURRENT_TIMESTAMP)),
(4, 2, 40, 'MEDIUM', 'ALTERNATIVE', 1, TIMESTAMPADD(DAY, -15, CURRENT_TIMESTAMP));

-- قطعات انبار (دو قلم زیر حداقل موجودی)
INSERT INTO parts (id, code, name, unit, min_stock, current_stock) VALUES
(3, 'PRT-0003', 'المنت حرارتی اتوکلاو', 'عدد', 2, 1),
(4, 'PRT-0004', 'کابل بیمار ECG', 'عدد', 2, 4),
(5, 'PRT-0005', 'فیلتر هوای ونتیلاتور', 'عدد', 4, 9),
(6, 'PRT-0006', 'باتری مانیتور علائم حیاتی', 'عدد', 1, 0);

-- قطعات مصرفی دستور کار و گردش انبار
INSERT INTO work_order_parts (id, work_order_id, part_id, qty, unit_price) VALUES
(1, 1, 1, 1, 4500000),
(2, 2, 3, 1, 12000000);

INSERT INTO inventory_transactions (id, part_id, work_order_id, type, qty, created_by, created_at) VALUES
(1, 3, NULL, 'PURCHASE', 2, 1, TIMESTAMPADD(DAY, -60, CURRENT_TIMESTAMP)),
(2, 1, 1, 'CONSUME', -1, 2, CURRENT_TIMESTAMP),
(3, 4, NULL, 'PURCHASE', 4, 1, TIMESTAMPADD(DAY, -30, CURRENT_TIMESTAMP));

-- قراردادهای سرویس و تجهیزات تحت پوشش
INSERT INTO service_contracts (id, contract_no, vendor_name, start_date, end_date, amount) VALUES
(1, 'CON-1404-001', 'شرکت نماینده سی‌تی‌اسکن', CAST(TIMESTAMPADD(DAY, -200, CURRENT_DATE) AS DATE), CAST(TIMESTAMPADD(DAY, 165, CURRENT_DATE) AS DATE), 850000000),
(2, 'CON-1404-002', 'شرکت تجهیزات تنفسی', CAST(TIMESTAMPADD(DAY, -100, CURRENT_DATE) AS DATE), CAST(TIMESTAMPADD(DAY, 265, CURRENT_DATE) AS DATE), 320000000);

INSERT INTO service_contract_equipment (contract_id, equipment_id, cover_from, cover_to) VALUES
(1, 3, CAST(TIMESTAMPADD(DAY, -200, CURRENT_DATE) AS DATE), CAST(TIMESTAMPADD(DAY, 165, CURRENT_DATE) AS DATE)),
(2, 1, CAST(TIMESTAMPADD(DAY, -100, CURRENT_DATE) AS DATE), CAST(TIMESTAMPADD(DAY, 265, CURRENT_DATE) AS DATE)),
(2, 6, CAST(TIMESTAMPADD(DAY, -100, CURRENT_DATE) AS DATE), CAST(TIMESTAMPADD(DAY, 265, CURRENT_DATE) AS DATE));

-- فراخوان ایمنی سازنده
INSERT INTO recalls (id, reference_no, manufacturer_id, model, title, severity, issued_at, source) VALUES
(1, 'REC-2026-014', 2, 'IntelliVue MX750', 'به‌روزرسانی نرم‌افزار ماژول SpO2 مانیتور', 'MEDIUM', TIMESTAMPADD(DAY, -12, CURRENT_TIMESTAMP), 'اطلاعیه سازنده');

INSERT INTO recall_equipment (id, recall_id, equipment_id, action_status, work_order_id) VALUES
(1, 1, 2, 'REVIEWED', NULL);

-- دستگاه جایگزین برای مانیتور در حال تعمیر
INSERT INTO loaner_assignments (id, broken_equipment_id, loaner_equipment_id, work_order_id, assigned_at, returned_at) VALUES
(1, 2, 13, 1, CURRENT_TIMESTAMP, NULL);

-- اعلام اشکالات نمونه (یکی پاسخ‌داده‌شده، یکی جدید)
INSERT INTO bug_reports (id, title, section, description, severity, status, reporter_id, created_at, updated_at) VALUES
(1, 'کندی جست‌وجوی تجهیزات', 'تجهیزات', 'جست‌وجو با تایپ فارسی چند ثانیه طول می‌کشد.', 'MEDIUM', 'ANSWERED', 4, TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP)),
(2, 'نمایش نادرست تاریخ سررسید PM', 'سرویس دوره‌ای', 'تاریخ سررسید یک برنامه PM یک روز جابه‌جا نمایش داده می‌شود.', 'HIGH', 'NEW', 7, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO bug_report_replies (id, bug_report_id, author_id, message, created_at) VALUES
(1, 1, 1, 'بررسی شد؛ ایندکس جست‌وجو اضافه شد و در نسخه بعدی سریع‌تر می‌شود.', TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP));

-- تنظیم دنباله‌ها پس از درج صریح شناسه‌ها
ALTER TABLE users ALTER COLUMN id RESTART WITH 8;
ALTER TABLE locations ALTER COLUMN id RESTART WITH 13;
ALTER TABLE manufacturers ALTER COLUMN id RESTART WITH 9;
ALTER TABLE equipment ALTER COLUMN id RESTART WITH 14;
ALTER TABLE equipment_documents ALTER COLUMN id RESTART WITH 6;
ALTER TABLE equipment_status_history ALTER COLUMN id RESTART WITH 10;
ALTER TABLE failure_causes ALTER COLUMN id RESTART WITH 26;
ALTER TABLE repair_requests ALTER COLUMN id RESTART WITH 7;
ALTER TABLE work_orders ALTER COLUMN id RESTART WITH 8;
ALTER TABLE work_order_checklist_items ALTER COLUMN id RESTART WITH 10;
ALTER TABLE pm_plans ALTER COLUMN id RESTART WITH 7;
ALTER TABLE calibrations ALTER COLUMN id RESTART WITH 5;
ALTER TABLE risk_assessments ALTER COLUMN id RESTART WITH 5;
ALTER TABLE parts ALTER COLUMN id RESTART WITH 7;
ALTER TABLE work_order_parts ALTER COLUMN id RESTART WITH 3;
ALTER TABLE inventory_transactions ALTER COLUMN id RESTART WITH 4;
ALTER TABLE service_contracts ALTER COLUMN id RESTART WITH 3;
ALTER TABLE recalls ALTER COLUMN id RESTART WITH 2;
ALTER TABLE recall_equipment ALTER COLUMN id RESTART WITH 2;
ALTER TABLE loaner_assignments ALTER COLUMN id RESTART WITH 2;
ALTER TABLE bug_reports ALTER COLUMN id RESTART WITH 3;
ALTER TABLE bug_report_replies ALTER COLUMN id RESTART WITH 2;

ALTER SEQUENCE equipment_seq RESTART WITH 14;
ALTER SEQUENCE repair_request_seq RESTART WITH 7;
ALTER SEQUENCE work_order_seq RESTART WITH 8;
