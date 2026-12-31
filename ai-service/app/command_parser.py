"""تفسیر فرمان فارسی چت دستیار — فقط intent و موجودیت‌ها.

این ماژول عمداً هیچ دسترسی به دیتابیس ندارد و هیچ کاری اجرا نمی‌کند؛
بک‌اند جاوا نتیجه را می‌گیرد، موجودیت‌ها را با داده واقعی اعتبارسنجی
می‌کند، برای اقدام مهم پیش‌نمایش و تأیید می‌گیرد و اجرای تراکنشی را
با سرویس‌های خودش انجام می‌دهد. اگر این سرویس خاموش باشد، مفسر
قانون‌محور جاوا با همین گرامر جایگزین می‌شود.

گام ۱۸: ساخت دستگاه/کاربر، تخصیص دستور کار، تبدیل/رد درخواست با
شماره، ویرایش رکورد و ارجاع «همون رو». رمز عبور هرگز استخراج یا
برگردانده نمی‌شود؛ فرمان دارای رمز با intent جدا رد می‌شود.
"""

import re

from app.rules import normalize_persian

_DIGITS = str.maketrans("۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩", "01234567890123456789")
_WO_RE = re.compile(r"\bWO\s*-?\s*(\d{1,6})\b", re.IGNORECASE)
_REQ_RE = re.compile(r"\bREQ\s*-?\s*(\d{1,6})\b", re.IGNORECASE)
_EQUIPMENT_CODE_RE = re.compile(r"\b(?!WO-|REQ-)([A-Z]{2,4}-\d{3,6})\b", re.IGNORECASE)
_LABOR_HOURS_RE = re.compile(r"(\d+(?:[./]\d+)?)\s*ساعت")
_MOBILE_RE = re.compile(r"(?<!\d)(09\d{9})(?!\d)")
_EMAIL_RE = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}")

_CREATE_VERBS = ("بزن", "بساز", "ثبت", "ایجاد", "صادر", "باز کن", "اضافه کن")
_STATUS_PHRASES = (
    ("WAITING_PART", ("در انتظار قطعه", "انتظار قطعه")),
    ("WAITING_DECISION", ("در انتظار تصمیم", "انتظار تصمیم")),
    ("IN_PROGRESS", ("شروع کن", "شروعش کن", "آغاز کن", "در حال انجام")),
    ("DONE", ("انجام شده", "انجام‌شده", "انجام شده", "تکمیل کن", "تکمیلش کن", "تمامش کن")),
    ("CLOSED", ("ببند", "بسته کن", "ببندش")),
)
_PRIORITY_PHRASES = (
    ("URGENT", ("فوری", "بحرانی", "اضطراری")),
    ("HIGH", ("بالا", "زیاد")),
    ("MEDIUM", ("متوسط", "معمولی", "عادی")),
    ("LOW", ("پایین", "کم")),
)
_SEVERITY_PHRASES = (
    ("FULL_STOP", ("توقف کامل", "کاملا متوقف", "بحرانی", "از کار افتاده")),
    ("DEGRADED", ("افت عملکرد", "کاهش عملکرد", "خرابی جزئی", "جزئی")),
    ("TOLERABLE", ("قابل تحمل", "خفیف", "کم اهمیت")),
)
_EQ_STATUS_PHRASES = (
    ("MISSING", ("پیدا نشد", "گم شده")),
    ("UNABLE_TO_LOCATE", ("utl",)),
    ("SCRAPPED", ("اسقاط",)),
    ("IN_REPAIR", ("در حال تعمیر", "در تعمیر", "تعمیر")),
    ("STOPPED", ("متوقف", "خارج از سرویس", "از سرویس خارج")),
    ("RESERVED", ("رزرو شده", "رزرو")),
    ("ACTIVE", ("فعال", "در سرویس")),
)
_ROLE_PHRASES = (
    "مدیر بیمارستان", "سرپرست نت", "مدیر سیستم", "درخواست کننده",
    "درخواست‌کننده", "تکنسین", "سرپرست", "پرستار",
)

