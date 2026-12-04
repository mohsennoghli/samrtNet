"""اتصال چت دستیار به OpenAI؛ ابزارها همان روتین‌های همین سرویس پایتون‌اند.

اگر کلید OPENAI_API_KEY تنظیم نشده باشد، یا بسته openai نصب نباشد، یا تماس
با مدل خطا بدهد، llm_chat مقدار None برمی‌گرداند تا مفسر قانون‌محور
(services.assistant.chat) جایگزین شود؛ پس چت هیچ‌وقت به‌خاطر مدل از کار
نمی‌افتد. ایمپورت openai عمداً داخل تابع است تا سرویس بدون آن هم بالا بیاید.
"""

import json
import os

from app.rules import EQ_STATUS_FA, WO_STATUS_FA
from app.schemas import RepairRequestCreate
from app.services import assistant as assistant_service
from app.services import equipment as equipment_service
from app.services import pm_plans as pm_service
from app.services import repair_requests as request_service
from app.services import work_orders as wo_service

SYSTEM_PROMPT = """تو دستیار هوشمند «نگهدار سلامت» هستی؛ سامانه نگهداشت تجهیزات بیمارستانی.
به فارسی و کوتاه جواب بده.
برای انجام کارها فقط از ابزارها استفاده کن؛ هرگز شماره دستور کار، نام تجهیز یا تاریخ را از خودت نساز.
ابزارها:
- search_equipment: جستجوی تجهیز با نام یا کد
- get_equipment_info: اطلاعات کامل یک تجهیز با شناسه آن
- create_work_order: صدور دستور کار برای تجهیز با شناسه آن
- get_accreditation_summary: خلاصه گزارش اعتباربخشی
- list_open_work_orders: دستور کارهای باز
- list_overdue_pm: سرویس‌های سررسیدگذشته
اگر کاربر دستگاهی را با نام گفت، اول با search_equipment پیداش کن، بعد ابزار مناسب را صدا بزن.
اگر چیزی را نفهمیدی، بگو کدام کارها را بلدی.
"""

TOOLS = [
    {
        "type": "function",
        "function": {
            "name": "search_equipment",
            "description": "جستجوی تجهیز با نام، کد یا شماره سریال؛ فهرست تجهیزات پیدا شده را برمی‌گرداند",
            "parameters": {
                "type": "object",
                "properties": {"query": {"type": "string", "description": "نام یا کد یا شماره سریال تجهیز"}},
                "required": ["query"],
            },
        },
    },
    {
        "type": "function",
        "function": {
            "name": "get_equipment_info",
            "description": "اطلاعات کامل یک تجهیز با شناسه آن؛ نام، کد، وضعیت، دسته، مدل و مکان را برمی‌گرداند",
            "parameters": {
                "type": "object",
                "properties": {"equipment_id": {"type": "integer", "description": "شناسه عددی تجهیز"}},
                "required": ["equipment_id"],
            },
        },
    },
    {
        "type": "function",
        "function": {
            "name": "create_work_order",
            "description": "صدور دستور کار برای یک تجهیز؛ درخواست تعمیر ثبت و بلافاصله به دستور کار تبدیل می‌شود",
            "parameters": {
                "type": "object",
                "properties": {
                    "equipment_id": {"type": "integer", "description": "شناسه عددی تجهیز"},
                    "description": {"type": "string", "description": "شرح خرابی یا خواسته کاربر"},
                },
                "required": ["equipment_id"],
            },
        },
    },
    {
        "type": "function",
        "function": {
            "name": "get_accreditation_summary",
            "description": "خلاصه گزارش اعتباربخشی بیمارستان؛ تعداد تجهیزات، دستور کارهای باز، سرویس‌های سررسیدگذشته و موارد دیگر",
            "parameters": {"type": "object", "properties": {}},
        },
    },
    {
        "type": "function",
        "function": {
            "name": "list_open_work_orders",
            "description": "فهرست دستور کارهای باز؛ انجام‌شده و بسته‌شده در آن نیست",
            "parameters": {"type": "object", "properties": {}},
        },
    },
    {
        "type": "function",
        "function": {
            "name": "list_overdue_pm",
            "description": "برنامه‌های سرویس دوره‌ای فعال که سررسیدشان گذشته است",
            "parameters": {"type": "object", "properties": {}},
        },
    },
]


