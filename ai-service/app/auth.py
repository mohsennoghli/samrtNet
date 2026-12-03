"""احراز هویت JWT؛ معادل JwtService و JwtAuthFilter جاوا.

قالب توکن دقیقاً مثل جاوا است: HS256، هدر {"alg": "HS256", "typ": "JWT"}،
ادعاها: sub شناسه کاربر (رشته)، username ،role نام نقش، ver نسخه توکن،
jti شناسه یکتا، iat و exp؛ اعتبار ۸ ساعت.
راز از متغیر محیطی JWT_SECRET خوانده می‌شود؛ اگر نباشد، همان مقدار
پیش‌فرض توسعه جاوا استفاده می‌شود (فقط برای توسعه — در تولید حتماً
JWT_SECRET واقعی با حداقل ۳۲ کاراکتر تصادفی گذاشته شود).
"""

import os
import time
import uuid
from dataclasses import dataclass
from datetime import datetime, timedelta

import bcrypt
import jwt

# مقدار پیش‌فرض توسعه؛ در زمان ساخت از JwtService جاوا برداشته شده است
# (همان رشته) و هرگز نباید در تولید استفاده شود.
DEV_DEFAULT_SECRET = "dev-only-change-me-in-production-0123456789abcdef"

JWT_SECRET = os.environ.get("JWT_SECRET") or DEV_DEFAULT_SECRET
TOKEN_TTL_SECONDS = 8 * 60 * 60

# قفل حساب پس از ورودهای ناموفق — مثل LoginAttemptService جاوا.
MAX_ATTEMPTS = 5
LOCK_MINUTES = 15

UNAUTHORIZED_MESSAGE = "توکن نامعتبر است یا منقضی شده است"


@dataclass
class CurrentUser:
    """کاربر احراز هویت‌شده؛ مثل AppUserDetails جاوا."""

    user_id: int
    username: str
    role_name: str | None
    is_admin: bool
    token_version: int
    jti: str | None
    expires_at: int


def create_token(user_id: int, username: str, role_name: str | None, token_version: int) -> str:
    """ساخت توکن برای کاربر واردشده — مثل JwtService.createToken جاوا."""
    now = int(time.time())
    payload = {
        "sub": str(user_id),
        "username": username,
        "role": role_name,
        "ver": token_version,
        "jti": str(uuid.uuid4()),
        "iat": now,
        "exp": now + TOKEN_TTL_SECONDS,
    }
    return jwt.encode(payload, JWT_SECRET, algorithm="HS256", headers={"typ": "JWT"})


def parse_token(token: str) -> dict:
    """اعتبارسنجی توکن و برگرداندن ادعاها؛ در صورت هر مشکلی خطا می‌دهد."""
    if not token or not token.strip():
        raise ValueError("توکن خالی است")
    try:
        return jwt.decode(token, JWT_SECRET, algorithms=["HS256"], options={"require": ["exp", "sub"]})
    except jwt.ExpiredSignatureError:
        raise ValueError("توکن منقضی شده است") from None
    except jwt.InvalidTokenError:
        raise ValueError("امضای توکن نادرست است") from None


def verify_password(password: str, password_hash: str | None) -> bool:
    """بررسی رمز با BCrypt؛ هش‌های $2a$ جاوا (V5) با bcrypt پایتون سازگار است."""
    if not password_hash:
        return False
    try:
        return bcrypt.checkpw(_bcrypt_bytes(password), password_hash.encode("utf-8"))
    except (ValueError, TypeError):
        return False


def hash_password(password: str) -> str:
    """هش BCrypt برای رمز جدید؛ مثل BCryptPasswordEncoder جاوا."""
    return bcrypt.hashpw(_bcrypt_bytes(password), bcrypt.gensalt()).decode("utf-8")


def _bcrypt_bytes(password: str) -> bytes:
    """BCrypt حداکثر ۷۲ بایت می‌پذیرد؛ مثل جاوا، اضافه را می‌بُریم."""
    return password.encode("utf-8")[:72]


def is_admin_role(permissions: str | None) -> bool:
    """نقشی که مجوز "*" دارد مدیر سیستم است — مثل SecurityAuthorities جاوا."""
    if not permissions:
        return False
    try:
        import json

        return "*" in json.loads(permissions)
    except (ValueError, TypeError):
        return False


# ---- منطق قفل حساب — مثل LoginAttemptService جاوا ----

def is_locked(locked_until: datetime | None, now: datetime) -> bool:
    return locked_until is not None and locked_until > now


def record_failure_sql(attempts: int) -> tuple[str, tuple]:
    """SQL به‌روزرسانی پس از ورود ناموفق؛ اگر به ۵ رسید، قفل ۱۵ دقیقه‌ای."""
    attempts += 1
    if attempts >= MAX_ATTEMPTS:
        return (
            "UPDATE users SET failed_login_attempts = 0, locked_until = %s WHERE id = %s",
            (datetime.now() + timedelta(minutes=LOCK_MINUTES),),
        )
    return (
        "UPDATE users SET failed_login_attempts = %s WHERE id = %s",
        (attempts,),
    )


def record_success_sql(attempts: int, locked_until) -> tuple[str, tuple] | None:
    """SQL به‌روزرسانی پس از ورود موفق؛ فقط اگر چیزی برای صفر کردن هست."""
    if attempts != 0 or locked_until is not None:
        return (
            "UPDATE users SET failed_login_attempts = 0, locked_until = NULL WHERE id = %s",
            (),
        )
    return None
