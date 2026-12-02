# نگهدار سلامت — Backend (Milestone 1)

بک‌اند سامانه نگهداشت تجهیزات بیمارستانی (CMMS) — جاوا ۲۵، Spring Boot 4.0.0،
Maven، PostgreSQL 16، Spring Data JPA و Flyway. بدون احراز هویت (مایل‌استون ۲).

## اجرا

```bash
# دیتابیس (پیش‌فرض: negahdar / negahdar / negahdar روی localhost:5432)
createdb negahdar

# با متغیرهای محیطی دلخواه هم می‌شود:
# SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD

mvn spring-boot:run
# یا با داکر:
docker build -t negahdar-salamat-backend .
docker run -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/negahdar \
  -e SPRING_DATASOURCE_USERNAME=negahdar \
  -e SPRING_DATASOURCE_PASSWORD=negahdar \
  negahdar-salamat-backend
```

سرور روی پورت `8080` بالا می‌آید. Flyway هنگام استارت، `V1__schema.sql`
(۲۵ جدول + دنباله‌ها) و `V2__seed.sql` (داده نمونه بیمارستانی) را اجرا می‌کند.
`ddl-auto=validate` است؛ اسکیما فقط از Flyway ساخته می‌شود.

## API (پیشوند `/api`)

| متد | مسیر | توضیح |
|---|---|---|
| GET | /api/equipment/search?q= | جستجو در کد، نام، سریال و مدل |
| GET | /api/equipment/{id} | یک تجهیز |
| GET | /api/equipment/{id}/complete-record | پرونده کامل تجهیز |
| GET | /api/equipment | لیست تجهیزات |
| POST | /api/equipment | ساخت تجهیز (کد خودکار، مثل MED-0001) |
| PUT | /api/equipment/{id} | ویرایش تجهیز |
| DELETE | /api/equipment/{id} | حذف؛ اگر دستور کار داشته باشد 409 |
| POST | /api/repair-requests | ثبت درخواست تعمیر |
| GET | /api/repair-requests | لیست درخواست‌ها |
| GET | /api/repair-requests/{id} | یک درخواست |
| POST | /api/repair-requests/{id}/convert | تبدیل به دستور کار تعمیر |
| POST | /api/repair-requests/{id}/reject | رد با دلیل |
| GET | /api/work-orders?equipmentId=&status= | لیست دستور کارها با فیلتر |
| GET | /api/work-orders/{id} | یک دستور کار |
| PATCH | /api/work-orders/{id}/status | تغییر وضعیت (با اعتبارسنجی گذر) |
| GET | /api/failure-catalog/systems | کاتالوگ خرابی تو در تو |

خطاها یکدست برمی‌گردند: `{message, timestamp}` — 404 یافت نشد، 400 اعتبارسنجی/گذر
نامعتبر، 409 تعارض (مثل حذف تجهیز دارای دستور کار).

CORS برای `http://localhost:5173` و `http://localhost:3000` باز است.

## تست

```bash
mvn test   # فقط تست لود کانتکست اسپرینگ (نیاز به PostgreSQL در دسترس دارد)
```
