"""بک‌اند پایتون نگهدار سلامت؛ نقشه بسته:

- app.main: نقطه ورود (uvicorn app.main:app) و ساخت برنامه FastAPI
- app.core: تنظیمات (config)، خطاها، امنیت/JWT
- app.api: لایه HTTP — روترها، اسکیماهای ورودی، وابستگی‌های احراز هویت
- app.services: منطق کسب‌وکار (آینه سرویس‌های جاوا) روی PostgreSQL
- app.domain: قوانین خالص دامنه، بدون دیتابیس و وب
- app.assistant: تفسیر فرمان فارسی چت (قانون‌محور و LLM)
- app.analytics: آمار و پیش‌بینی خرابی (توابع خالص)
- app.voice: تبدیل گفتار فارسی به متن، آفلاین (faster-whisper)
- app.infrastructure: اتصال دیتابیس و زمان‌بند روزانه PM
"""
