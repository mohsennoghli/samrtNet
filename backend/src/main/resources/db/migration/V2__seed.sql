-- نگهدار سلامت — داده‌های نمونه بیمارستانی (Milestone 1)
-- شناسه‌ها صریح درج شده‌اند تا ارجاع‌ها قطعی باشند؛ در پایان، دنباله‌ها تنظیم می‌شوند.

-- نقش‌ها
INSERT INTO roles (id, name, permissions) VALUES
(1, 'مدیر سیستم', '["*"]'),
(2, 'سرپرست نت', '["equipment:write","work_order:manage","repair_request:triage","pm:manage"]'),
(3, 'تکنسین', '["work_order:execute","calibration:write"]'),
(4, 'درخواست‌کننده', '["repair_request:create"]'),
(5, 'مدیر بیمارستان', '["report:read","dashboard:read"]');

-- کاربران
INSERT INTO users (id, full_name, mobile, role_id, is_active) VALUES
(1, 'علی رضایی', '09120000001', 2, TRUE),   -- سرپرست نت
(2, 'محمد کریمی', '09120000002', 3, TRUE),  -- تکنسین
(3, 'سارا احمدی', '09120000003', 3, TRUE),  -- تکنسین
(4, 'مریم حسینی', '09120000004', 4, TRUE);  -- پرستار درخواست‌کننده (ICU)

-- مکان‌ها: ساختمان اصلی ← طبقه ۲ ← ICU ،CCU ، اتاق عمل، تصویربرداری
INSERT INTO locations (id, name, parent_id, type) VALUES
(1, 'ساختمان اصلی', NULL, 'BUILDING'),
(2, 'طبقه ۲', 1, 'FLOOR'),
(3, 'ICU', 2, 'WARD'),
(4, 'CCU', 2, 'WARD'),
(5, 'اتاق عمل', 2, 'ROOM'),
(6, 'تصویربرداری', 2, 'ROOM');

-- سازندگان
INSERT INTO manufacturers (id, name, country) VALUES
(1, 'Hamilton', 'سوئیس'),
(2, 'Philips', 'هلند'),
(3, 'Siemens', 'آلمان');

-- دسته‌بندی تجهیزات
INSERT INTO equipment_categories (id, code, name, parent_id) VALUES
(1, 'MED', 'تجهیزات پزشکی', NULL),
(2, 'IMG', 'تصویربرداری', 1),
(3, 'MON', 'مانیتورینگ', 1),
(4, 'RES', 'تنفسی و بیهوشی', 1),
(5, 'LAB', 'آزمایشگاه', 1),
(6, 'STR', 'استریل و اتاق عمل', 1),
(7, 'GAS', 'گاز طبی', 1),
(8, 'FAC', 'تأسیسات', NULL),
(9, 'AMB', 'آمبولانس', NULL);

-- تجهیزات
INSERT INTO equipment (id, code, name, category_id, manufacturer_id, model, serial_no, udi, location_id, responsible_user_id, status, purchase_date, warranty_end) VALUES
(1, 'MED-0001', 'ونتیلاتور ICU', 4, 1, 'Hamilton C1', 'HM-2024-0117', NULL, 3, 1, 'ACTIVE', '2024-03-15', '2027-03-15'),
(2, 'MED-0002', 'مانیتور علائم حیاتی', 3, 2, 'IntelliVue MX750', 'PH-2023-0842', NULL, 4, 2, 'ACTIVE', '2023-06-01', '2026-06-01'),
(3, 'MED-0003', 'دستگاه سی‌تی‌اسکن', 2, 3, 'Somatom go.All', 'SI-2022-0198', NULL, 6, 1, 'ACTIVE', '2022-09-10', '2025-09-10'),
(4, 'FAC-0001', 'چیلر مرکزی', 8, NULL, 'CH-500', 'FAC-2021-0031', NULL, 1, 1, 'ACTIVE', '2021-05-20', NULL),
(5, 'AMB-0001', 'آمبولانس', 9, NULL, 'Sprinter 519', 'AMB-2023-0007', NULL, 1, 2, 'ACTIVE', '2023-02-11', NULL);

-- سابقه وضعیت ونتیلاتور
INSERT INTO equipment_status_history (id, equipment_id, status, changed_by, changed_at, note) VALUES
(1, 1, 'ACTIVE', 1, CURRENT_TIMESTAMP, 'نصب و راه‌اندازی اولیه');