# برچسب فیلدها در فرمان ساخت/ویرایش؛ ترتیب از بلند به کوتاه مهم است
# (نام کاربری قبل از نام). مقدار هر برچسب تا ویرگول یا برچسب بعدی است.
_FIELD_LABELS = (
    ("username", ("نام کاربری",)),
    ("fullName", ("نام و نام خانوادگی", "نام کامل")),
    ("serialNo", ("شماره سریال", "سریالش", "سریال")),
    ("categoryQuery", ("دسته بندی", "دسته اش", "دسته")),
    ("manufacturerQuery", ("سازنده اش", "سازنده", "برند")),
    ("locationQuery", ("محل استقرار", "محلش", "محل", "مکانش", "مکان")),
    ("department", ("بخشش", "دپارتمان")),
    ("mobile", ("شماره موبایل", "شماره تماس", "موبایلش", "موبایل", "تلفنش", "تلفن")),
    ("email", ("ایمیلش", "ایمیل", "پست الکترونیک")),
    ("roleQuery", ("نقشش", "نقش")),
    ("model", ("مدلش", "مدل")),
    ("equipmentName", ("نام دستگاه", "اسم دستگاه", "نامش", "اسمش")),
    ("personQuery", ("مسئولش", "مسئول")),
    ("description", ("دلیل رد", "دلیلش", "دلیل", "شرحش", "شرح")),
)

_QUERY_STOP_PHRASES = (
    "درخواست تعمیر", "دستور کار", "حکم کار", "اطلاعات", "پیدا کن",
    "جستجو کن", "جستجو", "نشان بده", "نشون بده", "نمایش بده",
    "ثبت کن", "ایجاد کن", "صادر کن", "باز کن", "بساز", "بزن",
    "بگو", "بده", "لطفاً", "لطفا", "برای", "واسه", "برا",
    "براش", "برایش", "واسش", "رو", "را", "یک", "یه",
)

_RESULT_KEYS = (
    "intent", "equipmentQuery", "workOrderNo", "repairRequestNo",
    "targetStatus", "description", "laborHours", "normalizedText",
    "equipmentName", "categoryQuery", "locationQuery",
    "manufacturerQuery", "model", "serialNo", "fullName", "username",
    "roleQuery", "department", "mobile", "email", "personQuery",
    "priority", "severity", "editField", "editValue", "reference",
)


