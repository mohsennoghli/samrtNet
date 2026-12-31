"""تست مفسر فرمان فارسی چت — فقط assert، بدون pytest و بدون دیتابیس.

اجرا: python3 tests/test_command_parser.py
"""

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from app.assistant.command_parser import parse_command


def test_create_work_order_with_hokm_kar():
    parsed = parse_command("برای ونتیلاتور ICU حکم کار بزن")
    assert parsed["intent"] == "CREATE_WORK_ORDER"
    assert parsed["equipmentQuery"] == "ونتیلاتور ICU"


def test_create_work_order_by_code():
    parsed = parse_command("حکم کار برای MED-0001 صادر کن")
    assert parsed["intent"] == "CREATE_WORK_ORDER"
    assert parsed["equipmentQuery"] == "MED-0001"


def test_create_repair_request_with_description():
    parsed = parse_command(
        "برای مانیتور علائم حیاتی درخواست تعمیر ثبت کن، آلارم کاذب می‌دهد"
    )
    assert parsed["intent"] == "CREATE_REPAIR_REQUEST"
    assert parsed["equipmentQuery"] == "مانیتور علائم حیاتی"
    assert parsed["description"] == "آلارم کاذب می دهد"


def test_word_order_does_not_matter():
    # جابه‌جایی کلمات نباید فرمان را خراب کند (مفسر بدون LLM).
    for sentence in (
        "حکم کار برای ونتیلاتور ICU بزن",
        "ونتیلاتور ICU رو حکم کار بزن براش",
        "بزن یه دستور کار واسه ونتیلاتور ICU",
        "برای ونتیلاتور ICU یه حکم کار صادر کن",
    ):
        parsed = parse_command(sentence)
        assert parsed["intent"] == "CREATE_WORK_ORDER", sentence
        assert parsed["equipmentQuery"] == "ونتیلاتور ICU", sentence

    parsed = parse_command("ثبت کن یه درخواست تعمیر واسه مانیتور علائم حیاتی")
    assert parsed["intent"] == "CREATE_REPAIR_REQUEST"
    assert parsed["equipmentQuery"] == "مانیتور علائم حیاتی"

    parsed = parse_command("شروع کن دستور کار WO-0006 رو")
    assert parsed["intent"] == "UPDATE_WORK_ORDER_STATUS"
    assert parsed["workOrderNo"] == "WO-0006"
    assert parsed["targetStatus"] == "IN_PROGRESS"


def test_list_repair_requests():
    parsed = parse_command("درخواست‌های تعمیر رو نشون بده")
    assert parsed["intent"] == "LIST_REPAIR_REQUESTS"


def test_update_work_order_status():
    parsed = parse_command("دستور کار WO-0006 رو شروع کن")
    assert parsed["intent"] == "UPDATE_WORK_ORDER_STATUS"
    assert parsed["workOrderNo"] == "WO-0006"
    assert parsed["targetStatus"] == "IN_PROGRESS"

    parsed = parse_command("حکم کار شماره ۲ رو با ۱.۵ ساعت انجام‌شده کن")
    assert parsed["intent"] == "UPDATE_WORK_ORDER_STATUS"
    assert parsed["workOrderNo"] == "WO-0002"
    assert parsed["targetStatus"] == "DONE"
    assert parsed["laborHours"] == 1.5

    parsed = parse_command("WO-0003 را ببند")
    assert parsed["targetStatus"] == "CLOSED"


def test_lists_and_info():
    assert parse_command("دستور کارهای باز چیه؟")["intent"] == "LIST_OPEN_WORK_ORDERS"
    assert parse_command("لیست تجهیزات رو بگو")["intent"] == "LIST_EQUIPMENT"
    assert parse_command("کدوم سرویس‌ها سررسیدشون گذشته؟")["intent"] == "LIST_OVERDUE_PM"
    assert parse_command("سرویس‌های نزدیک رو نشون بده")["intent"] == "LIST_UPCOMING_PM"
    assert parse_command("گزارش اعتباربخشی رو نشون بده")["intent"] == "ACCREDITATION_REPORT"

    parsed = parse_command("اطلاعات مانیتور بیمار رو بگو")
    assert parsed["intent"] == "EQUIPMENT_INFO"
    assert parsed["equipmentQuery"] == "مانیتور بیمار"


def test_delete_is_unsupported_and_unknown():
    assert parse_command("ونتیلاتور رو حذف کن")["intent"] == "UNSUPPORTED_DELETE"
    assert parse_command("هوا امروز چطوره؟")["intent"] == "UNKNOWN"
    assert parse_command("")["intent"] == "GREETING"


def test_create_equipment_and_user():
    parsed = parse_command(
        "دستگاه جدید بساز: نام مانیتور تست، دسته مانیتورینگ، محل ICU، "
        "سازنده Philips، مدل MX500، سریال SN-123"
    )
    assert parsed["intent"] == "CREATE_EQUIPMENT"
    assert parsed["equipmentName"] == "مانیتور تست"
    assert parsed["categoryQuery"] == "مانیتورینگ"
    assert parsed["locationQuery"] == "ICU"
    assert parsed["manufacturerQuery"] == "Philips"
    assert parsed["model"] == "MX500"
    assert parsed["serialNo"] == "SN-123"

    parsed = parse_command(
        "کاربر جدید بساز: نام رضا احمدی، نام کاربری reza.ahmadi، نقش تکنسین، "
        "بخش ICU، تلفن 09123456789، ایمیل reza@example.ir"
    )
    assert parsed["intent"] == "CREATE_USER"
    assert parsed["fullName"] == "رضا احمدی"
    assert parsed["username"] == "reza.ahmadi"
    assert parsed["roleQuery"] == "تکنسین"
    assert parsed["department"] == "ICU"
    assert parsed["mobile"] == "09123456789"
    assert parsed["email"] == "reza@example.ir"


