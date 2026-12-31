"""نت برنامه‌ای؛ معادل PmPlanServiceImpl جاوا."""

from datetime import date, datetime

from app.domain.rules import OPEN_STATUSES
from app.infrastructure.db import next_sequence, read_conn, transaction

_BASE_SELECT = """
SELECT p.id,
       p.equipment_id AS "equipmentId", e.name AS "equipmentName", e.code AS "equipmentCode",
       p.interval_type AS "intervalType", p.interval_value AS "intervalValue",
       p.next_due_date AS "nextDueDate", p.next_due_meter AS "nextDueMeter",
       p.is_active AS "active"
FROM pm_plans p
JOIN equipment e ON e.id = p.equipment_id
"""


def list_all() -> list:
    with read_conn() as cur:
        cur.execute(_BASE_SELECT + "ORDER BY p.next_due_date ASC NULLS LAST")
        return [dict(row) for row in cur.fetchall()]


def list_in_range(from_date: date | None, to_date: date | None) -> list:
    """برنامه‌های سررسیدشده در بازه (شامل دو سر بازه)؛ اگر هر دو تاریخ خالی باشند، همه برنامه‌ها."""
    if from_date is None and to_date is None:
        return list_all()
    with read_conn() as cur:
        query = _BASE_SELECT + "WHERE p.next_due_date IS NOT NULL"
        params: list = []
        if from_date is not None:
            query += " AND p.next_due_date >= %s"
            params.append(from_date)
        if to_date is not None:
            query += " AND p.next_due_date <= %s"
            params.append(to_date)
        query += " ORDER BY p.next_due_date ASC NULLS LAST"
        cur.execute(query, params)
        return [dict(row) for row in cur.fetchall()]


def generate_due_work_orders() -> int:
    """برای هر برنامه فعال سررسیدشده، یک دستور کار PM می‌سازد؛ تکراری نمی‌سازد.
    اگر برای همان برنامه یک دستور کار باز وجود داشته باشد، رد می‌شود.
    وضعیت تجهیز تغییر نمی‌کند."""
    today = date.today()
    created = 0
    with transaction() as cur:
        cur.execute(
            """
            SELECT id, equipment_id FROM pm_plans
            WHERE is_active = TRUE AND next_due_date <= %s
            ORDER BY next_due_date ASC NULLS LAST
            """,
            (today,),
        )
        due = cur.fetchall()
        for plan in due:
            cur.execute(
                "SELECT 1 FROM work_orders WHERE pm_plan_id = %s AND status = ANY(%s) LIMIT 1",
                (plan["id"], OPEN_STATUSES),
            )
            if cur.fetchone():
                continue
            seq = next_sequence(cur, "work_order_seq")
            cur.execute(
                """
                INSERT INTO work_orders
                    (wo_no, equipment_id, pm_plan_id, type, status, priority, opened_at)
                VALUES (%s, %s, %s, 'PM', 'NEW', 'MEDIUM', %s)
                """,
                (f"WO-{seq:04d}", plan["equipment_id"], plan["id"], datetime.now()),
            )
            created += 1
    return created


def list_overdue() -> list:
    """برنامه‌های سرویس دوره‌ای فعال که سررسیدشان گذشته است."""
    today = date.today()
    return [
        p
        for p in list_all()
        if p["active"] and p["nextDueDate"] is not None and p["nextDueDate"] < today
    ]