def parse_command(message: str | None) -> dict:
    """پیام فارسی را به intent + موجودیت‌ها تبدیل می‌کند (بدون اجرا)."""
    raw = (message or "").strip()
    text = _normalize(raw)
    result = {key: None for key in _RESULT_KEYS}
    result["intent"] = "UNKNOWN"
    result["normalizedText"] = text
    if not text:
        result["intent"] = "GREETING"
        return result

    # رمز هرگز از چت گرفته نمی‌شود و در متن برگشتی هم نمی‌ماند.
    if _contains_password(text):
        result["intent"] = "UNSUPPORTED_PASSWORD"
        result["normalizedText"] = "فرمان دارای رمز (حذف شد)"
        return result

    result["workOrderNo"] = _extract_work_order_no(text)
    result["repairRequestNo"] = _extract_request_no(text)
    result["laborHours"] = _extract_labor_hours(text)
    result["reference"] = _is_reference(text)
    _extract_fields(text, result)
    result["priority"] = _extract_priority(text)
    result["severity"] = _extract_severity(text)

    if _contains_any(text, "حذف کن", "پاک کن", "حذفش کن", "پاکش کن"):
        result["intent"] = "UNSUPPORTED_DELETE"
        return result
    if _is_confirm(text):
        result["intent"] = "CONFIRM_PENDING"
        return result
    if _is_cancel(text):
        result["intent"] = "CANCEL_PENDING"
        return result
    if _contains_any(text, "راهنما", "کمک", "چه کار", "چیکار", "چی کار", "چه کاری"):
        result["intent"] = "HELP"
        return result
    if ("سلام" in text or "درود" in text) and len(text) < 12:
        result["intent"] = "GREETING"
        return result

    # ساخت دستگاه: «دستگاه جدید بساز: نام ...، دسته ...، محل ...»
    if _contains_any(text, "دستگاه", "تجهیز") and _contains_any(
        text, "جدید", "بساز", "ثبت کن", "ایجاد کن", "اضافه کن"
    ) and "دستور کار" not in text and "درخواست" not in text:
        result["intent"] = "CREATE_EQUIPMENT"
        if not result["equipmentName"]:
            result["equipmentName"] = (
                _labeled_value(text, ("نام",)) or _name_after_new_equipment(text)
            )
        # «بخش» در ساخت دستگاه یعنی محل استقرار.
        if not result["locationQuery"]:
            result["locationQuery"] = _labeled_value(text, ("بخش",))
        return result

    # ساخت کاربر: «کاربر جدید بساز: نام ...، نام کاربری ...، نقش ...»
    if "کاربر" in text and _contains_any(
        text, "جدید", "بساز", "ثبت کن", "ایجاد کن", "اضافه کن"
    ):
        result["intent"] = "CREATE_USER"
        if not result["fullName"]:
            result["fullName"] = _labeled_value(text, ("نامش", "نام"))
        if not result["department"]:
            result["department"] = _labeled_value(text, ("بخش",))
        if not result["roleQuery"]:
            result["roleQuery"] = _extract_role(text)
        return result

    # تبدیل درخواست به دستور کار (با اولویت/ارجاع اختیاری).
    if "تبدیل" in text and (
        result["repairRequestNo"] or "درخواست" in text or result["reference"]
    ):
        result["intent"] = "CONVERT_REPAIR_REQUEST"
        result["personQuery"] = _extract_person(text) or result["personQuery"]
        return result

    # رد درخواست با دلیل.
    if _contains_any(text, "رد کن", "ردش کن", "رد کنید") and (
        result["repairRequestNo"] or "درخواست" in text
    ) and not result["workOrderNo"]:
        result["intent"] = "REJECT_REPAIR_REQUEST"
        if not result["description"]:
            result["description"] = _reason_after_comma(raw, text)
        return result

    # درخواست در حال بررسی.
    if "در حال بررسی" in text and (result["repairRequestNo"] or "درخواست" in text):
        result["intent"] = "EDIT_REPAIR_REQUEST"
        result["editField"] = "STATUS"
        result["editValue"] = "TRIAGE"
        return result

    # تخصیص دستور کار به تکنسین.
    person = _extract_person(text)
    if _contains_any(text, "تخصیص", "ارجاع") and (
        result["workOrderNo"] or "دستور کار" in text or "حکم کار" in text
        or result["reference"]
    ):
        result["intent"] = "ASSIGN_WORK_ORDER"
        result["personQuery"] = person or result["personQuery"]
        return result
    if person and _contains_any(text, "مسئول", "تکنسین") and (
        result["workOrderNo"] or "دستور کار" in text
    ) and _contains_any(text, "کن", "بشه", "شود"):
        result["intent"] = "ASSIGN_WORK_ORDER"
        result["personQuery"] = person
        return result

    # ویرایش رکورد.
    edit = _extract_edit(text, result)
    if edit:
        result["intent"], result["editField"], result["editValue"] = edit
        return result

    target_status = _extract_target_status(text)
    if (result["workOrderNo"] or result["reference"]) and target_status:
        result["intent"] = "UPDATE_WORK_ORDER_STATUS"
        result["targetStatus"] = target_status
        return result

    if "درخواست" in text and "تعمیر" in text:
        if _contains_any(text, *_CREATE_VERBS):
            result["intent"] = "CREATE_REPAIR_REQUEST"
            result["equipmentQuery"] = _extract_equipment_query(text)
            if not result["description"]:
                result["description"] = _extract_description(raw, text)
        else:
            result["intent"] = "LIST_REPAIR_REQUESTS"
        return result

    if "دستور کار" in text or "حکم کار" in text:
        if _contains_any(text, *_CREATE_VERBS):
            result["intent"] = "CREATE_WORK_ORDER"
            result["equipmentQuery"] = _extract_equipment_query(text)
            if not result["description"]:
                result["description"] = _extract_description(raw, text)
        else:
            result["intent"] = "LIST_OPEN_WORK_ORDERS"
        return result

    if _contains_any(text, "خطر خرابی", "در خطر", "پرخطر", "پرخرابی",
                     "پیش بینی خرابی", "پیش‌بینی خرابی"):
        result["intent"] = "LIST_FAILURE_RISK"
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
        result["equipmentQuery"] = (
            None if result["reference"] else _extract_equipment_query(text)
        )
        return result

    # پیام فقط فیلد دارد؛ احتمالاً ادامه فرمان چندمرحله‌ای است.
    if any(result[key] for key in (
        "equipmentName", "categoryQuery", "locationQuery", "fullName",
        "username", "roleQuery", "department", "mobile", "email",
        "manufacturerQuery", "model", "serialNo", "personQuery",
    )):
        result["intent"] = "DRAFT_FIELDS"
        if not result["equipmentName"]:
            result["equipmentName"] = _labeled_value(text, ("نام",))
        if not result["fullName"]:
            result["fullName"] = _labeled_value(text, ("نامش", "نام"))
        if not result["department"]:
            result["department"] = _labeled_value(text, ("بخش",))
        return result

    return result


