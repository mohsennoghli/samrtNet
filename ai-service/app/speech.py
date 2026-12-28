"""تبدیل گفتار فارسی به متن به‌صورت محلی و آفلاین (faster-whisper).

مدل روی همان سروری اجرا می‌شود که ai-service روی آن است؛ هنگام استفاده
هیچ اینترنتی لازم نیست. فقط بار اول، مدل باید یک بار دانلود شود (یا از
قبل در پوشه مدل گذاشته شود).

وابستگی faster-whisper اختیاری است و در requirements-voice.txt آمده؛
اگر نصب نباشد، بقیه سرویس و چت تایپی/مرورگری بدون مشکل کار می‌کنند و
این ماژول فقط «در دسترس نیست» برمی‌گرداند.

تنظیم‌ها با متغیر محیطی:
- WHISPER_MODEL: نام مدل (پیش‌فرض small؛ برای سرعت بیشتر base یا tiny،
  برای دقت بیشتر medium) یا مسیر پوشه مدل دانلودشده.
- WHISPER_DEVICE: cpu (پیش‌فرض) یا cuda.
- WHISPER_COMPUTE_TYPE: int8 (پیش‌فرض، سبک روی CPU) یا float16 و...
- WHISPER_MODEL_DIR: پوشه نگهداری مدل؛ اگر مدل آنجا باشد، دانلودی در کار نیست.
"""

import os

# دانلود مدل از Hugging Face با مسیر معمولی مطمئن‌تر از Xet است؛
# در بعضی شبکه‌ها Xet تایم‌اوت می‌دهد و دانلود مدل بار اول گیر می‌کند.
os.environ.setdefault("HF_HUB_DISABLE_XET", "1")

import tempfile
import threading
from pathlib import Path

MODEL_NAME = os.environ.get("WHISPER_MODEL", "small")
DEVICE = os.environ.get("WHISPER_DEVICE", "cpu")
COMPUTE_TYPE = os.environ.get("WHISPER_COMPUTE_TYPE", "int8")
MODEL_DIR = os.environ.get("WHISPER_MODEL_DIR") or None

# سقف حجم فایل صوتی فرمان (حدود چند دقیقه صدای فشرده مرورگر).
MAX_AUDIO_BYTES = 15 * 1024 * 1024

_SUFFIXES = {".webm", ".ogg", ".mp3", ".wav", ".m4a", ".mp4", ".flac"}

_model = None
_model_error: str | None = None
_lock = threading.Lock()


class SpeechUnavailable(Exception):
    """تبدیل صدای آفلاین در دسترس نیست؛ پیامش برای کاربر فارسی است."""


def _package_installed() -> bool:
    try:
        import faster_whisper  # noqa: F401
    except ImportError:
        return False
    return True


def status() -> dict:
    """وضعیت مسیر آفلاین برای نمایش در رابط کاربری؛ مدل را بارگذاری نمی‌کند."""
    if _model is not None:
        return {"available": True, "model": MODEL_NAME, "reason": None}
    if not _package_installed():
        return {
            "available": False,
            "model": MODEL_NAME,
            "reason": "بسته faster-whisper روی سرور نصب نیست",
        }
    if _model_error:
        return {"available": False, "model": MODEL_NAME, "reason": _model_error}
    return {"available": True, "model": MODEL_NAME, "reason": None}


def _load_model():
    """مدل را یک بار و تنبل بارگذاری می‌کند؛ خطا را نگه می‌دارد تا تکرار نشود."""
    global _model, _model_error
    if _model is not None:
        return _model
    with _lock:
        if _model is not None:
            return _model
        if _model_error:
            raise SpeechUnavailable(_model_error)
        try:
            from faster_whisper import WhisperModel
        except ImportError:
            _model_error = (
                "تبدیل صدای آفلاین فعال نیست: بسته faster-whisper روی سرور "
                "نصب نیست (pip install -r requirements-voice.txt)."
            )
            raise SpeechUnavailable(_model_error) from None
        try:
            _model = WhisperModel(
                MODEL_NAME,
                device=DEVICE,
                compute_type=COMPUTE_TYPE,
                download_root=MODEL_DIR,
            )
        except Exception as exc:  # دانلود مدل یا بارگذاری آن ناموفق بود
            _model_error = (
                "مدل تبدیل صدای آفلاین بارگذاری نشد؛ بار اول به اینترنت برای "
                f"دانلود مدل «{MODEL_NAME}» نیاز است یا مدل باید در پوشه مدل "
                f"گذاشته شود. ({exc})"
            )
            raise SpeechUnavailable(_model_error) from None
        return _model


def transcribe_audio(data: bytes, filename: str | None = None) -> str:
    """فایل صوتی فرمان را به متن فارسی تبدیل می‌کند؛ کاملاً محلی."""
    if not data:
        raise ValueError("فایل صوتی خالی است")
    if len(data) > MAX_AUDIO_BYTES:
        raise ValueError("فایل صوتی بیش از حد بزرگ است؛ فرمان را کوتاه‌تر بگو")

    model = _load_model()
    suffix = Path(filename or "").suffix.lower()
    if suffix not in _SUFFIXES:
        suffix = ".webm"

    tmp_path = None
    try:
        with tempfile.NamedTemporaryFile(
            suffix=suffix, delete=False
        ) as tmp:
            tmp.write(data)
            tmp_path = tmp.name
        segments, _info = model.transcribe(
            tmp_path,
            language="fa",
            beam_size=5,
            vad_filter=True,
        )
        text = " ".join(segment.text.strip() for segment in segments).strip()
    except SpeechUnavailable:
        raise
    except Exception as exc:
        raise SpeechUnavailable(
            f"تبدیل صدا به متن انجام نشد؛ دوباره تلاش کن. ({exc})"
        ) from None
    finally:
        if tmp_path:
            Path(tmp_path).unlink(missing_ok=True)
    return text