def llm_chat(user_id: int, message: str) -> dict | None:
    """چت با OpenAI؛ در صورت نبود کلید/بسته/خطا، None تا مفسر قانون‌محور جایگزین شود."""
    api_key = os.environ.get("OPENAI_API_KEY", "").strip()
    if not api_key:
        return None
    try:
        from openai import OpenAI
    except ImportError:
        return None
    model = os.environ.get("OPENAI_MODEL", "gpt-4o-mini").strip() or "gpt-4o-mini"
    try:
        client = OpenAI(api_key=api_key)
        actions: list = []
        messages: list = [
            {"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": message},
        ]
        for _ in range(5):
            response = client.chat.completions.create(
                model=model, messages=messages, tools=TOOLS, tool_choice="auto"
            )
            reply = response.choices[0].message
            if not reply.tool_calls:
                text = (reply.content or "").strip() or "پاسخی نگرفتم؛ دوباره تلاش کن."
                return {"reply": text, "actions": actions}
            messages.append(reply)
            for call in reply.tool_calls:
                content = _run_tool(call.function.name, call.function.arguments, user_id, message, actions)
                messages.append({"role": "tool", "tool_call_id": call.id, "content": content})
        return {"reply": "انجام شد.", "actions": actions}
    except Exception:
        return None


def _run_tool(name: str, arguments_json: str, user_id: int, raw_message: str, actions: list) -> str:
    try:
        args = json.loads(arguments_json or "{}")
    except json.JSONDecodeError:
        args = {}
    if name == "search_equipment":
        found = equipment_service.search(str(args.get("query", "")))
        return json.dumps(
            [{"id": e["id"], "name": e["name"], "code": e["code"]} for e in found],
            ensure_ascii=False,
        )
    if name == "get_equipment_info":
        equipment_id = int(args["equipment_id"])
        e = equipment_service.get_by_id(equipment_id)
        status = e["status"]
        status_fa = EQ_STATUS_FA.get(status, status) if status else "نامشخص"
        text = (
            f"«{e['name']}»\n"
            f"کد: {e['code']}\n"
            f"وضعیت: {status_fa}\n"
            + (f"دسته: {e['categoryName']}\n" if e.get("categoryName") else "")
            + (f"مدل: {e['model']}\n" if e.get("model") else "")
            + (f"مکان: {e['locationName']}" if e.get("locationName") else "")
        )
        actions.append(
            {"type": "equipment", "label": "مشاهده پرونده کامل تجهیز", "workOrderId": None, "equipmentId": e["id"]}
        )
        return text.strip()
    if name == "create_work_order":
        equipment_id = int(args["equipment_id"])
        description = str(args.get("description") or "").strip() or f"درخواست ثبت‌شده از طریق دستیار هوشمند: {raw_message}"
        request = request_service.create(
            RepairRequestCreate(
                equipmentId=equipment_id,
                requesterId=user_id,
                severity="TOLERABLE",
                description=description,
            )
        )
        wo = request_service.convert_to_work_order(request["id"])
        actions.append(
            {"type": "work-order", "label": "مشاهده دستور کار", "workOrderId": wo["id"], "equipmentId": equipment_id}
        )
        eq = equipment_service.get_by_id(equipment_id)
        return f"دستور کار {wo['woNo']} برای «{eq['name']}» صادر شد."
    if name == "get_accreditation_summary":
        actions.append({"type": "report", "label": "مشاهده گزارش کامل", "workOrderId": None, "equipmentId": None})
        return assistant_service.get_accreditation_summary()
    if name == "list_open_work_orders":
        open_orders = wo_service.list_open()
        actions.append({"type": "work-order", "label": "مشاهده دستور کارها", "workOrderId": None, "equipmentId": None})
        if not open_orders:
            return "در حال حاضر هیچ دستور کار بازی نیست."
        lines = "\n".join(
            f"• {w['woNo']} — {w['equipmentName']} ({WO_STATUS_FA.get(w['status'], w['status'])})"
            for w in open_orders[:5]
        )
        more = f"\nو {len(open_orders) - 5} مورد دیگر…" if len(open_orders) > 5 else ""
        return f"{len(open_orders)} دستور کار باز داریم:\n{lines}{more}"
    if name == "list_overdue_pm":
        overdue = pm_service.list_overdue()
        if not overdue:
            return "هیچ سرویس سررسیدگذشته‌ای نیست."
        lines = "\n".join(f"• {p['equipmentName']} — سررسید {p['nextDueDate']}" for p in overdue[:5])
        more = f"\nو {len(overdue) - 5} مورد دیگر…" if len(overdue) > 5 else ""
        return f"{len(overdue)} سرویس سررسیدگذشته داریم:\n{lines}{more}"
    return "ابزار ناشناخته."
