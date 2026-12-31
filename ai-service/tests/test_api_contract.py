"""تست قرارداد API — مسیرها و پاسخ endpointهای بدون دیتابیس.

هدفش قفل‌کردن قرارداد بیرونی سرویس است: جابه‌جایی ماژول‌ها و
پکیج‌بندی نباید هیچ مسیری را حذف/عوض کند و پاسخ سلامت، تفسیر فرمان
(مسیری که بک‌اند جاوا صدا می‌زند) و پیش‌بینی خطر خرابی همان بماند.
بدون PostgreSQL اجرا می‌شود.

اجرا: python3 tests/test_api_contract.py
"""

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from fastapi.testclient import TestClient

from app.main import app

# مسیرهای کلیدی قرارداد با فرانت‌اند و بک‌اند جاوا؛ حذف هرکدام شکست است.
REQUIRED_PATHS = {
    "/health",
    "/api/auth/login",
    "/auth/login",
    "/api/equipment",
    "/api/repair-requests",
    "/api/work-orders",
    "/api/pm-plans",
    "/api/failure-catalog/systems",
    "/api/reports/accreditation",
    "/api/dashboard/stats",
    "/api/users",
    "/api/assistant/chat",
    "/chat",
    "/api/assistant/parse-command",
    "/api/assistant/voice-status",
    "/api/assistant/transcribe",
    "/stats/mtbf",
    "/stats/pareto",
    "/predict/next-service/{equipment_id}",
    "/predict/failure-risk",
    "/equipment/{equipment_id}/history",
}


def test_required_paths_exist():
    paths = set(app.openapi()["paths"])
    missing = REQUIRED_PATHS - paths
    assert not missing, f"مسیرهای گمشده: {sorted(missing)}"


def test_health_and_parse_command_and_prediction():
    client = TestClient(app, raise_server_exceptions=False)

    health = client.get("/health")
    assert health.status_code == 200, health.text
    assert health.json() == {"status": "ok"}

    parsed = client.post(
        "/api/assistant/parse-command",
        json={"message": "برای ونتیلاتور ICU دستور کار بزن"},
    )
    assert parsed.status_code == 200, parsed.text
    body = parsed.json()
    assert body["intent"] == "CREATE_WORK_ORDER", body

    risk = client.post(
        "/predict/failure-risk",
        json={"items": [{"equipmentId": 1, "failures12": 3, "hasActivePmPlan": False}]},
    )
    assert risk.status_code == 200, risk.text
    assert risk.json()["engine"] == "python", risk.text
    assert risk.json()["results"][0]["equipmentId"] == 1, risk.text


def test_common_row_helpers():
    """کمک‌تابع مشترک سرویس‌ها: ردیف هست/نیست، بدون دیتابیس واقعی."""
    from app.core.errors import NotFoundError
    from app.services._common import fetch_one_or_404, require_row

    class FakeCursor:
        def __init__(self, row):
            self.row = row

        def execute(self, _query, _params):
            pass

        def fetchone(self):
            return self.row

    assert fetch_one_or_404(FakeCursor({"id": 7}), "q", (7,), "نیست") == {"id": 7}
    assert require_row(FakeCursor({"id": 7}), "equipment", 7, "نیست") == {"id": 7}
    for call in (
        lambda: fetch_one_or_404(FakeCursor(None), "q", (7,), "تجهیز یافت نشد: 7"),
        lambda: require_row(FakeCursor(None), "equipment", 7, "تجهیز یافت نشد"),
    ):
        try:
            call()
        except NotFoundError as exc:
            assert exc.status == 404 and "7" in exc.message
        else:
            raise AssertionError("باید NotFoundError می‌داد")


if __name__ == "__main__":
    test_required_paths_exist()
    test_health_and_parse_command_and_prediction()
    test_common_row_helpers()
    print("test_api_contract: OK")
