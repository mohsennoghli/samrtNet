"""تنظیمات سرویس؛ تنها جایی که متغیرهای محیطی خوانده می‌شوند.

مقادیر ثابت هنگام ایمپورت خوانده می‌شوند (مثل قبل)؛ کلید و مدل OpenAI
عمداً هنگام هر تماس خوانده می‌شوند تا رفتار قبلی llm عوض نشود.
هیچ راز واقعی اینجا نیست: مقدار پیش‌فرض JWT همان راز توسعه جاوا است
(فقط توسعه — در تولید حتماً JWT_SECRET واقعی با حداقل ۳۲ کاراکتر
تصادفی گذاشته شود) و نشانی پیش‌فرض دیتابیس هم محلی است.
"""

import os

# --- دیتابیس (PostgreSQL برنامه اصلی) ---
DATABASE_URL = os.environ.get(
    "DATABASE_URL",
    "postgresql://negahdar:negahdar@localhost:5432/negahdar",
)

# --- احراز هویت ---
# مقدار پیش‌فرض توسعه؛ از JwtService جاوا برداشته شده (همان رشته) تا
# توکن‌های دو بک‌اند جابه‌جا شوند و هرگز نباید در تولید استفاده شود.
DEV_DEFAULT_SECRET = "dev-only-change-me-in-production-0123456789abcdef"
JWT_SECRET = os.environ.get("JWT_SECRET", DEV_DEFAULT_SECRET)

# --- فرمان صوتی آفلاین (faster-whisper) ---
WHISPER_MODEL = os.environ.get("WHISPER_MODEL", "small")
WHISPER_DEVICE = os.environ.get("WHISPER_DEVICE", "cpu")
WHISPER_COMPUTE_TYPE = os.environ.get("WHISPER_COMPUTE_TYPE", "int8")
WHISPER_MODEL_DIR = os.environ.get("WHISPER_MODEL_DIR") or None


def openai_api_key() -> str:
    """کلید OpenAI؛ خالی یعنی چت فقط با مفسر قانون‌محور کار می‌کند."""
    return os.environ.get("OPENAI_API_KEY", "").strip()


def openai_model() -> str:
    return os.environ.get("OPENAI_MODEL", "gpt-4o-mini").strip() or "gpt-4o-mini"
