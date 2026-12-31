# بک‌اند کامل نگهدار سلامت (پایتون)

این سرویس آینه مستقل بک‌اند جاوا است: **همه روتین‌های بک‌اند جاوا را دارد**،
مستقیم با همان دیتابیس PostgreSQL کار می‌کند و هیچ وابستگی به جاوا ندارد.
علاوه بر آن، تحلیل و پیش‌بینی فاز کامل (MTBF، پارتو، امتیاز ریسک) را هم دارد.

یعنی به‌جای بک‌اند اسپرینگ می‌توان همین سرویس را بالا آورد و فرانت‌اند
ری‌اکت با همان مسیرها (`/api/...`) با آن حرف می‌زند؛ توکن JWT هم با جاوا
سازگار است (HS256، همان راز، انقضای ۸ ساعت) — توکن صادرشده از یکی، در
دیگری معتبر است.

## اجرا

### محلی

```bash
cd ai-service
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
uvicorn app.main:app --reload
```

یا بدون uvicorn در خط فرمان: `python -m app` (روی پورت ۸۰۰۰، بدون
بارگذاری خودکار).

سرویس روی `http://localhost:8000` بالا می‌آید و مستندات تعاملی در
`http://localhost:8000/docs` است. اگر دیتابیس روی آدرس دیگری است،
متغیر محیطی `DATABASE_URL` را بگذارید (پیش‌فرض
`postgresql://negahdar:negahdar@localhost:5432/negahdar`).

### با داکر

سرویس چهارم در `docker-compose.yml` ریشه مخزن است:

```bash
docker compose up ai-service --build
```

## ساختار بسته

```
app/
  main.py            نقطه ورود؛ ساخت برنامه (uvicorn app.main:app)
  __main__.py        اجرای مستقیم: python -m app
  core/              تنظیمات (config — تنها خواننده متغیرهای محیطی)،
                     خطاها (errors)، امنیت و JWT (security)
  api/               لایه HTTP: routers/ (هر حوزه یک فایل)،
                     schemas (ورودی‌ها)، deps (احراز هویت درخواست)
  services/          منطق کسب‌وکار روی PostgreSQL؛ آینه سرویس‌های جاوا
  domain/rules.py    قوانین خالص دامنه، بدون دیتابیس و وب
  assistant/         تفسیر فرمان فارسی چت: command_parser (قانون‌محور)
                     و llm (چت OpenAI با ابزار)
  analytics/stats.py آمار و پیش‌بینی خرابی: MTBF، پارتو، امتیاز ریسک
  voice/             فرمان صوتی آفلاین (transcription با faster-whisper)
  infrastructure/    اتصال دیتابیس (db) و زمان‌بند روزانه PM (scheduler)
tests/               تست‌های assert ساده، بدون pytest و بدون دیتابیس
pyproject.toml       تعریف بسته و تنظیمات ruff
```

جهت وابستگی از بیرون به درون است: `api` به `services` و `assistant`
و `analytics` و `voice` تکیه می‌کند؛ `services` به `domain` و
`infrastructure` و `core`؛ و `domain` و `analytics` به هیچ لایه‌ای
وابسته نیستند تا خالص و جدا تست شوند.

## Endpointها

همه مسیرها دقیقاً معادل جاوا هستند و پشت JWT محافظت می‌شوند (به‌جز ورود
و endpointهای تحلیل). پیام‌های خطا فارسی و با همان وضعیت‌های جاوا است
(404 یافت نشد، 409 تعارض، 400 نامعتبر، 401 توکن نامعتبر، 403 دسترسی،
423 قفل حساب).

