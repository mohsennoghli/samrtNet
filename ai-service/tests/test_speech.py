"""تست تبدیل صدای آفلاین — بدون مدل واقعی و بدون دیتابیس.

مدل faster-whisper با یک مدل ساختگی جایگزین می‌شود تا مسیر endpoint،
احراز هویت توکن و خطاها سنجیده شوند. تست صدای واقعی فارسی با مدل
دانلودشده جداست و روی سیستم کاربر انجام می‌شود.

اجرا: python3 tests/test_speech.py
"""

import sys
from pathlib import Path
from types import SimpleNamespace

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from app.core import security as auth
from app.voice import transcription as speech


class FakeModel:
    def transcribe(self, path, language=None, beam_size=None, vad_filter=None):
        assert language == "fa"
        assert Path(path).exists()
        segments = [
            SimpleNamespace(text=" برای ونتیلاتور ICU "),
            SimpleNamespace(text="حکم کار بزن"),
        ]
        return segments, SimpleNamespace(language="fa")


def test_transcribe_joins_segments():
    speech._model = FakeModel()
    speech._model_error = None
    try:
        text = speech.transcribe_audio(b"fake-audio", "command.webm")
        assert text == "برای ونتیلاتور ICU حکم کار بزن"
        assert speech.status()["available"] is True
    finally:
        speech._model = None


def test_empty_and_oversized_audio_rejected():
    for data in (b"", b"x" * (speech.MAX_AUDIO_BYTES + 1)):
        try:
            speech.transcribe_audio(data, "command.webm")
        except ValueError:
            pass
        else:
            raise AssertionError("باید ValueError می‌داد")


def test_unavailable_without_package():
    speech._model = None
    speech._model_error = None
    if speech._package_installed():
        return  # روی سیستمی که بسته نصب است، این تست موضوعیت ندارد
    assert speech.status()["available"] is False
    try:
        speech.transcribe_audio(b"fake-audio", "command.webm")
    except speech.SpeechUnavailable as exc:
        assert "faster-whisper" in str(exc)
    else:
        raise AssertionError("باید SpeechUnavailable می‌داد")
    speech._model_error = None


def test_transcribe_endpoint_with_token():
    from fastapi.testclient import TestClient

    from app.main import app

    speech._model = FakeModel()
    speech._model_error = None
    try:
        client = TestClient(app, raise_server_exceptions=False)
        status = client.get("/api/assistant/voice-status")
        assert status.status_code == 200, status.text
        assert status.json()["available"] is True

        # بدون توکن: 401
        denied = client.post(
            "/api/assistant/transcribe",
            files={"file": ("command.webm", b"fake-audio", "audio/webm")},
        )
        assert denied.status_code == 401, denied.text

        token = auth.create_token(1, "admin", "مدیر سیستم", 0)
        ok = client.post(
            "/api/assistant/transcribe",
            files={"file": ("command.webm", b"fake-audio", "audio/webm")},
            headers={"Authorization": f"Bearer {token}"},
        )
        assert ok.status_code == 200, ok.text
        assert ok.json()["text"] == "برای ونتیلاتور ICU حکم کار بزن"
    finally:
        speech._model = None


if __name__ == "__main__":
    test_transcribe_joins_segments()
    test_empty_and_oversized_audio_rejected()
    test_unavailable_without_package()
    test_transcribe_endpoint_with_token()
    print("test_speech: OK")