def _normalize(text: str) -> str:
    normalized = normalize_persian(text.translate(_DIGITS))
    return normalized.replace("‌", " ").replace("تأیید", "تایید")


def _contains_any(text: str, *words: str) -> bool:
    return any(word in text for word in words)


def _contains_password(text: str) -> bool:
    return bool(re.search(r"رمز\s*(عبور)?\s*[:=]", text)) or _contains_any(
        text, "رمز عبور", "رمزش", "رمز موقت", "تغییر رمز", "رمز رو", "رمز را",
        "با رمز", "پسورد", "password",
    )


def _is_confirm(text: str) -> bool:
    if "تایید" in text and len(text) < 40:
        return True
    return text.strip(" .!") in (
        "بله", "اره", "آره", "انجامش بده", "ثبتش کن", "بله انجام بده",
        "اره انجام بده", "آره انجام بده", "درسته انجام بده",
    )


def _is_cancel(text: str) -> bool:
    return _contains_any(
        text, "لغو کن", "لغوش کن", "انصراف", "ولش کن", "نه نمی خوام",
        "نه نمیخوام", "بی خیال", "بیخیال",
    ) and len(text) < 40


def _is_reference(text: str) -> bool:
    return _contains_any(
        text, "همون", "همان", "این دستگاه", "این تجهیز", "این دستور کار",
        "این حکم کار", "این درخواست",
    )


def _extract_work_order_no(text: str) -> str | None:
    match = _WO_RE.search(text)
    if match:
        return f"WO-{int(match.group(1)):04d}"
    match = re.search(r"(?:دستور کار|حکم کار)\s*(?:شماره\s*)?(\d{1,6})", text)
    if match:
        return f"WO-{int(match.group(1)):04d}"
    return None


def _extract_request_no(text: str) -> str | None:
    match = _REQ_RE.search(text)
    if match:
        return f"REQ-{int(match.group(1)):04d}"
    match = re.search(r"درخواست\s*(?:تعمیر\s*)?(?:شماره\s*)(\d{1,6})", text)
    if match:
        return f"REQ-{int(match.group(1)):04d}"
    match = re.search(r"درخواست\s+(\d{1,6})\b", text)
    if match:
        return f"REQ-{int(match.group(1)):04d}"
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


