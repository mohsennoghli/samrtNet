"""مدل‌های ورودی API؛ معادل DTOهای جاوا (نام فیلدها camelCase مثل فرانت‌اند).

اعتبارسنجی‌های پیام‌دار فارسی (مثل @NotBlank جاوا) در لایه سرویس انجام
می‌شود تا پیام خطا دقیقاً همان جاوا باشد؛ اینجا فقط شکل داده و نوع
فیلدها کنترل می‌شود.
"""

from datetime import date, datetime
from decimal import Decimal

from pydantic import BaseModel


class EquipmentCreate(BaseModel):
    name: str
    categoryId: int
    manufacturerId: int | None = None
    model: str | None = None
    serialNo: str | None = None
    udi: str | None = None
    locationId: int | None = None
    responsibleUserId: int | None = None
    purchaseDate: date | None = None
    warrantyEnd: date | None = None


class EquipmentUpdate(BaseModel):
    name: str | None = None
    categoryId: int | None = None
    manufacturerId: int | None = None
    model: str | None = None
    serialNo: str | None = None
    udi: str | None = None
    locationId: int | None = None
    responsibleUserId: int | None = None
    status: str | None = None
    purchaseDate: date | None = None
    warrantyEnd: date | None = None


class RepairRequestCreate(BaseModel):
    equipmentId: int
    requesterId: int
    supervisorId: int | None = None
    systemId: int | None = None
    modeId: int | None = None
    causeId: int | None = None
    severity: str | None = None
    description: str | None = None


class RejectRequest(BaseModel):
    reason: str | None = None


class WorkOrderStatusUpdate(BaseModel):
    status: str


class WorkOrderComplete(BaseModel):
    laborHours: Decimal | None = None
    completedAt: datetime | None = None
    delayReason: str | None = None
    completionNotes: str | None = None


class LoginRequest(BaseModel):
    username: str
    password: str


class ChangePasswordRequest(BaseModel):
    oldPassword: str
    newPassword: str


class UserCreate(BaseModel):
    fullName: str
    username: str
    mobile: str
    roleId: int
    password: str


class UserUpdate(BaseModel):
    fullName: str
    username: str
    mobile: str
    roleId: int


class ResetPassword(BaseModel):
    newPassword: str


class ActiveUpdate(BaseModel):
    active: bool


class ChatRequest(BaseModel):
    message: str | None = None
