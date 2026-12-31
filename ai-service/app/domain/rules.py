"""قوانین خالص دامنه؛ معادل منطق جاوا، بدون وابستگی به دیتابیس یا وب.

این ماژول عمداً هیچ وارداتی از fastapi و psycopg ندارد تا منطق آن
با `python3 tests/test_routines.py` و بدون نصب وابستگی‌ها تست شود.
"""

import re

# گذرهای مجاز وضعیت دستور کار — دقیقاً مثل WorkOrderServiceImpl جاوا.
WO_ALLOWED_TRANSITIONS = {
    "NEW": {"ASSIGNED", "CLOSED"},
    "ASSIGNED": {"IN_PROGRESS", "CLOSED"},
    "IN_PROGRESS": {"WAITING_PART", "WAITING_DECISION", "DONE", "CLOSED"},
    "WAITING_PART": {"IN_PROGRESS", "CLOSED"},
    "WAITING_DECISION": {"IN_PROGRESS", "CLOSED"},
    "DONE": {"CLOSED"},
    "CLOSED": set(),
}

# دستور کارهای باز: هنوز بسته نشده‌اند (در چند ماژول جاوا تکرار شده).
OPEN_STATUSES = ["NEW", "ASSIGNED", "IN_PROGRESS", "WAITING_PART", "WAITING_DECISION"]

# وضعیت‌های معتبر تجهیز — مثل EquipmentStatus جاوا و CHECK جدول equipment.
EQUIPMENT_STATUSES = {"ACTIVE", "IN_REPAIR", "STOPPED", "RESERVED", "SCRAPPED"}

# شدت‌های معتبر درخواست تعمیر — مثل RequestSeverity جاوا.
REQUEST_SEVERITIES = {"FULL_STOP", "DEGRADED", "TOLERABLE"}

# وضعیت‌های معتبر دستور کار — مثل WorkOrderStatus جاوا.
WORK_ORDER_STATUSES = set(WO_ALLOWED_TRANSITIONS)

# نگاشت شدت خرابی به اولویت دستور کار — مثل RepairRequestServiceImpl جاوا.
SEVERITY_TO_PRIORITY = {
    "FULL_STOP": "URGENT",
    "DEGRADED": "HIGH",
    "TOLERABLE": "MEDIUM",
}

# برچسب فارسی وضعیت‌ها — مثل AssistantServiceImpl جاوا.
WO_STATUS_FA = {
    "NEW": "جدید",
    "ASSIGNED": "تخصیص‌یافته",
    "IN_PROGRESS": "در حال انجام",
    "WAITING_PART": "در انتظار قطعه",
    "WAITING_DECISION": "در انتظار تصمیم",
    "DONE": "انجام‌شده",
    "CLOSED": "بسته‌شده",
}

EQ_STATUS_FA = {
    "ACTIVE": "فعال",
    "IN_USE": "در حال استفاده",
    "UNDER_MAINTENANCE": "در حال تعمیر",
    "OUT_OF_SERVICE": "خارج از سرویس",
    "SCRAPPED": "اسقاط‌شده",
}

# کلمات دستوری مفسر چت — مثل AssistantServiceImpl جاوا.
COMMAND_WORDS = [
    "دستور", "کار", "بزن", "بساز", "ثبت", "ایجاد", "صادر", "کن",
    "رو", "را", "لطفا", "لطفاً", "یک", "یه", "برای", "واسه", "برا",
    "اطلاعات", "پیدا", "جستجو", "بگو", "نشون", "نمایش", "بده",
    "گزارش", "اعتباربخشی", "سررسید", "عقب", "افتاده", "گذشته",
    "سرویس", "باز", "لیست", "چند", "چی", "چیه", "هست", "کدوم",
]


def is_transition_allowed(current: str, new: str) -> bool:
    """گذر وضعیت دستور کار مجاز است؟"""
    return new in WO_ALLOWED_TRANSITIONS.get(current, set())


def can_complete_from(status: str) -> bool:
    """از این وضعیت می‌شود نتیجه کار را ثبت کرد؟ (یعنی DONE در گذرهای مجاز است)"""
    return "DONE" in WO_ALLOWED_TRANSITIONS.get(status, set())


def severity_to_priority(severity: str) -> str:
    """شدت خرابی به اولویت دستور کار."""
    return SEVERITY_TO_PRIORITY[severity]


def csv_escape(value) -> str:
    """مثل ReportServiceImpl جاوا: اگر فیلد ویرگول، نقل‌قول یا خط جدید دارد،
    داخل "..." می‌آید و " دو برابر می‌شود."""
    if value is None:
        return ""
    text = str(value)
    if "," in text or '"' in text or "\n" in text or "\r" in text:
        return '"' + text.replace('"', '""') + '"'
    return text


def normalize_persian(text: str) -> str:
    """یکسان‌سازی ی/ک عربی و فارسی و فاصله‌ها — مثل AssistantServiceImpl جاوا."""
    return re.sub(r"\s+", " ", text.replace("ي", "ی").replace("ك", "ک")).strip()


def contains_any(text: str, *words: str) -> bool:
    """آیا دست‌کم یکی از واژه‌ها در متن هست؟ (کمک‌تابع مفسر فرمان و دستیار)"""
    return any(word in text for word in words)


def strip_command_words(text: str) -> str:
    """حذف کلمات دستوری از پیام چت — مثل AssistantServiceImpl جاوا."""
    result = f" {text} "
    for word in COMMAND_WORDS:
        result = result.replace(f" {word} ", " ")
    return re.sub(r"\s+", " ", result).strip()


def extract_equipment_name(text: str) -> str:
    """نام تجهیز بعد از «برای/واسه»؛ اگر نبود، کل پیام منهای کلمات دستوری."""
    idx = -1
    for marker in ("برای", "واسه", "برا"):
        i = text.find(marker)
        if i >= 0:
            idx = i + len(marker)
            break
    part = text[idx:] if idx >= 0 else text
    return strip_command_words(part)
