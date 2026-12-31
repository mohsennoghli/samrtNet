"""روت‌های مدیریت کاربران؛ معادل UserController جاوا.

همه مسیرهای /api/users/** فقط برای مدیر سیستم است (مثل SecurityConfig جاوا).
GET /{id} در جاوا نیست و به درخواست تسک اضافه شده است.
"""

from fastapi import APIRouter, Depends, Response

from app.api.deps import get_current_user, require_admin
from app.api.schemas import ActiveUpdate, ResetPassword, UserCreate, UserUpdate
from app.core import security as auth
from app.services import users as service

router = APIRouter(
    prefix="/api/users",
    tags=["کاربران"],
    dependencies=[Depends(require_admin)],
)


@router.get("")
def list_all():
    return service.list_all()


@router.get("/roles")
def list_roles():
    """نقش‌های موجود برای انتخاب در فرم تعریف کاربر."""
    return service.list_roles()


@router.post("", status_code=201)
def create(dto: UserCreate):
    return service.create(dto)


@router.get("/{user_id}")
def get_by_id(user_id: int):
    return service.find_or_throw(user_id)


@router.patch("/{user_id}/active")
def set_active(user_id: int, body: ActiveUpdate):
    return service.set_active(user_id, body.active)


@router.patch("/{user_id}")
def update(user_id: int, dto: UserUpdate):
    """ویرایش مشخصات کاربر (نام، نام کاربری، موبایل، نقش)."""
    return service.update_user(user_id, dto)


@router.post("/{user_id}/reset-password")
def reset_password(user_id: int, body: ResetPassword):
    """بازنشانی رمز عبور کاربر توسط مدیر؛ رمز قدیمی کاربر لازم نیست."""
    return service.reset_password(user_id, body.newPassword)


@router.delete("/{user_id}", status_code=204)
def delete(user_id: int, admin: auth.CurrentUser = Depends(get_current_user)):
    """حذف کاربر؛ محافظت‌ها در سرویس اعمال می‌شود (خود، آخرین مدیر، سوابق)."""
    service.delete_user(user_id, admin.user_id)
    return Response(status_code=204)
