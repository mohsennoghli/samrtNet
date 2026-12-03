"""روت چت دستیار هوشمند؛ معادل AssistantController جاوا.

این روتر بدون پیشوند تعریف شده و در main.py دو بار وصل می‌شود:
مسیر اصلی جاوا (POST /api/assistant/chat) و مسیر کوتاه (POST /chat).
"""

from fastapi import APIRouter, Depends

from app import auth
from app.deps import get_current_user
from app.schemas import ChatRequest
from app.services import assistant as assistant_service

router = APIRouter(tags=["دستیار هوشمند"])


@router.post("/chat")
def chat(dto: ChatRequest, user: auth.CurrentUser = Depends(get_current_user)):
    return assistant_service.chat(user.user_id, dto.message)