def _extract_priority(text: str) -> str | None:
    if "اولویت" not in text:
        return None
    for priority, phrases in _PRIORITY_PHRASES:
        if _contains_any(text, *phrases):
            return priority
    return None


def _extract_severity(text: str) -> str | None:
    if "شدت" not in text:
        return None
    for severity, phrases in _SEVERITY_PHRASES:
        if _contains_any(text, *phrases):
            return severity
    return None


def _extract_role(text: str) -> str | None:
    for role in _ROLE_PHRASES:
        if role in text:
            return role.replace("‌", " ")
    return None


def _clean_value(value: str | None) -> str | None:
    if not value:
        return None
    value = re.split(r"[،,؛;]", value, maxsplit=1)[0]
    value = re.sub(r"^\s*[:：=]\s*", "", value)
    value = re.sub(r"^(است|باشد|رو|را|به|برای)\s+", "", value.strip())
    value = re.sub(
        r"\s+(است|باشد|بشه|شود|کن|بکن|تغییر بده|عوض کن|ثبت کن|بساز|ایجاد کن|اضافه کن)\s*$",
        "", value.strip(),
    )
    value = value.strip(" .؟?")
    return value or None


def _labeled_value(text: str, labels: tuple[str, ...]) -> str | None:
    """مقدار بعد از برچسب تا ویرگول یا برچسب شناخته‌شده بعدی."""
    best = None
    for label in labels:
        match = re.search(r"(?:^|[\s،,:؛])" + re.escape(label) + r"\s*[:：]?\s+", text)
        if match and (best is None or match.start() < best[0]):
            best = (match.start(), match.end())
    if best is None:
        return None
    rest = text[best[1]:]
    # قطع در برچسب بعدی
    cut = len(rest)
    for _, variants in _FIELD_LABELS:
        for variant in variants:
            idx = rest.find(" " + variant + " ")
            if 0 <= idx < cut:
                cut = idx
    return _clean_value(rest[:cut])


def _extract_fields(text: str, result: dict) -> None:
    for key, labels in _FIELD_LABELS:
        if result.get(key) is None:
            result[key] = _labeled_value(text, labels)
    mobile = _MOBILE_RE.search(text.replace(" ", "").replace("-", ""))
    if mobile:
        result["mobile"] = mobile.group(1)
    email = _EMAIL_RE.search(text)
    if email:
        result["email"] = email.group(0)
    if result.get("username"):
        token = re.search(r"[A-Za-z0-9._-]{3,64}", result["username"])
        result["username"] = token.group(0) if token else result["username"]
    if result.get("roleQuery"):
        result["roleQuery"] = _extract_role(result["roleQuery"]) or result["roleQuery"]


def _name_after_new_equipment(text: str) -> str | None:
    match = re.search(
        r"(?:دستگاه|تجهیز)\s+(?:جدید\s+)?(.+?)\s+(?:ثبت کن|بساز|ایجاد کن|اضافه کن)\b",
        text,
    )
    if not match:
        return None
    name = _clean_value(match.group(1))
    if name and name not in ("جدید",) and "دستور" not in name:
        return name
    return None


def _extract_person(text: str) -> str | None:
    patterns = (
        r"(?:تخصیص|ارجاع)\s*(?:بده|کن|بدید|کنید)?\s*به\s+(.+)$",
        r"به\s+(.+?)\s+(?:تخصیص|ارجاع)\s*(?:بده|کن|بدید|کنید)?\b",
        r"(?:مسئول|تکنسین|سرپرست)(?:\s+دستور کار|\s+حکم کار|\s+درخواست)?"
        r"(?:\s+WO-\d+|\s+REQ-\d+)?\s*(?:رو|را)\s+(.+?)\s+(?:کن|بشه|شود)\b",
    )
    for pattern in patterns:
        matches = list(re.finditer(pattern, text, re.IGNORECASE))
        # در «به دستور کار تبدیل کن و به محمد ارجاع بده» بهِ دوم درست است؛
        # کوتاه‌ترین گرفتن، شخص واقعی را می‌دهد.
        match = min(matches, key=lambda m: len(m.group(1))) if matches else None
        if match:
            person = _clean_value(match.group(1))
            if person:
                person = re.sub(r"\b(WO|REQ)-\d+\b", "", person, flags=re.I)
                person = re.sub(r"^(دستور کار|حکم کار|درخواست تعمیر|درخواست)\s+", "", person)
                # «به دستور کار تبدیل کن و به محمد ارجاع بده»: شخص بعد از بهِ آخر است.
                if " به " in person:
                    person = person.rsplit(" به ", 1)[1]
                return person.strip(" .؟?") or None
    return None