def test_assign_convert_reject_by_number():
    parsed = parse_command("دستور کار WO-0007 رو به محمد کریمی تخصیص بده")
    assert parsed["intent"] == "ASSIGN_WORK_ORDER"
    assert parsed["workOrderNo"] == "WO-0007"
    assert parsed["personQuery"] == "محمد کریمی"

    parsed = parse_command(
        "درخواست REQ-0001 رو با اولویت بالا به دستور کار تبدیل کن "
        "و به محمد کریمی ارجاع بده"
    )
    assert parsed["intent"] == "CONVERT_REPAIR_REQUEST"
    assert parsed["repairRequestNo"] == "REQ-0001"
    assert parsed["priority"] == "HIGH"
    assert parsed["personQuery"] == "محمد کریمی"

    parsed = parse_command("درخواست REQ-0005 رو رد کن، دلیل: تکراری است")
    assert parsed["intent"] == "REJECT_REPAIR_REQUEST"
    assert parsed["repairRequestNo"] == "REQ-0005"
    assert parsed["description"] == "تکراری"


def test_edit_records_and_reference():
    parsed = parse_command("محل مانیتور علائم حیاتی رو به CCU تغییر بده")
    assert parsed["intent"] == "EDIT_EQUIPMENT"
    assert parsed["editField"] == "LOCATION"
    assert parsed["editValue"] == "CCU"
    assert parsed["equipmentQuery"] == "مانیتور علائم حیاتی"

    parsed = parse_command("وضعیت چیلر مرکزی رو متوقف کن")
    assert parsed["intent"] == "EDIT_EQUIPMENT"
    assert parsed["editField"] == "STATUS"
    assert parsed["editValue"] == "STOPPED"

    parsed = parse_command("مسئول ونتیلاتور ICU رو محمد کریمی کن")
    assert parsed["intent"] == "EDIT_EQUIPMENT"
    assert parsed["editField"] == "RESPONSIBLE"
    assert parsed["personQuery"] == "محمد کریمی"

    parsed = parse_command("اولویت دستور کار WO-0007 رو بالا کن")
    assert parsed["intent"] == "EDIT_WORK_ORDER"
    assert parsed["editField"] == "PRIORITY"
    assert parsed["priority"] == "HIGH"

    parsed = parse_command("شدت درخواست REQ-0001 رو بحرانی کن")
    assert parsed["intent"] == "EDIT_REPAIR_REQUEST"
    assert parsed["editField"] == "SEVERITY"
    assert parsed["severity"] == "FULL_STOP"

    parsed = parse_command("شرح درخواست REQ-0001 رو به آلارم کاذب تغییر بده")
    assert parsed["intent"] == "EDIT_REPAIR_REQUEST"
    assert parsed["editField"] == "DESCRIPTION"
    assert parsed["editValue"] == "آلارم کاذب"

    parsed = parse_command("محل همون رو CCU کن")
    assert parsed["intent"] == "EDIT_EQUIPMENT"
    assert parsed["reference"] is True
    assert parsed["editValue"] == "CCU"

    parsed = parse_command("همون رو شروع کن")
    assert parsed["intent"] == "UPDATE_WORK_ORDER_STATUS"
    assert parsed["reference"] is True
    assert parsed["targetStatus"] == "IN_PROGRESS"


def test_confirm_cancel_draft_and_password():
    assert parse_command("تایید کن")["intent"] == "CONFIRM_PENDING"
    assert parse_command("لغو کن")["intent"] == "CANCEL_PENDING"

    parsed = parse_command("نام مانیتور تست، دسته مانیتورینگ، محل ICU")
    assert parsed["intent"] == "DRAFT_FIELDS"
    assert parsed["equipmentName"] == "مانیتور تست"
    assert parsed["categoryQuery"] == "مانیتورینگ"
    assert parsed["locationQuery"] == "ICU"

    parsed = parse_command(
        "کاربر جدید بساز: نام تست، نام کاربری test18، نقش تکنسین، "
        "تلفن 09123456789، رمز عبور secret123"
    )
    assert parsed["intent"] == "UNSUPPORTED_PASSWORD"
    assert "secret123" not in parsed["normalizedText"]


if __name__ == "__main__":
    test_create_work_order_with_hokm_kar()
    test_create_work_order_by_code()
    test_create_repair_request_with_description()
    test_word_order_does_not_matter()
    test_list_repair_requests()
    test_update_work_order_status()
    test_lists_and_info()
    test_delete_is_unsupported_and_unknown()
    test_create_equipment_and_user()
    test_assign_convert_reject_by_number()
    test_edit_records_and_reference()
    test_confirm_cancel_draft_and_password()
    print("OK")
