"""تجهیزات؛ معادل EquipmentServiceImpl جاوا."""

from app.db import next_sequence, read_conn, transaction
from app.errors import BadRequestError, ConflictError, NotFoundError
from app.rules import EQUIPMENT_STATUSES

_BASE_SELECT = """
SELECT e.id, e.code, e.name,
       e.category_id AS "categoryId", c.name AS "categoryName",
       e.manufacturer_id AS "manufacturerId", m.name AS "manufacturerName",
       e.model, e.serial_no AS "serialNo", e.udi,
       e.location_id AS "locationId", l.name AS "locationName",
       e.responsible_user_id AS "responsibleUserId", u.full_name AS "responsibleUserName",
       e.status, e.purchase_date AS "purchaseDate", e.warranty_end AS "warrantyEnd"
FROM equipment e
LEFT JOIN equipment_categories c ON c.id = e.category_id
LEFT JOIN manufacturers m ON m.id = e.manufacturer_id
LEFT JOIN locations l ON l.id = e.location_id
LEFT JOIN users u ON u.id = e.responsible_user_id
"""


def _get_row(cur, equipment_id: int) -> dict:
    cur.execute(_BASE_SELECT + "WHERE e.id = %s", (equipment_id,))
    row = cur.fetchone()
    if row is None:
        raise NotFoundError(f"تجهیز یافت نشد: {equipment_id}")
    return dict(row)


def _require(cur, table: str, row_id: int, message: str) -> dict:
    cur.execute(f"SELECT * FROM {table} WHERE id = %s", (row_id,))
    row = cur.fetchone()
    if row is None:
        raise NotFoundError(f"{message}: {row_id}")
    return row


def create(dto) -> dict:
    """ساخت تجهیز؛ کد خودکار: پیشوند دسته + «-» + شماره ۴ رقمی از دنباله equipment_seq."""
    if not dto.name or not dto.name.strip():
        raise BadRequestError("نام تجهیز الزامی است")
    if dto.categoryId is None:
        raise BadRequestError("دسته‌بندی الزامی است")
    with transaction() as cur:
        category = _require(cur, "equipment_categories", dto.categoryId, "دسته‌بندی یافت نشد")
        if dto.serialNo:
            cur.execute("SELECT 1 FROM equipment WHERE serial_no = %s", (dto.serialNo,))
            if cur.fetchone():
                raise ConflictError(f"سریال تکراری است: {dto.serialNo}")
        if dto.manufacturerId is not None:
            _require(cur, "manufacturers", dto.manufacturerId, "سازنده یافت نشد")
        if dto.locationId is not None:
            _require(cur, "locations", dto.locationId, "مکان یافت نشد")
        if dto.responsibleUserId is not None:
            _require(cur, "users", dto.responsibleUserId, "کاربر یافت نشد")
        seq = next_sequence(cur, "equipment_seq")
        code = f"{category['code']}-{seq:04d}"
        cur.execute(
            """
            INSERT INTO equipment
                (code, name, category_id, manufacturer_id, model, serial_no, udi,
                 location_id, responsible_user_id, status, purchase_date, warranty_end)
            VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, 'ACTIVE', %s, %s)
            RETURNING id
            """,
            (
                code, dto.name.strip(), dto.categoryId, dto.manufacturerId, dto.model,
                dto.serialNo, dto.udi, dto.locationId, dto.responsibleUserId,
                dto.purchaseDate, dto.warrantyEnd,
            ),
        )
        equipment_id = cur.fetchone()["id"]
        return _get_row(cur, equipment_id)


def get_by_id(equipment_id: int) -> dict:
    with read_conn() as cur:
        return _get_row(cur, equipment_id)


def list_all() -> list:
    with read_conn() as cur:
        cur.execute(_BASE_SELECT + "ORDER BY e.id")
        return [dict(row) for row in cur.fetchall()]


def search(query: str | None) -> list:
    """جستجو در کد، نام، سریال و مدل (LIKE، بدون حساسیت به بزرگی/کوچکی حروف)."""
    if not query or not query.strip():
        return list_all()
    pattern = f"%{query.strip()}%"
    with read_conn() as cur:
        cur.execute(
            _BASE_SELECT
            + """WHERE LOWER(e.code) LIKE LOWER(%s)
                 OR LOWER(e.name) LIKE LOWER(%s)
                 OR LOWER(e.serial_no) LIKE LOWER(%s)
                 OR LOWER(e.model) LIKE LOWER(%s)
              ORDER BY e.id""",
            (pattern, pattern, pattern, pattern),
        )
        return [dict(row) for row in cur.fetchall()]