def _value_after_ro(text: str) -> str | None:
    match = re.search(
        r"(?:رو|را)\s+(?:به\s+)?(.+?)\s+"
        r"(?:تغییر بده|عوض کن|کن|بکن|بشه|شود|منتقل کن|ببر)\b",
        text,
    )
    return _clean_value(match.group(1)) if match else None


def _equipment_query_for_edit(text: str, field_labels: tuple[str, ...]) -> str | None:
    code = _EQUIPMENT_CODE_RE.search(text)
    if code:
        return code.group(1).upper()
    part = re.split(r"(?:رو|را)\s+", text, maxsplit=1)[0]
    for label in field_labels:
        part = part.replace(label, " ")
    part = re.sub(r"\b(دستگاه|تجهیز|ویرایش|همون|همان|این)\b", " ", part)
    part = re.sub(r"\s+", " ", part).strip(" :،,")
    return part or None


def _extract_edit(text: str, result: dict):
    """ویرایش رکورد: (intent, editField, editValue) یا None."""
    change = _contains_any(
        text, "تغییر بده", "عوض کن", "منتقل کن", "ببر", "بشه", "شود",
    ) or bool(re.search(r"(?:رو|را)\s+.+\s+کن\b", text))
    if not change:
        return None
    value = _value_after_ro(text)

    # دستور کار
    if result["workOrderNo"] or "دستور کار" in text or "حکم کار" in text:
        if "اولویت" in text:
            priority = result["priority"] or _priority_of(value)
            if priority:
                result["priority"] = priority
                return "EDIT_WORK_ORDER", "PRIORITY", priority
        if "سرپرست" in text:
            person = _extract_person(text) or value
            result["personQuery"] = person
            return "EDIT_WORK_ORDER", "SUPERVISOR", person
        if "علت تاخیر" in text or "علت تأخیر" in text:
            return "EDIT_WORK_ORDER", "DELAY_REASON", value or result["description"]
        if "شرح نتیجه" in text:
            return "EDIT_WORK_ORDER", "COMPLETION_NOTES", value or result["description"]
        if "وضعیت" in text:
            status = _wo_status_of(value) or _extract_target_status(text)
            if status:
                result["targetStatus"] = status
                return "EDIT_WORK_ORDER", "STATUS", status
        return None

    # درخواست تعمیر
    if result["repairRequestNo"] or "درخواست" in text:
        if "شدت" in text:
            severity = result["severity"] or _severity_of(value)
            if severity:
                result["severity"] = severity
                return "EDIT_REPAIR_REQUEST", "SEVERITY", severity
        if "سرپرست" in text or "ارجاع" in text:
            person = _extract_person(text) or value
            result["personQuery"] = person
            return "EDIT_REPAIR_REQUEST", "SUPERVISOR", person
        if "شرح" in text:
            return "EDIT_REPAIR_REQUEST", "DESCRIPTION", value or result["description"]
        return None

    # دستگاه
    if "محل" in text or "مکان" in text or "منتقل کن" in text:
        location = value or result["locationQuery"]
        if location and _contains_any(text, "محل", "مکان", "منتقل", "ببر"):
            result["locationQuery"] = location
            result["equipmentQuery"] = (
                None if result["reference"]
                else _equipment_query_for_edit(text, ("محل", "مکان"))
            )
            return "EDIT_EQUIPMENT", "LOCATION", location
    if "وضعیت" in text:
        status = _eq_status_of(value) or _eq_status_of(text)
        if status:
            result["equipmentQuery"] = (
                None if result["reference"]
                else _equipment_query_for_edit(text, ("وضعیت",))
            )
            return "EDIT_EQUIPMENT", "STATUS", status
    if "مسئول" in text:
        person = value or result["personQuery"]
        result["personQuery"] = person
        result["equipmentQuery"] = (
            None if result["reference"]
            else _equipment_query_for_edit(text, ("مسئول",))
        )
        return "EDIT_EQUIPMENT", "RESPONSIBLE", person
    for label, field, key in (
        ("نام دستگاه", "NAME", "equipmentName"),
        ("مدل", "MODEL", "model"),
        ("سریال", "SERIAL", "serialNo"),
        ("سازنده", "MANUFACTURER", "manufacturerQuery"),
        ("دسته", "CATEGORY", "categoryQuery"),
    ):
        if label in text:
            new_value = value or result.get(key)
            result["equipmentQuery"] = (
                None if result["reference"]
                else _equipment_query_for_edit(text, (label,))
            )
            return "EDIT_EQUIPMENT", field, new_value
    return None