| مسیر | توضیح |
|---|---|
| `POST /api/auth/login` (و `POST /auth/login`) | ورود با نام کاربری و رمز (BCrypt)؛ صدور JWT |
| `POST /api/auth/logout` | خروج؛ ابطال توکن جاری |
| `PATCH /api/auth/change-password` | تغییر رمز خودم (رمز قدیمی لازم است) |
| `GET /api/equipment` ،`GET /api/equipment/search?q=` | لیست و جستجو (کد، نام، سریال، مدل) |
| `GET /api/equipment/{id}` ،`GET /api/equipment/{id}/complete-record` | یکی و پرونده کامل تجهیز |
| `POST /api/equipment` ،`PUT /api/equipment/{id}` ،`DELETE /api/equipment/{id}` | ثبت (کد خودکار)، ویرایش، حذف |
| `GET /api/repair-requests` ،`POST /api/repair-requests` | لیست و ثبت درخواست تعمیر |
| `GET /api/repair-requests/{id}` | گرفتن یکی |
| `POST /api/repair-requests/{id}/convert` | تبدیل به دستور کار |
| `POST /api/repair-requests/{id}/reject` | رد کردن با دلیل |
| `GET /api/work-orders?equipmentId=&status=` | لیست با فیلتر |
| `GET /api/work-orders/{id}` | گرفتن یکی |
| `PATCH /api/work-orders/{id}/status` | تغییر وضعیت (فقط گذرهای مجاز) |
| `POST /api/work-orders/{id}/complete` | ثبت تکمیل (ساعت کار، تاریخ، دلیل تاخیر، یادداشت) |
| `GET /api/pm-plans?from=&to=` | لیست برنامه‌ها (مرتب بر اساس سررسید) |
| `POST /api/pm-plans/generate-due-work-orders` | ساخت دستور کارهای سررسیدشده (بدون تکرار) |
| `GET /api/failure-catalog/systems` | سیستم‌ها با حالت‌ها و علت‌های تو در تو |
| `GET /api/reports/accreditation` ،`GET /api/reports/accreditation.csv` | بسته اعتباربخشی و CSV آن (با BOM) |
| `GET /api/dashboard/stats` | آمار داشبورد |
| `GET /api/users` ،`GET /api/users/roles` ،`GET /api/users/{id}` | لیست، نقش‌ها، گرفتن یکی (فقط مدیر سیستم) |
| `POST /api/users` ،`PATCH /api/users/{id}` ،`PATCH /api/users/{id}/active` | ایجاد، ویرایش، فعال/غیرفعال (فقط مدیر) |
| `POST /api/users/{id}/reset-password` ،`DELETE /api/users/{id}` | بازنشانی رمز و حذف (فقط مدیر) |
| `POST /api/assistant/chat` (و `POST /chat`) | چت دستیار؛ مفسر فارسی، مثل جاوا |
| `POST /api/assistant/parse-command` | تفسیر فرمان فارسی چت (intent + موجودیت‌ها) برای بک‌اند جاوا؛ بدون دیتابیس و بدون اجرا — اعتبارسنجی و اجرای تراکنشی در جاوا می‌ماند و اگر این سرویس خاموش باشد مفسر جاوا جایگزین می‌شود |
| `GET /health` | سلامت سرویس |
| `GET /stats/mtbf` | MTBF و تعداد خرابی هر تجهیز |
| `GET /stats/pareto` | علت‌های خرابی، ۱۰ مورد اول با سهم درصد |
| `GET /predict/next-service/{equipment_id}` | سرویس بعدی، عقب‌افتادگی و امتیاز ریسک |
| `GET /equipment/{equipment_id}/history` | سوابق یک تجهیز (تعداد بر اساس وضعیت + ۵ مورد آخر) |

| `GET /api/assistant/voice-status` | وضعیت تبدیل صدای آفلاین (مدل محلی آماده است یا نه) |
| `POST /api/assistant/transcribe` | تبدیل صدای ضبط‌شده در مرورگر به متن فارسی با مدل محلی faster-whisper، بدون اینترنت هنگام استفاده؛ با توکن JWT کاربر (فقط امضا/انقضا، بدون دیتابیس) |

## فرمان صوتی آفلاین (بدون اینترنت)

در صفحه «دستیار چتی» دو حالت فرمان صوتی هست: «مرورگر» (تشخیص صدای
مرورگر، معمولاً نیازمند اینترنت) و «آفلاین محلی» (ضبط در مرورگر و
تبدیل با مدل محلی روی همین سرور). متن هر دو قبل از اجرا در کادر چت
نوشته می‌شود تا کاربر بررسی و اصلاح کند.

فعال‌سازی آفلاین روی سیستم محلی:

