"""دستیار هوشمند؛ معادل AssistantServiceImpl و AssistantTools جاوا.

مفسر قانون‌محور فارسی؛ پیام کاربر را به یک ابزار نگاشت می‌کند و ابزارها
مستقیم روتین‌های همین سرویس پایتون را صدا می‌زنند (بدون هیچ HTTP به جاوا).

توجه — اصلاح یک باگ جاوا: AssistantTools جاوا برای ساخت درخواست تعمیر،
شدت "MEDIUM" می‌فرستد، در حالی که RequestSeverity جاوا فقط
FULL_STOP/DEGRADED/TOLERABLE دارد و valueOf("MEDIUM") خطا می‌دهد؛ یعنی
صدور دستور کار در چت جاوا همیشه ناموفق است. اینجا شدت درست (TOLERABLE)
فرستاده می‌شود که به اولویت MEDIUM نگاشت می‌شود — همان قصد جاوا.
"""

from app.rules import (
    EQ_STATUS_FA,
    WO_STATUS_FA,
    extract_equipment_name,
    normalize_persian,
    strip_command_words,
)
from app.schemas import RepairRequestCreate
from app.services import equipment as equipment_service
from app.services import pm_plans as pm_service
from app.services import repair_requests as request_service
from app.services import reports as report_service
from app.services import work_orders as wo_service


def help_text() -> str:
    """راهنمای کارهایی که دستیار می‌تواند انجام دهد."""
    return (
        "کارهایی که می‌توانم انجام دهم:\n"
        "• صدور دستور کار: «برای ونتیلاتور ICU دستور کار بزن»\n"
        "• گزارش اعتباربخشی: «گزارش اعتباربخشی رو نشون بده»\n"
        "• دستور کارهای باز: «دستور کارهای باز چیه؟»\n"
        "• سرویس‌های عقب‌افتاده: «کدوم سرویس‌ها سررسیدشون گذشته؟»\n"
        "• اطلاعات تجهیز: «اطلاعات مانیتور بیمار رو بگو»"
    )


def get_accreditation_summary() -> str:
    """خلاصه گزارش اعتباربخشی به‌صورت متن فارسی."""
    pack = report_service.get_accreditation_pack()
    open_work_orders = sum(pack["openWorkOrdersByStatus"].values())
    return (
        "گزارش اعتباربخشی:\n"
        f"تجهیزات (کل): {pack['equipmentTotal']}\n"
        f"دستور کارهای باز: {open_work_orders}\n"
        f"برنامه‌های PM فعال: {pack['pmTotal']}\n"
        f"سرویس‌های سررسید گذشته: {pack['pmOverdue']}\n"
        f"سرویس سررسید در ۳۰ روز آینده: {pack['pmDueIn30Days']}\n"
        f"فراخوان‌های باز: {pack['openRecalls']}\n"
        f"قراردادهای منقضی در ۹۰ روز آینده: {pack['contractsExpiringIn90Days']}"
    )


def create_work_order_for_equipment(equipment_id: int, requester_id: int, description: str) -> dict:
    """صدور دستور کار برای یک تجهیز؛ از مسیر فاز ۱ می‌رود:
    درخواست تعمیر ثبت و بلافاصله به دستور کار تبدیل می‌شود."""
    request = request_service.create(
        RepairRequestCreate(
            equipmentId=equipment_id,
            requesterId=requester_id,
            severity="TOLERABLE",
            description=description,
        )
    )
    return request_service.convert_to_work_order(request["id"])


def chat(user_id: int, message: str | None) -> dict:
    raw = (message or "").strip()
    if not raw:
        return _reply(f"سلام! چه کاری برات انجام بدم؟ {help_text()}", [])
    # اول مدل زبانی (OpenAI)؛ اگر کلید نیست یا تماس خطا داد، مفسر قانون‌محور پایین جایگزین می‌شود.
    from app import llm

    llm_result = llm.llm_chat(user_id, raw)
    if llm_result is not None:
        return llm_result
    text = normalize_persian(raw)

    if (
        "راهنما" in text
        or "کمک" in text
        or "چه کار" in text
        or "چیکار" in text
        or "چی کار" in text
    ):
        return _reply(help_text(), [])
    if ("سلام" in text or "درود" in text) and len(text) < 12:
        return _reply(f"سلام! خوشحالم که اینجایی. {help_text()}", [])
    if "دستور کار" in text:
        if _contains_any(text, "بزن", "بساز", "ثبت", "ایجاد", "صادر", "باز کن"):
            return _create_work_order(user_id, raw, text)
        return _list_open_work_orders()
    if "گزارش" in text or "اعتباربخشی" in text:
        return _reply(
            get_accreditation_summary(),
            [{"type": "report", "label": "مشاهده گزارش کامل", "workOrderId": None, "equipmentId": None}],
        )
    if (
        "سررسید" in text
        or "عقب افتاده" in text
        or ("سرویس" in text and "گذشته" in text)
    ):
        return _list_overdue_pm()
    if "اطلاعات" in text or "پیدا کن" in text or "جستجو" in text:
        return _equipment_info(strip_command_words(text))
    return _reply(f"متوجه منظورت نشدم؛ فعلاً این کارها رو بلدم:\n{help_text()}", [])


