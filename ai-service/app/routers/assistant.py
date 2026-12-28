"""روت چت دستیار هوشمند؛ معادل AssistantController جاوا.

این روتر بدون پیشوند تعریف شده و در main.py دو بار وصل می‌شود:
مسیر اصلی جاوا (POST /api/assistant/chat) و مسیر کوتاه (POST /chat).

endpoint تفسیر فرمان (POST /api/assistant/parse-command) را بک‌اند جاوا
صدا می‌زند: پایتون فقط intent و موجودیت‌های جمله فارسی را برمی‌گرداند
و هیچ داده‌ای نمی‌خواند یا اجرا نمی‌کند؛ اعتبارسنجی و اجرای تراکنشی
در جاوا می‌ماند. به همین دلیل این endpoint احراز هویت نمی‌خواهد.
"""

from fastapi import APIRouter, Depends

from app import auth
from app.command_parser import parse_command
from app.deps import get_current_user
from app.schemas import ChatRequest
from app.services import assistant as assistant_service

router = APIRouter(tags=["دستیار هوشمند"])


@router.post("/chat")
def chat(dto: ChatRequest, user: auth.CurrentUser = Depends(get_current_user)):
    return assistant_service.chat(user.user_id, dto.message)


@router.post("/parse-command")
def parse(dto: ChatRequest):
    return parse_command(dto.message)