-- کاتالوگ خرابی (۶ سیستم پزشکی؛ هر حالت ۲ علت)
INSERT INTO failure_systems (id, code, name) VALUES
(1, 'IMG', 'تصویربرداری'),
(2, 'MON', 'مانیتورینگ'),
(3, 'RES', 'تنفسی و بیهوشی'),
(4, 'LAB', 'آزمایشگاه'),
(5, 'STR', 'استریل و اتاق عمل'),
(6, 'GAS', 'گاز طبی');

INSERT INTO failure_modes (id, system_id, code, name) VALUES
(1, 1, 'IMG-01', 'افت کیفیت تصویر'),
(2, 1, 'IMG-02', 'روشن نشدن دستگاه'),
(3, 1, 'IMG-03', 'خطای نرم‌افزاری'),
(4, 2, 'MON-01', 'عدم نمایش علائم حیاتی'),
(5, 2, 'MON-02', 'آلارم کاذب'),
(6, 2, 'MON-03', 'قطع اتصال سنسور'),
(7, 3, 'RES-01', 'نشتی مدار تنفسی'),
(8, 3, 'RES-02', 'خطای فشار دمی'),
(9, 3, 'RES-03', 'خرابی کمپرسور'),
(10, 4, 'LAB-01', 'خطای کالیبراسیون'),
(11, 4, 'LAB-02', 'عدم آماده‌به‌کاری'),
(12, 5, 'STR-01', 'عدم رسیدن به دمای استریل'),
(13, 5, 'STR-02', 'نشتی بخار'),
(14, 6, 'GAS-01', 'افت فشار گاز'),
(15, 6, 'GAS-02', 'نشتی خط گاز');

INSERT INTO failure_causes (id, mode_id, code, name) VALUES
(1, 1, 'IMG-01-C1', 'فرسودگی تیوب'),
(2, 1, 'IMG-01-C2', 'کثیفی دتکتور'),
(3, 2, 'IMG-02-C1', 'خرابی منبع تغذیه'),
(4, 2, 'IMG-02-C2', 'قطع برق ورودی'),
(5, 4, 'MON-01-C1', 'خرابی سنسور'),
(6, 4, 'MON-01-C2', 'قطع کابل بیمار'),
(7, 5, 'MON-02-C1', 'تنظیم نادرست حدود آلارم'),
(8, 5, 'MON-02-C2', 'نویز الکتریکی'),
(9, 7, 'RES-01-C1', 'پارگی لوله'),
(10, 7, 'RES-01-C2', 'شل بودن اتصالات'),
(11, 8, 'RES-02-C1', 'خرابی سنسور فشار'),
(12, 8, 'RES-02-C2', 'گرفتگی فیلتر'),
(13, 10, 'LAB-01-C1', 'اتمام محلول کالیبراسیون'),
(14, 10, 'LAB-01-C2', 'انقضای معرف'),
(15, 12, 'STR-01-C1', 'خرابی المنت حرارتی'),
(16, 12, 'STR-01-C2', 'خرابی سنسور دما'),
(17, 14, 'GAS-01-C1', 'اتمام سیلندر'),
(18, 14, 'GAS-01-C2', 'خرابی رگولاتور'),
(19, 15, 'GAS-02-C1', 'فرسودگی واشر'),
(20, 15, 'GAS-02-C2', 'ترک لوله');

-- درخواست‌های تعمیر
INSERT INTO repair_requests (id, request_no, equipment_id, requester_id, supervisor_id, system_id, mode_id, cause_id, severity, description, status, created_at) VALUES
(1, 'REQ-0001', 1, 4, 1, 3, 7, 9, 'DEGRADED', 'نشتی خفیف در مدار تنفسی ونتیلاتور؛ دستگاه هنوز کار می‌کند.', 'NEW', CURRENT_TIMESTAMP),
(2, 'REQ-0002', 2, 4, 1, 2, 4, 5, 'FULL_STOP', 'مانیتور علائم حیاتی هیچ سیگنالی نمایش نمی‌دهد.', 'CONVERTED', CURRENT_TIMESTAMP);

-- دستور کار حاصل از درخواست دوم
INSERT INTO work_orders (id, wo_no, equipment_id, request_id, type, assigned_to, supervisor_id, failure_mode_id, failure_cause_id, priority, status, opened_at) VALUES
(1, 'WO-0001', 2, 2, 'REPAIR', 2, 1, 4, 5, 'URGENT', 'IN_PROGRESS', CURRENT_TIMESTAMP);

