"""دستور کار؛ معادل WorkOrderServiceImpl جاوا."""

from datetime import datetime

from app.db import read_conn, transaction
from app.errors import BadRequestError, NotFoundError
from app.rules import WORK_ORDER_STATUSES, can_complete_from, is_transition_allowed

_BASE_SELECT = """
SELECT w.id, w.wo_no AS "woNo",
       w.equipment_id AS "equipmentId", e.name AS "equipmentName",
       w.request_id AS "requestId", w.type,
       w.assigned_to AS "assignedToId", u.full_name AS "assignedToName",
       w.supervisor_id AS "supervisorId",
       w.failure_mode_id AS "failureModeId", w.failure_cause_id AS "failureCauseId",
       w.priority, w.status,
       w.downtime_hours AS "downtimeHours", w.labor_hours AS "laborHours",
       w.opened_at AS "openedAt", w.closed_at AS "closedAt",
       w.completed_at AS "completedAt", w.delay_reason AS "delayReason",
       w.completion_notes AS "completionNotes"
FROM work_orders w
JOIN equipment e ON e.id = w.equipment_id
LEFT JOIN users u ON u.id = w.assigned_to
"""


def _get_row(cur, work_order_id: int) -> dict:
    cur.execute(_BASE_SELECT + "WHERE w.id = %s", (work_order_id,))
    row = cur.fetchone()
    if row is None:
        raise NotFoundError(f"دستور کار یافت نشد: {work_order_id}")
    return dict(row)


def list_all(equipment_id: int | None = None, status: str | None = None) -> list:
    if status is not None:
        status = status.upper()
        if status not in WORK_ORDER_STATUSES:
            raise BadRequestError(f"وضعیت نامعتبر: {status}")
    with read_conn() as cur:
        query = _BASE_SELECT
        params: list = []
        conditions = []
        if equipment_id is not None:
            conditions.append("w.equipment_id = %s")
            params.append(equipment_id)
        if status is not None:
            conditions.append("w.status = %s")
            params.append(status)
        if conditions:
            query += "WHERE " + " AND ".join(conditions)
        query += " ORDER BY w.id"
        cur.execute(query, params)
        return [dict(row) for row in cur.fetchall()]


def get_by_id(work_order_id: int) -> dict:
    with read_conn() as cur:
        return _get_row(cur, work_order_id)


def update_status(work_order_id: int, new_status_raw: str) -> dict:
    """تغییر وضعیت با اعتبارسنجی گذر مجاز؛ بستن (CLOSED) زمان بسته‌شدن را
    ثبت می‌کند و وضعیت تجهیز را به ACTIVE برمی‌گرداند."""
    if not new_status_raw or not new_status_raw.strip():
        raise BadRequestError("وضعیت جدید الزامی است")
    new_status = new_status_raw.strip().upper()
    if new_status not in WORK_ORDER_STATUSES:
        raise BadRequestError(f"وضعیت نامعتبر: {new_status_raw}")
    with transaction() as cur:
        row = _get_row(cur, work_order_id)
        current = row["status"]
        if not is_transition_allowed(current, new_status):
            raise BadRequestError(f"گذر وضعیت از {current} به {new_status} مجاز نیست")
        cur.execute(
            "UPDATE work_orders SET status = %s WHERE id = %s", (new_status, work_order_id)
        )
        if new_status == "CLOSED":
            cur.execute(
                "UPDATE work_orders SET closed_at = %s WHERE id = %s",
                (datetime.now(), work_order_id),
            )
            cur.execute(
                "UPDATE equipment SET status = 'ACTIVE' WHERE id = %s",
                (row["equipmentId"],),
            )
        return _get_row(cur, work_order_id)


def complete(work_order_id: int, dto) -> dict:
    """ثبت نتیجه کار: ساعت کارکرد، تاریخ انجام، علت تأخیر و شرح نتیجه."""
    with transaction() as cur:
        row = _get_row(cur, work_order_id)
        current = row["status"]
        if not can_complete_from(current):
            raise BadRequestError(
                f"ثبت نتیجه از وضعیت «{current}» مجاز نیست؛ اول دستور کار را به «در حال انجام» ببرید"
            )
        if dto.laborHours is None:
            raise BadRequestError("ساعت کارکرد الزامی است")
        if dto.laborHours < 0:
            raise BadRequestError("ساعت کارکرد نمی‌تواند منفی باشد")
        if dto.completedAt is None:
            raise BadRequestError("تاریخ انجام الزامی است")
        delay_reason = dto.delayReason.strip() if dto.delayReason else None
        completion_notes = dto.completionNotes.strip() if dto.completionNotes else None
        cur.execute(
            """
            UPDATE work_orders SET
                labor_hours = %s, completed_at = %s,
                delay_reason = %s, completion_notes = %s, status = 'DONE'
            WHERE id = %s
            """,
            (dto.laborHours, dto.completedAt, delay_reason, completion_notes, work_order_id),
        )
        return _get_row(cur, work_order_id)


def exists_by_equipment_id(equipment_id: int) -> bool:
    with read_conn() as cur:
        cur.execute(
            "SELECT 1 FROM work_orders WHERE equipment_id = %s LIMIT 1", (equipment_id,)
        )
        return cur.fetchone() is not None


def list_open() -> list:
    """دستور کارهای باز (انجام‌شده و بسته‌شده کنار گذاشته می‌شوند)."""
    return [w for w in list_all() if w["status"] not in ("DONE", "CLOSED")]
