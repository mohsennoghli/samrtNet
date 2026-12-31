"""وابستگی‌های احراز هویت FastAPI؛ معادل JwtAuthFilter و SecurityConfig جاوا.

برای همه مسیرهای /api/** به‌جز ورود: توکن باید معتبر باشد، باطل نشده باشد،
نسخه‌اش با نسخه کاربر بخواند و کاربر فعال باشد.
مسیرهای /api/users/** فقط برای مدیر سیستم (مجوز "*") است.
"""

from fastapi import Depends, Request

from app.core import security as auth
from app.core.errors import ForbiddenError, UnauthorizedError
from app.services import users as user_service


def get_current_user(request: Request) -> auth.CurrentUser:
    """اعتبارسنجی توکن Bearer — مثل JwtAuthFilter جاوا."""
    header = request.headers.get("Authorization")
    if not header or not header.startswith("Bearer "):
        raise UnauthorizedError()
    token = header[len("Bearer "):].strip()
    try:
        claims = auth.parse_token(token)
    except ValueError:
        raise UnauthorizedError()
    jti = claims.get("jti")
    if user_service.is_token_revoked(jti):
        raise UnauthorizedError()
    try:
        user_id = int(claims["sub"])
    except (KeyError, TypeError, ValueError):
        raise UnauthorizedError()
    user = user_service.find_by_id_full(user_id)
    if (
        user is None
        or not user["is_active"]
        or user["token_version"] != claims.get("ver", 0)
    ):
        raise UnauthorizedError()
    return auth.CurrentUser(
        user_id=user["id"],
        username=user["username"],
        role_name=user["role_name"],
        is_admin=auth.is_admin_role(user["permissions"]),
        token_version=user["token_version"],
        jti=jti,
        expires_at=claims.get("exp", 0),
    )


def require_valid_token(request: Request) -> dict:
    """فقط امضا و انقضای توکن را بررسی می‌کند، بدون مراجعه به دیتابیس.

    برای تبدیل صدای آفلاین است: وقتی بک‌اند اصلی جاوا با H2 محلی بالا
    آمده و PostgreSQL در کار نیست، توکن صادرشده از جاوا اینجا هم معتبر
    است و تبدیل صدا به دیتابیس وابسته نمی‌شود. داده‌ای هم خوانده یا
    نوشته نمی‌شود؛ فقط صدای خود کاربر به متن تبدیل می‌شود.
    """
    header = request.headers.get("Authorization")
    if not header or not header.startswith("Bearer "):
        raise UnauthorizedError()
    try:
        return auth.parse_token(header[len("Bearer "):].strip())
    except ValueError:
        raise UnauthorizedError() from None


def require_admin(user: auth.CurrentUser = Depends(get_current_user)) -> auth.CurrentUser:
    """فقط مدیر سیستم — مثل hasAuthority(ADMIN) در SecurityConfig جاوا."""
    if not user.is_admin:
        raise ForbiddenError()
    return user
