"""درخواست تعمیر؛ معادل RepairRequestServiceImpl جاوا."""

from app.db import next_sequence, read_conn, transaction
from app.errors import BadRequestError, NotFoundError
from app.rules import REQUEST_SEVERITIES, severity_to_priority

_BASE_SELECT = """
SELECT r.id, r.request_no AS "requestNo",
       r.equipment_id AS "equipmentId", e.name AS "equipmentName",
       r.requester_id AS "requesterId", u.full_name AS "requesterName",
       r.supervisor_id AS "supervisorId",
       r.system_id AS "systemId", r.mode_id AS "modeId", r.cause_id AS "causeId",
       r.severity, r.description, r.status,
       r.rejection_reason AS "rejectionReason", r.created_at AS "createdAt"
FROM repair_requests r
JOIN equipment e ON e.id = r.equipment_id
JOIN users u ON u.id = r.requester_id
"""


def _get_row(cur, request_id: int) -> dict:
    cur.execute(_BASE_SELECT + "WHERE r.id = %s", (request_id,))
    row = cur.fetchone()
    if row is None:
        raise NotFoundError(f"درخواست تعمیر یافت نشد: {request_id}")
    return dict(row)


def _require(cur, table: str, row_id: int, message: str) -> None:
    cur.execute(f"SELECT 1 FROM {table} WHERE id = %s", (row_id,))
    if cur.fetchone() is None:
        raise NotFoundError(f"{message}: {row_id}")


def create(dto) -> dict:
    if dto.equipmentId is None:
        raise BadRequestError("تجهیز الزامی است")
    if dto.requesterId is None:
        raise BadRequestError("درخواست‌کننده الزامی است")
    severity = "TOLERABLE"
    if dto.severity is not None:
        severity = dto.severity.upper()
        if severity not in REQUEST_SEVERITIES:
            raise BadRequestError(f"شدت نامعتبر: {dto.severity}")
    with transaction() as cur:
        _require(cur, "equipment", dto.equipmentId, "تجهیز یافت نشد")
        _require(cur, "users", dto.requesterId, "کاربر یافت نشد")
        if dto.supervisorId is not None:
            _require(cur, "users", dto.supervisorId, "کاربر یافت نشد")
        if dto.systemId is not None:
            _require(cur, "failure_systems", dto.systemId, "سیستم خرابی یافت نشد")
        if dto.modeId is not None:
            _require(cur, "failure_modes", dto.modeId, "حالت خرابی یافت نشد")
        if dto.causeId is not None:
            _require(cur, "failure_causes", dto.causeId, "علت خرابی یافت نشد")
        seq = next_sequence(cur, "repair_request_seq")
        request_no = f"REQ-{seq:04d}"
        cur.execute(
            """
            INSERT INTO repair_requests
                (request_no, equipment_id, requester_id, supervisor_id,
                 system_id, mode_id, cause_id, severity, description, status)
            VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, 'NEW')
            RETURNING id
            """,
            (
                request_no, dto.equipmentId, dto.requesterId, dto.supervisorId,
                dto.systemId, dto.modeId, dto.causeId, severity, dto.description,
            ),
        )
        request_id = cur.fetchone()["id"]
        return _get_row(cur, request_id)


def list_all() -> list:
    with read_conn() as cur:
        cur.execute(_BASE_SELECT + "ORDER BY r.id")
        return [dict(row) for row in cur.fetchall()]


def get_by_id(request_id: int) -> dict:
    with read_conn() as cur:
        return _get_row(cur, request_id)


def convert_to_work_order(request_id: int) -> dict:
    """تبدیل درخواست به دستور کار تعمیر؛ وضعیت درخواست CONVERTED می‌شود.
    اولویت از شدت خرابی نگاشت می‌شود: FULL_STOP → URGENT ،DEGRADED → HIGH ،TOLERABLE → MEDIUM.
    وضعیت تجهیز به «در حال تعمیر» می‌رود."""
    from app.services import work_orders as wo_service

    with transaction() as cur:
        request = _get_row(cur, request_id)
        if request["status"] not in ("NEW", "TRIAGE"):
            raise BadRequestError(
                f"فقط درخواست NEW یا TRIAGE قابل تبدیل است؛ وضعیت فعلی: {request['status']}"
            )
        seq = next_sequence(cur, "work_order_seq")
        wo_no = f"WO-{seq:04d}"
        priority = severity_to_priority(request["severity"])
        cur.execute(
            """
            INSERT INTO work_orders
                (wo_no, equipment_id, request_id, type, supervisor_id,
                 failure_mode_id, failure_cause_id, priority, status)
            VALUES (%s, %s, %s, 'REPAIR', %s, %s, %s, %s, 'NEW')
            RETURNING id
            """,
            (
                wo_no, request["equipmentId"], request_id, request["supervisorId"],
                request["modeId"], request["causeId"], priority,
            ),
        )
        work_order_id = cur.fetchone()["id"]
        cur.execute(
            "UPDATE repair_requests SET status = 'CONVERTED' WHERE id = %s", (request_id,)
        )
        # وضعیت تجهیز به «در حال تعمیر» می‌رود
        cur.execute(
            "UPDATE equipment SET status = 'IN_REPAIR' WHERE id = %s",
            (request["equipmentId"],),
        )
        return wo_service._get_row(cur, work_order_id)


def reject(request_id: int, reason: str | None) -> dict:
    """رد درخواست با دلیل؛ دلیل در rejection_reason ذخیره می‌شود."""
    with transaction() as cur:
        request = _get_row(cur, request_id)
        if request["status"] not in ("NEW", "TRIAGE"):
            raise BadRequestError(
                f"فقط درخواست NEW یا TRIAGE قابل رد است؛ وضعیت فعلی: {request['status']}"
            )
        cur.execute(
            "UPDATE repair_requests SET status = 'REJECTED', rejection_reason = %s WHERE id = %s",
            (reason, request_id),
        )
        return _get_row(cur, request_id)
