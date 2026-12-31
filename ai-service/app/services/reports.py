"""گزارش‌ها؛ معادل ReportServiceImpl جاوا."""

from datetime import date

from app.domain.rules import OPEN_STATUSES, csv_escape
from app.infrastructure.db import read_conn


def get_accreditation_pack() -> dict:
    today = date.today()
    in30 = date.fromordinal(today.toordinal() + 30)
    in90 = date.fromordinal(today.toordinal() + 90)
    with read_conn() as cur:
        cur.execute("SELECT COUNT(*) AS total FROM equipment")
        equipment_total = cur.fetchone()["total"]

        cur.execute("SELECT status, COUNT(*) AS total FROM equipment GROUP BY status")
        equipment_by_status = _sorted_counts(cur.fetchall())

        cur.execute(
            "SELECT risk_class, COUNT(*) AS total FROM risk_assessments GROUP BY risk_class"
        )
        risk_class_counts = _sorted_counts(cur.fetchall())

        cur.execute(
            "SELECT aem_decision, COUNT(*) AS total FROM risk_assessments GROUP BY aem_decision"
        )
        aem_decision_counts = _sorted_counts(cur.fetchall())

        cur.execute("SELECT result, COUNT(*) AS total FROM calibrations GROUP BY result")
        calibration_results = _sorted_counts(cur.fetchall())

        cur.execute(
            "SELECT next_due_date FROM pm_plans WHERE is_active = TRUE"
        )
        active_plans = [r["next_due_date"] for r in cur.fetchall()]
        pm_total = len(active_plans)
        pm_overdue = sum(1 for d in active_plans if d is not None and d < today)
        pm_due_in_30 = sum(
            1 for d in active_plans if d is not None and today <= d <= in30
        )

        # فراخوان (Recall) فیلد وضعیت ندارد؛ همه فراخوان‌ها باز شمرده می‌شوند
        cur.execute("SELECT COUNT(*) AS total FROM recalls")
        open_recalls = cur.fetchone()["total"]

        cur.execute("SELECT end_date FROM service_contracts")
        contracts_expiring = sum(
            1
            for r in cur.fetchall()
            if r["end_date"] is not None and today <= r["end_date"] <= in90
        )

        cur.execute(
            "SELECT status, COUNT(*) AS total FROM work_orders "
            "WHERE status = ANY(%s) GROUP BY status",
            (OPEN_STATUSES,),
        )
        open_work_orders = _sorted_counts(cur.fetchall())

    return {
        "equipmentTotal": equipment_total,
        "equipmentByStatus": equipment_by_status,
        "riskClassCounts": risk_class_counts,
        "aemDecisionCounts": aem_decision_counts,
        "calibrationResults": calibration_results,
        "pmTotal": pm_total,
        "pmOverdue": pm_overdue,
        "pmDueIn30Days": pm_due_in_30,
        "openRecalls": open_recalls,
        "contractsExpiringIn90Days": contracts_expiring,
        "openWorkOrdersByStatus": open_work_orders,
    }


def _sorted_counts(rows) -> dict:
    """groupBy جاوا با TreeMap: کلیدها مرتب، مقدارها شمارش."""
    counts = {}
    for row in rows:
        key = list(row.values())[0]
        counts[key] = row["total"]
    return dict(sorted(counts.items()))


def get_accreditation_csv() -> str:
    """CSV بسته اعتباربخشی؛ با BOM برای UTF-8 تا اکسل ویندوز فارسی را «؟» نکند."""
    pack = get_accreditation_pack()
    lines = ["\ufeffبخش,کلید,مقدار"]
    _row(lines, "کلی", "تجهیزات (کل)", pack["equipmentTotal"])
    _row(lines, "کلی", "برنامه‌های PM فعال", pack["pmTotal"])
    _row(lines, "کلی", "برنامه‌های PM سررسیدشده", pack["pmOverdue"])
    _row(lines, "کلی", "برنامه‌های PM سررسید در ۳۰ روز آینده", pack["pmDueIn30Days"])
    _row(lines, "کلی", "فراخوان‌های باز", pack["openRecalls"])
    _row(lines, "کلی", "قراردادهای منقضی در ۹۰ روز آینده", pack["contractsExpiringIn90Days"])
    _map_rows(lines, "وضعیت تجهیزات", pack["equipmentByStatus"])
    _map_rows(lines, "کلاس ریسک", pack["riskClassCounts"])
    _map_rows(lines, "تصمیم AEM", pack["aemDecisionCounts"])
    _map_rows(lines, "نتیجه کالیبراسیون", pack["calibrationResults"])
    _map_rows(lines, "دستور کار باز بر اساس وضعیت", pack["openWorkOrdersByStatus"])
    return "\n".join(lines) + "\n"


def _map_rows(lines: list, section: str, values: dict) -> None:
    for key, value in values.items():
        _row(lines, section, key, value)


def _row(lines: list, section: str, key, value) -> None:
    lines.append(f"{csv_escape(section)},{csv_escape(key)},{value}")