def _create_work_order(user_id: int, raw: str, text: str) -> dict:
    query = extract_equipment_name(text)
    if not query:
        return _reply(
            "برای کدوم دستگاه دستور کار بزنم؟ اسم دستگاه رو بگو؛ مثلاً «برای ونتیلاتور ICU دستور کار بزن».",
            [],
        )
    found = equipment_service.search(query)
    if not found:
        return _reply(
            f"دستگاهی به اسم «{query}» پیدا نکردم؛ اسمش رو چک کن یا از لیست تجهیزات، کد دستگاه رو بگو.",
            [],
        )
    if len(found) > 1:
        names = "\n".join(f"• {e['name']} ({e['code']})" for e in found[:5])
        return _reply(f"چند دستگاه شبیه «{query}» پیدا شد؛ کدوم‌یکی؟\n{names}", [])
    eq = found[0]
    wo = create_work_order_for_equipment(
        eq["id"], user_id, f"درخواست ثبت‌شده از طریق دستیار هوشمند: {raw}"
    )
    return _reply(
        f"دستور کار {wo['woNo']} برای «{eq['name']}» صادر شد.",
        [
            {
                "type": "work-order",
                "label": "مشاهده دستور کار",
                "workOrderId": wo["id"],
                "equipmentId": eq["id"],
            }
        ],
    )


def _list_open_work_orders() -> dict:
    open_orders = wo_service.list_open()
    if not open_orders:
        return _reply("در حال حاضر هیچ دستور کار بازی نیست. همه‌چیز تحت کنترله.", [])
    lines = "\n".join(
        f"• {w['woNo']} — {w['equipmentName']} "
        f"({WO_STATUS_FA.get(w['status'], w['status'])})"
        for w in open_orders[:5]
    )
    more = f"\nو {len(open_orders) - 5} مورد دیگر…" if len(open_orders) > 5 else ""
    return _reply(
        f"{len(open_orders)} دستور کار باز داریم:\n{lines}{more}",
        [
            {
                "type": "work-order",
                "label": "مشاهده دستور کارها",
                "workOrderId": None,
                "equipmentId": None,
            }
        ],
    )


def _list_overdue_pm() -> dict:
    overdue = pm_service.list_overdue()
    if not overdue:
        return _reply("هیچ سرویس سررسیدگذشته‌ای نیست؛ برنامه‌های PM سر وقت هستن.", [])
    lines = "\n".join(
        f"• {p['equipmentName']} — سررسید {p['nextDueDate']}" for p in overdue[:5]
    )
    more = f"\nو {len(overdue) - 5} مورد دیگر…" if len(overdue) > 5 else ""
    return _reply(f"{len(overdue)} سرویس سررسیدگذشته داریم:\n{lines}{more}", [])


def _equipment_info(query: str) -> dict:
    if not query:
        return _reply(
            "اطلاعات کدوم دستگاه رو می‌خوای؟ اسمش رو بگو؛ مثلاً «اطلاعات مانیتور بیمار رو بگو».",
            [],
        )
    found = equipment_service.search(query)
    if not found:
        return _reply(f"دستگاهی به اسم «{query}» پیدا نکردم.", [])
    if len(found) > 1:
        names = "\n".join(f"• {e['name']} ({e['code']})" for e in found[:5])
        return _reply(f"چند دستگاه شبیه «{query}» پیدا شد:\n{names}", [])
    e = found[0]
    status = e["status"]
    status_fa = EQ_STATUS_FA.get(status, status) if status else "نامشخص"
    reply_text = (
        f"«{e['name']}»\n"
        f"کد: {e['code']}\n"
        f"وضعیت: {status_fa}\n"
        + (f"دسته: {e['categoryName']}\n" if e.get("categoryName") else "")
        + (f"مدل: {e['model']}\n" if e.get("model") else "")
        + (f"مکان: {e['locationName']}" if e.get("locationName") else "")
    )
    return _reply(
        reply_text.strip(),
        [
            {
                "type": "equipment",
                "label": "مشاهده پرونده کامل تجهیز",
                "workOrderId": None,
                "equipmentId": e["id"],
            }
        ],
    )


def _contains_any(text: str, *words: str) -> bool:
    return any(w in text for w in words)


def _reply(text: str, actions: list) -> dict:
    return {"reply": text, "actions": actions}
