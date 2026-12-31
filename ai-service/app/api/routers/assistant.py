"""روت چت دستیار هوشمند؛ معادل AssistantController جاوا.

این روتر بدون پیشوند تعریف شده و در main.py دو بار وصل می‌شود:
مسیر اصلی جاوا (POST /api/assistant/chat) و مسیر کوتاه (POST /chat).

endpoint تفسیر فرمان (POST /api/assistant/parse-command) را بک‌اند جاوا
صدا می‌زند: پایتون فقط intent و موجودیت‌های جمله فارسی را برمی‌گرداند
و هیچ داده‌ای نمی‌خواند یا اجرا نمی‌کند؛ اعتبارسنجی و اجرای تراکنشی
در جاوا می‌ماند. به همین دلیل این endpoint احراز هویت نمی‌خواهد.

فرمان صوتی آفلاین هم اینجاست: مرورگر صدا را ضبط می‌کند و فایلش را به
POST /api/assistant/transcribe می‌فرستد؛ مدل محلی faster-whisper روی
همین سرور و بدون اینترنت آن را به متن فارسی تبدیل می‌کند. متن فقط به
رابط کاربری برمی‌گردد تا کاربر ببیند و اصلاح کند؛ اجرا با ارسال چت است.
"""

from fastapi import APIRouter, Depends, File, UploadFile

from app.api.deps import get_current_user, require_valid_token
from app.api.schemas import ChatRequest
from app.assistant.command_parser import parse_command
from app.core import security as auth
from app.core.errors import ApiError, BadRequestError
from app.services import assistant as assistant_service
from app.voice import transcription as speech

router = APIRouter(tags=["دستیار هوشمند"])


@router.post("/chat")
def chat(dto: ChatRequest, user: auth.CurrentUser = Depends(get_current_user)):
    return assistant_service.chat(user.user_id, dto.message)


@router.post("/parse-command")
def parse(dto: ChatRequest):
    return parse_command(dto.message)


@router.get("/voice-status")
def voice_status():
    """وضعیت تبدیل صدای آفلاین؛ رابط کاربری بر اساس آن انتخاب را نشان می‌دهد."""
    return speech.status()


@router.post("/transcribe")
async def transcribe(
    file: UploadFile = File(...),
    _claims: dict = Depends(require_valid_token),
):
    """صدای ضبط‌شده در مرورگر را محلی و آفلاین به متن فارسی تبدیل می‌کند."""
    data = await file.read(speech.MAX_AUDIO_BYTES + 1)
    try:
        text = speech.transcribe_audio(data, file.filename)
    except ValueError as exc:
        raise BadRequestError(str(exc)) from None
    except speech.SpeechUnavailable as exc:
        raise ApiError(503, str(exc)) from None
    if not text:
        raise ApiError(
            422, "گفتاری در صدا تشخیص داده نشد؛ نزدیک‌تر به میکروفون دوباره بگو"
        )
    return {"text": text, "model": speech.MODEL_NAME}
