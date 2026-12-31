"""تست منطق خالص روتین‌ها — فقط assert، بدون pytest.

اجرا: python3 tests/test_routines.py
توابع app.domain.rules و app.analytics.stats هیچ وابستگی به fastapi و psycopg ندارند.
تست JWT و BCrypt فقط وقتی اجرا می‌شود که pyjwt و bcrypt نصب باشند؛
در غیر این صورت رد می‌شود و بقیه تست‌ها اجرا می‌شوند.
"""

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from app.analytics.stats import mtbf_days, pareto, risk_score
from app.domain.rules import (
    can_complete_from,
    csv_escape,
    extract_equipment_name,
    is_transition_allowed,
    normalize_persian,
    severity_to_priority,
    strip_command_words,
)


def test_status_transitions():
    # گذرهای مجاز — دقیقاً مثل WorkOrderServiceImpl جاوا
    assert is_transition_allowed("NEW", "ASSIGNED")
    assert is_transition_allowed("NEW", "CLOSED")
    assert not is_transition_allowed("NEW", "DONE")
    assert not is_transition_allowed("NEW", "IN_PROGRESS")
    assert is_transition_allowed("ASSIGNED", "IN_PROGRESS")
    assert is_transition_allowed("IN_PROGRESS", "WAITING_PART")
    assert is_transition_allowed("IN_PROGRESS", "WAITING_DECISION")
    assert is_transition_allowed("IN_PROGRESS", "DONE")
    assert is_transition_allowed("WAITING_PART", "IN_PROGRESS")
    assert is_transition_allowed("WAITING_DECISION", "CLOSED")
    assert is_transition_allowed("DONE", "CLOSED")
    assert not is_transition_allowed("DONE", "IN_PROGRESS")
    assert not is_transition_allowed("CLOSED", "NEW")
    assert not is_transition_allowed("CLOSED", "CLOSED")
    assert not is_transition_allowed("UNKNOWN", "NEW")


def test_can_complete():
    # ثبت نتیجه فقط از IN_PROGRESS مجاز است؛ DONE فقط در گذرهای
    # IN_PROGRESS هست (مثل WorkOrderServiceImpl جاوا).
    assert can_complete_from("IN_PROGRESS")
    assert not can_complete_from("WAITING_PART")
    assert not can_complete_from("WAITING_DECISION")
    assert not can_complete_from("NEW")
    assert not can_complete_from("ASSIGNED")
    assert not can_complete_from("DONE")
    assert not can_complete_from("CLOSED")


def test_severity_to_priority():
    assert severity_to_priority("FULL_STOP") == "URGENT"
    assert severity_to_priority("DEGRADED") == "HIGH"
    assert severity_to_priority("TOLERABLE") == "MEDIUM"


def test_csv_escape():
    assert csv_escape("ساده") == "ساده"
    assert csv_escape("دارای, ویرگول") == '"دارای, ویرگول"'
    assert csv_escape('نقل"قول') == '"نقل""قول"'
    assert csv_escape("خط\nجدید") == '"خط\nجدید"'
    assert csv_escape(None) == ""
    assert csv_escape(42) == "42"


def test_normalize_persian():
    assert normalize_persian("ونتیلاتور  ICU") == "ونتیلاتور ICU"
    assert normalize_persian("كتاب يكي") == "کتاب یکی"
    assert normalize_persian("  سلام   دنیا  ") == "سلام دنیا"


def test_chat_parsing():
    # استخراج نام تجهیز — مثل AssistantServiceImpl جاوا
    assert (
        extract_equipment_name("برای ونتیلاتور ICU دستور کار بزن")
        == "ونتیلاتور ICU"
    )
    assert extract_equipment_name("برای مانیتور بیمار دستور کار بساز") == "مانیتور بیمار"
    assert strip_command_words("اطلاعات مانیتور بیمار رو بگو") == "مانیتور بیمار"
    assert strip_command_words("گزارش اعتباربخشی رو نشون بده") == ""


def test_stats_helpers():
    assert mtbf_days(90, 3) == 30.0
    assert mtbf_days(90, 0) is None
    ranked = pareto([("خرابی سنسور", 6), ("پارگی لوله", 3), ("فرسودگی تیوب", 1)])
    assert ranked[0]["key"] == "خرابی سنسور"
    assert ranked[0]["share_pct"] == 60.0
    assert ranked[-1]["cumulative_pct"] == 100.0
    assert risk_score(True, 0, None) == 40
    assert risk_score(False, 0, 10) == 0
    assert risk_score(True, 3, 200) == 85
    # بیشینه با این وزن‌ها ۴۰+۳۰+۱۵=۸۵ است؛ سقف ۱۰۰ فقط دفاعی است
    assert risk_score(True, 10, 200) == 85


def test_jwt_and_bcrypt():
    """گردش کامل JWT و BCrypt؛ فقط وقتی pyjwt و bcrypt نصب باشند."""
    try:
        import bcrypt  # noqa: F401  (فقط برای سنجش نصب بودن)
        import jwt as pyjwt
    except ImportError:
        print("SKIP jwt/bcrypt: pyjwt یا bcrypt نصب نیست")
        return

    from app.core import security as auth

    token = auth.create_token(5, "admin", "مدیر سیستم", 1)
    claims = auth.parse_token(token)
    assert claims["sub"] == "5"
    assert claims["username"] == "admin"
    assert claims["role"] == "مدیر سیستم"
    assert claims["ver"] == 1
    assert claims["exp"] - claims["iat"] == 8 * 60 * 60

    # توکن با راز دیگر یا دست‌کاری‌شده رد می‌شود
    foreign = pyjwt.encode(
        {"sub": "5", "exp": claims["exp"]}, "راز-دیگر", algorithm="HS256"
    )
    try:
        auth.parse_token(foreign)
        raise AssertionError("توکن با راز دیگر باید رد شود")
    except ValueError:
        pass
    try:
        auth.parse_token(token + "x")
        raise AssertionError("توکن دست‌کاری‌شده باید رد شود")
    except ValueError:
        pass

    # توکن منقضی رد می‌شود
    import time

    expired = pyjwt.encode(
        {"sub": "5", "exp": int(time.time()) - 10},
        auth.JWT_SECRET,
        algorithm="HS256",
    )
    try:
        auth.parse_token(expired)
        raise AssertionError("توکن منقضی باید رد شود")
    except ValueError:
        pass

    # هش BCrypt سید جاوا (V5) برای رمز 123456 با bcrypt پایتون سازگار است
    seed_hash = "$2a$10$Q85L64IJTjthiwuTS72Ec.tVmoIRsvDxNgxLtmoZaRTxzPAG/3LsW"
    assert auth.verify_password("123456", seed_hash)
    assert not auth.verify_password("اشتباه", seed_hash)
    assert not auth.verify_password("123456", None)

    # هش جدید را می‌شود همان‌جا بررسی کرد
    new_hash = auth.hash_password("رمز-جدید-123")
    assert auth.verify_password("رمز-جدید-123", new_hash)
    assert not auth.verify_password("رمز-دیگر", new_hash)


if __name__ == "__main__":
    test_status_transitions()
    test_can_complete()
    test_severity_to_priority()
    test_csv_escape()
    test_normalize_persian()
    test_chat_parsing()
    test_stats_helpers()
    test_jwt_and_bcrypt()
    print("OK")