INSERT INTO work_order_checklist_items (id, work_order_id, title, is_done) VALUES
(1, 1, 'بررسی کابل و اتصالات سنسور', TRUE),
(2, 1, 'تعویض سنسور معیوب', FALSE),
(3, 1, 'تست نهایی و تحویل به بخش', FALSE);

-- کالیبراسیون ونتیلاتور (سبز؛ سررسید بعدی ۶ ماه بعد)
INSERT INTO calibrations (id, equipment_id, work_order_id, performed_at, next_due_date, result, measured_value, tolerance) VALUES
(1, 1, NULL, CURRENT_TIMESTAMP, (CURRENT_DATE + INTERVAL '6 months')::date, 'GREEN', '500 ml', '±5%');

-- ارزیابی ریسک ونتیلاتور
INSERT INTO risk_assessments (id, equipment_id, risk_score, risk_class, aem_decision, assessed_by, assessed_at) VALUES
(1, 1, 85, 'HIGH', 'FULL_PM', 1, CURRENT_TIMESTAMP);

-- برنامه PM ونتیلاتور (سرویس دوره‌ای ۹۰ روزه)
INSERT INTO pm_plans (id, equipment_id, category_id, interval_type, interval_value, next_due_date, is_active) VALUES
(1, 1, 4, 'TIME', 90, (CURRENT_DATE + INTERVAL '30 days')::date, TRUE);

-- قطعات
INSERT INTO parts (id, code, name, unit, min_stock, current_stock) VALUES
(1, 'PRT-0001', 'سنسور SpO2', 'عدد', 2, 5),
(2, 'PRT-0002', 'فیلتر تنفسی', 'عدد', 5, 12);

-- تنظیم دنباله‌های IDENTITY پس از درج صریح شناسه‌ها
SELECT setval(pg_get_serial_sequence('roles', 'id'), (SELECT MAX(id) FROM roles));
SELECT setval(pg_get_serial_sequence('users', 'id'), (SELECT MAX(id) FROM users));
SELECT setval(pg_get_serial_sequence('locations', 'id'), (SELECT MAX(id) FROM locations));
SELECT setval(pg_get_serial_sequence('manufacturers', 'id'), (SELECT MAX(id) FROM manufacturers));
SELECT setval(pg_get_serial_sequence('equipment_categories', 'id'), (SELECT MAX(id) FROM equipment_categories));
SELECT setval(pg_get_serial_sequence('equipment', 'id'), (SELECT MAX(id) FROM equipment));
SELECT setval(pg_get_serial_sequence('equipment_status_history', 'id'), (SELECT MAX(id) FROM equipment_status_history));
SELECT setval(pg_get_serial_sequence('failure_systems', 'id'), (SELECT MAX(id) FROM failure_systems));
SELECT setval(pg_get_serial_sequence('failure_modes', 'id'), (SELECT MAX(id) FROM failure_modes));
SELECT setval(pg_get_serial_sequence('failure_causes', 'id'), (SELECT MAX(id) FROM failure_causes));
SELECT setval(pg_get_serial_sequence('repair_requests', 'id'), (SELECT MAX(id) FROM repair_requests));
SELECT setval(pg_get_serial_sequence('work_orders', 'id'), (SELECT MAX(id) FROM work_orders));
SELECT setval(pg_get_serial_sequence('work_order_checklist_items', 'id'), (SELECT MAX(id) FROM work_order_checklist_items));
SELECT setval(pg_get_serial_sequence('calibrations', 'id'), (SELECT MAX(id) FROM calibrations));
SELECT setval(pg_get_serial_sequence('risk_assessments', 'id'), (SELECT MAX(id) FROM risk_assessments));
SELECT setval(pg_get_serial_sequence('pm_plans', 'id'), (SELECT MAX(id) FROM pm_plans));
SELECT setval(pg_get_serial_sequence('parts', 'id'), (SELECT MAX(id) FROM parts));

-- دنباله‌های شماره‌گذاری: بعد از مقادیر سید
SELECT setval('equipment_seq', 5, true);       -- MED-0001..0003 ،FAC-0001 ،AMB-0001 مصرف شده
SELECT setval('repair_request_seq', 2, true);  -- REQ-0001 ،REQ-0002
SELECT setval('work_order_seq', 1, true);      -- WO-0001
