"""تست توابع خالص app.stats — فقط assert، بدون pytest.

اجرا: python tests/test_stats.py
"""

import sys
from datetime import date
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from app.stats import mtbf_days, next_service_due, pareto, risk_score


def test_mtbf():
    assert mtbf_days(100, 4) == 25.0
    assert mtbf_days(30, 1) == 30.0
    assert mtbf_days(0, 5) == 0.0
    assert mtbf_days(100, 0) is None
    assert mtbf_days(100, -2) is None


def test_pareto():
    result = pareto([("خرابی موتور", 50), ("خرابی سنسور", 30), ("خرابی برق", 20)])
    assert [r["key"] for r in result] == ["خرابی موتور", "خرابی سنسور", "خرابی برق"]
    assert result[0]["share_pct"] == 50.0
    assert result[1]["share_pct"] == 30.0
    assert result[2]["share_pct"] == 20.0
    assert result[0]["cumulative_pct"] == 50.0
    assert result[1]["cumulative_pct"] == 80.0
    assert result[2]["cumulative_pct"] == 100.0
    # ورودی نامرتب هم مرتب برمی‌گردد
    assert pareto([("ب", 1), ("الف", 9)])[0]["key"] == "الف"
    assert pareto([]) == []


def test_risk_score():
    assert risk_score(False, 0, 10) == 0
    assert risk_score(True, 0, 10) == 40
    assert risk_score(False, 3, 10) == 30
    assert risk_score(False, 9, 10) == 30  # سقف +۳۰
    assert risk_score(False, 0, 200) == 15
    assert risk_score(False, 0, None) == 0
    assert risk_score(True, 3, 200) == 85
    assert risk_score(True, 10, 500) == 85  # سقف نهایی ۱۰۰ رد نمی‌شود


def test_next_service_due():
    assert next_service_due(date(2026, 1, 1), 30) == date(2026, 1, 31)
    assert next_service_due(date(2026, 12, 4), 90) == date(2027, 3, 4)
    assert next_service_due(date(2026, 5, 10), 0) == date(2026, 5, 10)


if __name__ == "__main__":
    test_mtbf()
    test_pareto()
    test_risk_score()
    test_next_service_due()
    print("OK")