def _priority_of(value: str | None) -> str | None:
    if not value:
        return None
    for priority, phrases in _PRIORITY_PHRASES:
        if _contains_any(value, *phrases):
            return priority
    return None


def _severity_of(value: str | None) -> str | None:
    if not value:
        return None
    for severity, phrases in _SEVERITY_PHRASES:
        if _contains_any(value, *phrases):
            return severity
    return None


def _eq_status_of(value: str | None) -> str | None:
    if not value:
        return None
    for status, phrases in _EQ_STATUS_PHRASES:
        if _contains_any(value.lower(), *phrases):
            return status
    return None


def _wo_status_of(value: str | None) -> str | None:
    if not value:
        return None
    mapping = (
        ("WAITING_PART", ("در انتظار قطعه",)),
        ("WAITING_DECISION", ("در انتظار تصمیم",)),
        ("IN_PROGRESS", ("در حال انجام",)),
        ("DONE", ("انجام شده", "انجام‌شده")),
        ("ASSIGNED", ("ارجاع شده", "ارجاع‌شده", "تخصیص یافته")),
        ("NEW", ("جدید",)),
        ("CLOSED", ("بسته شده", "بسته‌شده", "بسته")),
    )
    for status, phrases in mapping:
        if _contains_any(value, *phrases):
            return status
    return None


def _extract_description(raw: str, text: str) -> str | None:
    for marker in ("شرح:", "شرح ", "خرابی:", "به دلیل", "چون"):
        idx = text.find(marker)
        if idx >= 0:
            description = text[idx + len(marker):].strip(" :،,")
            if description:
                return description
    if "،" in raw:
        tail = _normalize(raw.split("،", 1)[1])
        if tail:
            return tail
    return None


def _reason_after_comma(raw: str, text: str) -> str | None:
    if "،" in raw:
        tail = _normalize(raw.split("،", 1)[1])
        tail = re.sub(r"^دلیل\s*[:：]?\s*", "", tail)
        return tail or None
    return None


def _extract_equipment_query(text: str) -> str | None:
    code = _EQUIPMENT_CODE_RE.search(text)
    if code:
        return code.group(1).upper()
    part = re.split(r"[،,:؛]", text, maxsplit=1)[0]
    for marker in ("شرح", "خرابی", "به دلیل", "چون"):
        idx = part.find(marker)
        if idx > 0:
            part = part[:idx]
    query = f" {part} "
    for phrase in _QUERY_STOP_PHRASES:
        query = query.replace(f" {phrase} ", " ")
    query = re.sub(r"\s+", " ", query).strip(" .؟?")
    return query or None
