"""تست مفسر فرمان فارسی چت — فقط assert، بدون pytest و بدون دیتابیس.

اجرا: python3 tests/test_command_parser.py
"""

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from app.command_parser import parse_command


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


if __name__ == "__main__":
    test_create_work_order_with_hokm_kar()
    test_create_work_order_by_code()
    test_create_repair_request_with_description()
    test_word_order_does_not_matter()
    test_list_repair_requests()
    test_update_work_order_status()
    test_lists_and_info()
    test_delete_is_unsupported_and_unknown()
    print("OK")
