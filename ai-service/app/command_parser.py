"""تفسیر فرمان فارسی چت دستیار — فقط intent و موجودیت‌ها.

این ماژول عمداً هیچ دسترسی به دیتابیس ندارد و هیچ کاری اجرا نمی‌کند؛
بک‌اند جاوا نتیجه را می‌گیرد، موجودیت‌ها را با داده واقعی اعتبارسنجی
می‌کند و اجرای تراکنشی را با سرویس‌های خودش انجام می‌دهد. اگر این
سرویس خاموش باشد، مفسر قانون‌محور جاوا جایگزین می‌شود.
"""

import re

from app.rules import normalize_persian

_DIGITS = str.maketrans("۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩", "01234567890123456789")
_WO_RE = re.compile(r"\bWO\s*-?\s*(\d{1,6})\b", re.IGNORECASE)
_EQUIPMENT_CODE_RE = re.compile(r"\b(?!WO-)([A-Z]{2,4}-\d{3,6})\b", re.IGNORECASE)
_LABOR_HOURS_RE = re.compile(r"(\d+(?:[./]\d+)?)\s*ساعت")

_CREATE_VERBS = ("بزن", "بساز", "ثبت", "ایجاد", "صادر", "باز کن")
_STATUS_PHRASES = (
    ("WAITING_PART", ("در انتظار قطعه", "انتظار قطعه")),
    ("WAITING_DECISION", ("در انتظار تصمیم", "انتظار تصمیم")),
    ("IN_PROGRESS", ("شروع کن", "شروعش کن", "آغاز کن", "در حال انجام")),
    ("DONE", ("انجام شده", "انجام‌شده", "تکمیل کن", "تکمیلش کن", "تمامش کن", "انجامش بده")),
    ("CLOSED", ("ببند", "بسته کن", "ببندش")),
    ("ASSIGNED", ("ارجاع بده", "ارجاع کن", "تخصیص بده", "تخصیص کن")),
)

# کلماتی که برای استخراج نام تجهیز از جمله حذف می‌شوند.
_QUERY_STOP_PHRASES = (
    "درخواست تعمیر", "دستور کار", "حکم کار", "اطلاعات", "پیدا کن",
    "جستجو کن", "جستجو", "نشان بده", "نشون بده", "نمایش بده",
    "ثبت کن", "ایجاد کن", "صادر کن", "باز کن", "بساز", "بزن",
    "بگو", "بده", "لطفاً", "لطفا", "برای", "واسه", "برا",
    "براش", "برایش", "واسش", "رو", "را", "یک", "یه",
)


def parse_command(message: str | None) -> dict:
    """پیام فارسی را به intent + موجودیت‌ها تبدیل می‌کند (بدون اجرا)."""
    raw = (message or "").strip()
    text = _normalize(raw)
    result = {
        "intent": "UNKNOWN",
        "equipmentQuery": None,
        "workOrderNo": None,
        "targetStatus": None,
        "description": None,
        "laborHours": None,
        "normalizedText": text,
    }
    if not text:
        result["intent"] = "GREETING"
        return result

    result["workOrderNo"] = _extract_work_order_no(text)
    result["laborHours"] = _extract_labor_hours(text)
    result["description"] = _extract_description(raw, text)

    if _contains_any(text, "حذف کن", "پاک کن", "حذفش کن", "پاکش کن"):
        result["intent"] = "UNSUPPORTED_DELETE"
        return result
    if _contains_any(text, "راهنما", "کمک", "چه کار", "چیکار", "چی کار", "چه کاری"):
        result["intent"] = "HELP"
        return result
    if ("سلام" in text or "درود" in text) and len(text) < 12:
        result["intent"] = "GREETING"
        return result

    target_status = _extract_target_status(text)
    if result["workOrderNo"] and target_status:
        result["intent"] = "UPDATE_WORK_ORDER_STATUS"
        result["targetStatus"] = target_status
        return result

    if "درخواست" in text and "تعمیر" in text:
        if _contains_any(text, *_CREATE_VERBS):
            result["intent"] = "CREATE_REPAIR_REQUEST"
            result["equipmentQuery"] = _extract_equipment_query(text)
        else:
            result["intent"] = "LIST_REPAIR_REQUESTS"
        return result

    if "دستور کار" in text or "حکم کار" in text:
        if _contains_any(text, *_CREATE_VERBS):
            result["intent"] = "CREATE_WORK_ORDER"
            result["equipmentQuery"] = _extract_equipment_query(text)
        else:
            result["intent"] = "LIST_OPEN_WORK_ORDERS"
        return result

    if _contains_any(text, "گزارش", "اعتباربخشی"):
        result["intent"] = "ACCREDITATION_REPORT"
        return result

    if "سرویس" in text or "سررسید" in text or "pm" in text.lower():
        if _contains_any(
            text, "نزدیک", "آینده", "هفته آینده", "۳۰ روز", "30 روز", "پیش رو"
        ) and not _contains_any(text, "گذشته", "عقب افتاده"):
            result["intent"] = "LIST_UPCOMING_PM"
        else:
            result["intent"] = "LIST_OVERDUE_PM"
        return result

    if "تجهیز" in text and _contains_any(
        text, "لیست", "فهرست", "همه", "چند", "چیه", "چی هست"
    ):
        result["intent"] = "LIST_EQUIPMENT"
        return result

    if _contains_any(text, "اطلاعات", "پیدا کن", "جستجو", "کجاست", "وضعیت"):
        result["intent"] = "EQUIPMENT_INFO"
        result["equipmentQuery"] = _extract_equipment_query(text)
        return result

    return result


