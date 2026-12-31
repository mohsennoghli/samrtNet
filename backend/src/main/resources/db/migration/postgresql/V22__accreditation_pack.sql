-- گام ۱۷: بسته اسناد اعتباربخشی. نام بیمارستان و واحد روی سربرگ
-- گزارش/اکسل/PDF از این تنظیم تک‌سطری خوانده می‌شود و سرپرست نت و
-- مدیر بیمارستان (مجوز report:manage) ویرایشش می‌کنند. در
-- PostgreSQL داده نمونه کالیبراسیون ساخته نمی‌شود؛ فقط تنظیم اولیه
-- با نام جایگزین ساخته می‌شود تا از صفحه گزارش ویرایش شود.
CREATE TABLE accreditation_settings (
    id BIGINT PRIMARY KEY,
    hospital_name VARCHAR(200) NOT NULL,
    unit_name VARCHAR(200) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO accreditation_settings (id, hospital_name, unit_name)
VALUES (1, 'نام بیمارستان (ویرایش شود)', 'واحد مهندسی پزشکی');

UPDATE roles
SET permissions = REPLACE(permissions, ']', ',"report:manage"]')
WHERE name IN ('سرپرست نت', 'مدیر بیمارستان')
  AND permissions IS NOT NULL
  AND LENGTH(permissions) > 2
  AND permissions NOT LIKE '%report:manage%';
