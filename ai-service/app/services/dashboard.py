"""داشبورد؛ معادل DashboardServiceImpl جاوا."""

from datetime import date

from app.domain.rules import OPEN_STATUSES
from app.infrastructure.db import read_conn


def get_stats() -> dict:
    today = date.today()
    in30 = date.fromordinal(today.toordinal() + 30)
    with read_conn() as cur:
        cur.execute("SELECT COUNT(*) AS total FROM equipment")
        equipment_total = cur.fetchone()["total"]

        cur.execute(
            "SELECT COUNT(*) AS total FROM work_orders WHERE status = ANY(%s)",
            (OPEN_STATUSES,),
        )
        open_work_orders = cur.fetchone()["total"]

        cur.execute(
            "SELECT COUNT(*) AS total FROM pm_plans "
            "WHERE is_active = TRUE AND next_due_date < %s",
            (today,),
        )
        overdue_pm = cur.fetchone()["total"]

        cur.execute(
            "SELECT COUNT(*) AS total FROM calibrations "
            "WHERE next_due_date BETWEEN %s AND %s",
            (today, in30),
        )
        calibrations_due_soon = cur.fetchone()["total"]

        cur.execute(
            "SELECT COUNT(*) AS total FROM repair_requests WHERE status = 'NEW'"
        )
        new_repair_requests = cur.fetchone()["total"]

    return {
        "equipmentTotal": equipment_total,
        "openWorkOrders": open_work_orders,
        "overduePmPlans": overdue_pm,
        "calibrationsDueSoon": calibrations_due_soon,
        "newRepairRequests": new_repair_requests,
    }