```bash
cd ai-service
.venv\Scripts\activate
pip install -r requirements-voice.txt
uvicorn app.main:app --port 8000
```

بار اول که فرمان صوتی آفلاین استفاده شود، مدل Whisper (پیش‌فرض `small`)
یک بار دانلود می‌شود؛ بعد از آن استفاده کاملاً آفلاین است. مدل و تنظیم‌ها
با متغیر محیطی عوض می‌شوند: `WHISPER_MODEL` (مثلاً `base` سریع‌تر و
کم‌دقت‌تر، `medium` دقیق‌تر و سنگین‌تر)، `WHISPER_DEVICE` (`cpu`/`cuda`)،
`WHISPER_COMPUTE_TYPE` (پیش‌فرض `int8`) و `WHISPER_MODEL_DIR` (پوشه مدل).
در Docker این وابستگی نصب است و مدل در volume به نام `whisper-models`
نگه داشته می‌شود. اگر بسته یا مدل نباشد، بقیه برنامه و چت تایپی/مرورگری
بدون مشکل کار می‌کنند و رابط کاربری دلیل آماده نبودن آفلاین را نشان می‌دهد.

نکته‌ها:
- `GET /api/users/{id}` در جاوا نیست و به درخواست تسک اضافه شده است.
- زمان‌بند روزانه جاوا (ساخت دستور کار PM هر روز ساعت ۶ صبح) اینجا هم هست؛
  با یک نخ پس‌زمینه در راه‌اندازی سرویس.
- چت، صدور دستور کار را با شدت درست (`TOLERABLE`) انجام می‌دهد.
- تفسیر فرمان (`app/assistant/command_parser.py`) مستقل از ترتیب کلمات است:
  «ونتیلاتور ICU رو حکم کار بزن براش» و «بزن یه دستور کار واسه
  ونتیلاتور ICU» هر دو فهمیده می‌شوند.

## امنیت — هشدار JWT

راز JWT از متغیر محیطی `JWT_SECRET` خوانده می‌شود؛ اگر نباشد، همان مقدار
پیش‌فرض توسعه جاوا استفاده می‌شود (در `app/core/config.py` — دقیقاً همان رشته‌ای
که در `JwtService` جاوا است، تا توکن‌ها بین دو بک‌اند جابه‌جا شوند).

**در پروداکشن حتماً `JWT_SECRET` را با یک راز تصادفی حداقل ۳۲ کاراکتری
جایگزین کنید** و مقدار پیش‌فرض را از کد بردارید؛ هر کس راز پیش‌فرض را
بداند می‌تواند توکن جعلی بسازد.

## تست

منطق خالص (`app/domain/rules.py` و `app/analytics/stats.py`) بدون دیتابیس و بدون pytest
تست می‌شود؛ تست JWT و BCrypt فقط وقتی اجرا می‌شود که `pyjwt` و `bcrypt`
نصب باشند:

```bash
python3 tests/test_stats.py
python3 tests/test_routines.py
python3 tests/test_command_parser.py
python3 tests/test_speech.py
python3 tests/test_api_contract.py
```

تست آخر قرارداد بیرونی API را قفل می‌کند: مسیرهای کلیدی، سلامت،
تفسیر فرمان (مسیری که جاوا صدا می‌زند) و پیش‌بینی خطر خرابی — بدون
دیتابیس. مرتب‌بودن importها و خطاهای ساده با `ruff check app tests`
سنجیده می‌شود (تنظیمات در `pyproject.toml`).

## نقشه راه

1. **مدل scikit-learn**: پیش‌بینی خرابی از روی سوابق (سن تجهیز، سابقه خرابی،
   فاصله سرویس‌ها)؛ داده آموزشی همان جدول‌های `work_orders` و `pm_plans` است.
2. **RAG روی دفترچه‌های راهنما**: راهنمای قدم‌به‌قدم تعمیر با استناد به دفترچه
   هر تجهیز و سوابق تعمیرات مشابه.
3. ماژول‌های `contract` و `inventory` در جاوا هیچ endpointای ندارند؛ اگر
   برایشان روت خواسته شد، جدول‌هایشان در دیتابیس آماده است.