def _normalize(text: str) -> str:
    normalized = normalize_persian(text.translate(_DIGITS))
    # نیم‌فاصله برای تشخیص عبارت‌ها به فاصله تبدیل می‌شود؛ نام تجهیز
    # استخراج‌شده ممکن است نیم‌فاصله‌اش را از دست بدهد، اما جاوا اول
    # کد/نام دقیق و بعد جستجوی بخشی را امتحان می‌کند.
    return normalized.replace("‌", " ")


def _contains_any(text: str, *words: str) -> bool:
    return any(word in text for word in words)


def _extract_work_order_no(text: str) -> str | None:
    match = _WO_RE.search(text)
    if match:
        return f"WO-{int(match.group(1)):04d}"
    match = re.search(r"(?:دستور کار|حکم کار)\s*(?:شماره\s*)?(\d{1,6})", text)
    if match:
        return f"WO-{int(match.group(1)):04d}"
    return None


def _extract_labor_hours(text: str) -> float | None:
    match = _LABOR_HOURS_RE.search(text)
    if not match:
        return None
    return float(match.group(1).replace("/", "."))


def _extract_target_status(text: str) -> str | None:
    for status, phrases in _STATUS_PHRASES:
        if _contains_any(text, *phrases):
            return status
    return None


def _extract_description(raw: str, text: str) -> str | None:
    for marker in ("شرح:", "شرح ", "خرابی:", "به دلیل", "چون"):
        idx = text.find(marker)
        if idx >= 0:
            description = text[idx + len(marker):].strip(" :،,")
            if description:
                return description
    # بخش بعد از ویرگول فارسی معمولاً شرح خرابی است:
    # «برای مانیتور درخواست تعمیر ثبت کن، آلارم کاذب می‌دهد»
    if "،" in raw:
        tail = _normalize(raw.split("،", 1)[1])
        if tail:
            return tail
    return None


def _extract_equipment_query(text: str) -> str | None:
    code = _EQUIPMENT_CODE_RE.search(text)
    if code:
        return code.group(1).upper()

    # فقط بخش پیش از ویرگول/شرح برای نام تجهیز است.
    part = re.split(r"[،,:؛]", text, maxsplit=1)[0]
    for marker in ("شرح", "خرابی", "به دلیل", "چون"):
        idx = part.find(marker)
        if idx > 0:
            part = part[:idx]
    # مستقل از ترتیب کلمات: کلمات دستوری هر جای جمله که باشند حذف
    # می‌شوند و باقی‌مانده نام تجهیز است؛ پس «ونتیلاتور ICU رو حکم کار
    # بزن براش» و «بزن یه دستور کار واسه ونتیلاتور ICU» هر دو کار می‌کنند.
    query = f" {part} "
    for phrase in _QUERY_STOP_PHRASES:
        query = query.replace(f" {phrase} ", " ")
    query = re.sub(r"\s+", " ", query).strip(" .؟?")
    return query or None