def update(equipment_id: int, dto) -> dict:
    with transaction() as cur:
        row = _get_row(cur, equipment_id)
        if dto.name is not None:
            row["name"] = dto.name
        if dto.categoryId is not None:
            _require(cur, "equipment_categories", dto.categoryId, "دسته‌بندی یافت نشد")
            row["categoryId"] = dto.categoryId
        if dto.manufacturerId is not None:
            _require(cur, "manufacturers", dto.manufacturerId, "سازنده یافت نشد")
            row["manufacturerId"] = dto.manufacturerId
        if dto.model is not None:
            row["model"] = dto.model
        if dto.serialNo is not None:
            if dto.serialNo != row["serialNo"]:
                cur.execute(
                    "SELECT 1 FROM equipment WHERE serial_no = %s", (dto.serialNo,)
                )
                if cur.fetchone():
                    raise ConflictError(f"سریال تکراری است: {dto.serialNo}")
            row["serialNo"] = dto.serialNo
        if dto.udi is not None:
            row["udi"] = dto.udi
        if dto.locationId is not None:
            _require(cur, "locations", dto.locationId, "مکان یافت نشد")
            row["locationId"] = dto.locationId
        if dto.responsibleUserId is not None:
            _require(cur, "users", dto.responsibleUserId, "کاربر یافت نشد")
            row["responsibleUserId"] = dto.responsibleUserId
        if dto.status is not None:
            status = dto.status.upper()
            if status not in EQUIPMENT_STATUSES:
                raise BadRequestError(f"وضعیت نامعتبر: {dto.status}")
            row["status"] = status
        if dto.purchaseDate is not None:
            row["purchaseDate"] = dto.purchaseDate
        if dto.warrantyEnd is not None:
            row["warrantyEnd"] = dto.warrantyEnd
        cur.execute(
            """
            UPDATE equipment SET
                name = %s, category_id = %s, manufacturer_id = %s, model = %s,
                serial_no = %s, udi = %s, location_id = %s, responsible_user_id = %s,
                status = %s, purchase_date = %s, warranty_end = %s
            WHERE id = %s
            """,
            (
                row["name"], row["categoryId"], row["manufacturerId"], row["model"],
                row["serialNo"], row["udi"], row["locationId"], row["responsibleUserId"],
                row["status"], row["purchaseDate"], row["warrantyEnd"], equipment_id,
            ),
        )
        return _get_row(cur, equipment_id)


def delete(equipment_id: int) -> None:
    """حذف فقط وقتی هیچ دستور کاری ندارد؛ در غیر این صورت 409."""
    with transaction() as cur:
        row = _get_row(cur, equipment_id)
        cur.execute("SELECT 1 FROM work_orders WHERE equipment_id = %s LIMIT 1", (equipment_id,))
        if cur.fetchone():
            raise ConflictError(
                f"تجهیز دارای دستور کار است و قابل حذف نیست: {row['code']}"
            )
        try:
            cur.execute("DELETE FROM equipment WHERE id = %s", (equipment_id,))
        except Exception as exc:
            # FK های RESTRICT (اسناد، سابقه وضعیت، کالیبراسیون، برنامه PM):
            # در جاوا اینجا خطای ۵۰۰ می‌دهد؛ اینجا 409 خوانا برمی‌گردانیم.
            from psycopg import errors as pg_errors

            if isinstance(exc, pg_errors.ForeignKeyViolation):
                raise ConflictError(
                    "تجهیز دارای سوابق وابسته (اسناد، سابقه وضعیت، کالیبراسیون یا برنامه PM) است و قابل حذف نیست"
                ) from exc
            raise


def get_complete_record(equipment_id: int) -> dict:
    """پرونده کامل تجهیز: مشخصات + اسناد + سابقه وضعیت + دستور کارها + کالیبراسیون‌ها + برنامه‌های PM."""
    with read_conn() as cur:
        equipment = _get_row(cur, equipment_id)

        cur.execute(
            """
            SELECT id, doc_type AS "docType", file_path AS "filePath",
                   expiry_date AS "expiryDate"
            FROM equipment_documents WHERE equipment_id = %s ORDER BY id
            """,
            (equipment_id,),
        )
        documents = [dict(r) for r in cur.fetchall()]

        cur.execute(
            """
            SELECT id, status, changed_by AS "changedById",
                   changed_at AS "changedAt", note
            FROM equipment_status_history WHERE equipment_id = %s ORDER BY id
            """,
            (equipment_id,),
        )
        status_history = [dict(r) for r in cur.fetchall()]

        cur.execute(
            """
            SELECT id, wo_no AS "woNo", type, status, priority,
                   opened_at AS "openedAt", closed_at AS "closedAt"
            FROM work_orders WHERE equipment_id = %s ORDER BY id
            """,
            (equipment_id,),
        )
        work_orders = [dict(r) for r in cur.fetchall()]

        cur.execute(
            """
            SELECT id, performed_at AS "performedAt", next_due_date AS "nextDueDate",
                   result, measured_value AS "measuredValue", tolerance
            FROM calibrations WHERE equipment_id = %s ORDER BY id
            """,
            (equipment_id,),
        )
        calibrations = [dict(r) for r in cur.fetchall()]

        cur.execute(
            """
            SELECT id, interval_type AS "intervalType", interval_value AS "intervalValue",
                   next_due_date AS "nextDueDate", next_due_meter AS "nextDueMeter",
                   is_active AS "active"
            FROM pm_plans WHERE equipment_id = %s ORDER BY id
            """,
            (equipment_id,),
        )
        pm_plans = [dict(r) for r in cur.fetchall()]

        return {
            "equipment": equipment,
            "documents": documents,
            "statusHistory": status_history,
            "workOrders": work_orders,
            "calibrations": calibrations,
            "pmPlans": pm_plans,
        }
