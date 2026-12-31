"""روت‌های احراز هویت؛ معادل AuthController جاوا.

این روتر بدون پیشوند تعریف شده و در main.py دو بار وصل می‌شود:
مسیر اصلی جاوا (/api/auth) و مسیر کوتاه (/auth) — هر دو یک رفتار دارند.
"""

from datetime import datetime

from fastapi import APIRouter, Depends

from app.api.deps import get_current_user
from app.api.schemas import ChangePasswordRequest, LoginRequest
from app.core import security as auth
from app.services import users as user_service

router = APIRouter(tags=["احراز هویت"])


@router.post("/login")
def login(dto: LoginRequest):
    """ورود با نام کاربری و رمز عبور و صدور توکن JWT."""
    return user_service.login(dto.username, dto.password)


@router.post("/logout")
def logout(user: auth.CurrentUser = Depends(get_current_user)):
    """خروج: توکن جاری باطل می‌شود و دیگر قابل استفاده نیست."""
    if user.jti is not None:
        user_service.revoke_token(
            user.jti, user.user_id, datetime.fromtimestamp(user.expires_at)
        )
    return {"message": "خروج انجام شد"}


@router.patch("/change-password")
def change_password(
    dto: ChangePasswordRequest,
    user: auth.CurrentUser = Depends(get_current_user),
):
    return user_service.change_password(user.user_id, dto.oldPassword, dto.newPassword)
