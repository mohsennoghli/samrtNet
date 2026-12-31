"""کاربران؛ معادل UserServiceImpl جاوا."""

from datetime import datetime

from app.core import security as auth
from app.core.errors import (
    BadRequestError,
    ConflictError,
    LockedError,
    NotFoundError,
    UnauthorizedError,
)
from app.infrastructure.db import read_conn, transaction
from app.services._common import fetch_one_or_404

_BASE_SELECT = """
SELECT u.id, u.full_name AS "fullName", u.username, u.mobile,
       u.role_id AS "roleId", r.name AS "roleName", u.is_active AS "active"
FROM users u
LEFT JOIN roles r ON r.id = u.role_id
"""


def _get_row(cur, user_id: int) -> dict:
    return fetch_one_or_404(
        cur, _BASE_SELECT + "WHERE u.id = %s", (user_id,),
        f"کاربر یافت نشد: {user_id}",
    )


def _to_response(row: dict) -> dict:
    return {
        "id": row["id"],
        "fullName": row["fullName"],
        "username": row["username"],
        "mobile": row["mobile"],
        "roleId": row["roleId"],
        "roleName": row["roleName"],
        "active": row["active"],
    }


def find_or_throw(user_id: int) -> dict:
    with read_conn() as cur:
        return _get_row(cur, user_id)


def find_by_username(username: str) -> dict | None:
    with read_conn() as cur:
        cur.execute(
            "SELECT u.*, r.name AS role_name, r.permissions FROM users u "
            "LEFT JOIN roles r ON r.id = u.role_id WHERE u.username = %s",
            (username,),
        )
        row = cur.fetchone()
        return dict(row) if row else None


def find_by_id_full(user_id: int) -> dict | None:
    """کاربر با نقش و مجوزها؛ برای اعتبارسنجی توکن استفاده می‌شود."""
    with read_conn() as cur:
        cur.execute(
            "SELECT u.*, r.name AS role_name, r.permissions FROM users u "
            "LEFT JOIN roles r ON r.id = u.role_id WHERE u.id = %s",
            (user_id,),
        )
        row = cur.fetchone()
        return dict(row) if row else None


def list_all() -> list:
    with read_conn() as cur:
        cur.execute(_BASE_SELECT + "ORDER BY u.id")
        return [_to_response(dict(r)) for r in cur.fetchall()]


def list_roles() -> list:
    with read_conn() as cur:
        cur.execute("SELECT id, name FROM roles ORDER BY id")
        return [{"id": r["id"], "name": r["name"]} for r in cur.fetchall()]


def create(dto) -> dict:
    _validate_user_fields(dto.fullName, dto.username, dto.mobile)
    if len(dto.username) < 3 or len(dto.username) > 64:
        raise BadRequestError("نام کاربری حداقل ۳ کاراکتر باشد")
    if dto.password is None or len(dto.password) < 6:
        raise BadRequestError("رمز عبور حداقل ۶ کاراکتر باشد")
    with transaction() as cur:
        cur.execute("SELECT 1 FROM users WHERE username = %s", (dto.username,))
        if cur.fetchone():
            raise ConflictError(f"کاربری با این نام کاربری وجود دارد: {dto.username}")
        cur.execute("SELECT 1 FROM users WHERE mobile = %s", (dto.mobile,))
        if cur.fetchone():
            raise ConflictError(f"کاربری با این شماره موبایل وجود دارد: {dto.mobile}")
        cur.execute("SELECT 1 FROM roles WHERE id = %s", (dto.roleId,))
        if cur.fetchone() is None:
            raise NotFoundError(f"نقش یافت نشد: {dto.roleId}")
        cur.execute(
            """
            INSERT INTO users (full_name, username, mobile, role_id, is_active, password_hash)
            VALUES (%s, %s, %s, %s, TRUE, %s)
            RETURNING id
            """,
            (
                dto.fullName, dto.username, dto.mobile, dto.roleId,
                auth.hash_password(dto.password),
            ),
        )
        user_id = cur.fetchone()["id"]
        return _to_response(_get_row(cur, user_id))


def change_password(user_id: int, old_password: str, new_password: str) -> dict:
    with transaction() as cur:
        cur.execute("SELECT * FROM users WHERE id = %s", (user_id,))
        user = cur.fetchone()
        if user is None:
            raise NotFoundError(f"کاربر یافت نشد: {user_id}")
        if not auth.verify_password(old_password, user["password_hash"]):
            raise BadRequestError("رمز عبور فعلی نادرست است")
        if new_password is None or len(new_password) < 6:
            raise BadRequestError("رمز عبور جدید حداقل ۶ کاراکتر باشد")
        cur.execute(
            "UPDATE users SET password_hash = %s, token_version = token_version + 1 WHERE id = %s",
            (auth.hash_password(new_password), user_id),
        )
        # نسخه توکن زیاد می‌شود؛ همه توکن‌های قبلی (حتی همین نشست) باطل می‌شوند.
        return _to_response(_get_row(cur, user_id))


def update_user(user_id: int, dto) -> dict:
    _validate_user_fields(dto.fullName, dto.username, dto.mobile)
    if len(dto.username) < 3 or len(dto.username) > 64:
        raise BadRequestError("نام کاربری حداقل ۳ کاراکتر باشد")
    with transaction() as cur:
        user = _get_row(cur, user_id)
        if dto.username != user["username"]:
            cur.execute("SELECT 1 FROM users WHERE username = %s", (dto.username,))
            if cur.fetchone():
                raise ConflictError(f"کاربری با این نام کاربری وجود دارد: {dto.username}")
        if dto.mobile != user["mobile"]:
            cur.execute("SELECT 1 FROM users WHERE mobile = %s", (dto.mobile,))
            if cur.fetchone():
                raise ConflictError(f"کاربری با این شماره موبایل وجود دارد: {dto.mobile}")
        cur.execute("SELECT 1 FROM roles WHERE id = %s", (dto.roleId,))
        if cur.fetchone() is None:
            raise NotFoundError(f"نقش یافت نشد: {dto.roleId}")
        cur.execute(
            """
            UPDATE users SET full_name = %s, username = %s, mobile = %s, role_id = %s
            WHERE id = %s
            """,
            (dto.fullName, dto.username, dto.mobile, dto.roleId, user_id),
        )
        return _to_response(_get_row(cur, user_id))


def reset_password(user_id: int, new_password: str) -> dict:
    if new_password is None or len(new_password) < 6:
        raise BadRequestError("رمز عبور جدید حداقل ۶ کاراکتر باشد")
    with transaction() as cur:
        _get_row(cur, user_id)
        cur.execute(
            "UPDATE users SET password_hash = %s, token_version = token_version + 1 WHERE id = %s",
            (auth.hash_password(new_password), user_id),
        )
        # نشست‌های کاربر با رمز جدید باطل می‌شوند؛ باید دوباره وارد شود.
        return _to_response(_get_row(cur, user_id))


def delete_user(user_id: int, current_user_id: int | None) -> None:
    with transaction() as cur:
        row = _get_row(cur, user_id)
        if current_user_id is not None and current_user_id == user_id:
            raise BadRequestError("نمی‌توانید حساب خودتان را حذف کنید")
        if _is_admin_row(cur, row):
            cur.execute(
                """
                SELECT 1 FROM users u
                JOIN roles r ON r.id = u.role_id
                WHERE u.id <> %s AND u.is_active = TRUE
                  AND r.permissions::jsonb ? '*' LIMIT 1
                """,
                (user_id,),
            )
            if cur.fetchone() is None:
                raise BadRequestError("آخرین مدیر فعال قابل حذف نیست")
        cur.execute("DELETE FROM revoked_tokens WHERE user_id = %s", (user_id,))
        try:
            cur.execute("DELETE FROM users WHERE id = %s", (user_id,))
        except Exception as exc:
            from psycopg import errors as pg_errors

            if isinstance(exc, pg_errors.ForeignKeyViolation):
                raise ConflictError(
                    "این کاربر در سوابق (دستور کار، درخواست تعمیر یا تجهیز) استفاده شده است؛ "
                    "به‌جای حذف، او را غیرفعال کنید"
                ) from exc
            raise


def _is_admin_row(cur, row: dict) -> bool:
    cur.execute("SELECT permissions FROM roles WHERE id = %s", (row["roleId"],))
    role = cur.fetchone()
    return auth.is_admin_role(role["permissions"] if role else None)


def set_active(user_id: int, active: bool) -> dict:
    with transaction() as cur:
        _get_row(cur, user_id)
        if active:
            cur.execute("UPDATE users SET is_active = TRUE WHERE id = %s", (user_id,))
        else:
            # توکن‌های کاربر غیرفعال‌شده فوراً باطل شوند.
            cur.execute(
                "UPDATE users SET is_active = FALSE, token_version = token_version + 1 WHERE id = %s",
                (user_id,),
            )
        return _to_response(_get_row(cur, user_id))


def _validate_user_fields(full_name, username, mobile) -> None:
    if not full_name or not full_name.strip():
        raise BadRequestError("نام و نام خانوادگی الزامی است")
    if not username or not username.strip():
        raise BadRequestError("نام کاربری الزامی است")
    if not mobile or not mobile.strip():
        raise BadRequestError("شماره موبایل الزامی است")


def login(username: str, password: str) -> dict:
    """ورود با نام کاربری و رمز عبور — مثل AuthController.login جاوا."""
    if not username or not username.strip():
        raise BadRequestError("نام کاربری الزامی است")
    if not password or not password.strip():
        raise BadRequestError("رمز عبور الزامی است")
    user = find_by_username(username)
    if user is None:
        # مثل BadCredentialsException جاوا → 401
        raise UnauthorizedError("نام کاربری یا رمز عبور نادرست است")
    now = datetime.now()
    if auth.is_locked(user["locked_until"], now):
        raise LockedError(
            "حساب شما به دلیل ورودهای ناموفق متوالی موقتاً قفل شده است؛ لطفاً ۱۵ دقیقه دیگر دوباره تلاش کنید."
        )
    if not user["is_active"]:
        # مثل DisabledException در جاوا → 401 با همین پیام
        raise UnauthorizedError("این کاربر غیرفعال شده است")
    if not auth.verify_password(password, user["password_hash"]):
        with transaction() as cur:
            sql, params = auth.record_failure_sql(user["failed_login_attempts"])
            cur.execute(sql, (*params, user["id"]))
        # مثل BadCredentialsException جاوا → 401
        raise UnauthorizedError("نام کاربری یا رمز عبور نادرست است")
    with transaction() as cur:
        result = auth.record_success_sql(user["failed_login_attempts"], user["locked_until"])
        if result is not None:
            sql, params = result
            cur.execute(sql, (*params, user["id"]))
    token = auth.create_token(
        user["id"], user["username"], user["role_name"], user["token_version"]
    )
    return {
        "id": user["id"],
        "fullName": user["full_name"],
        "username": user["username"],
        "roleId": user["role_id"],
        "roleName": user["role_name"],
        "token": token,
    }


def revoke_token(jti: str, user_id: int, expires_at) -> None:
    """ابطال توکن با خروج — مثل TokenRevocationService جاوا."""
    if not jti or not jti.strip():
        return
    with transaction() as cur:
        cur.execute("SELECT 1 FROM revoked_tokens WHERE jti = %s", (jti,))
        if cur.fetchone():
            return
        cur.execute(
            """
            INSERT INTO revoked_tokens (jti, user_id, expires_at)
            VALUES (%s, %s, %s)
            """,
            (jti, user_id, expires_at),
        )


def is_token_revoked(jti: str | None) -> bool:
    if not jti:
        return False
    with read_conn() as cur:
        cur.execute("SELECT 1 FROM revoked_tokens WHERE jti = %s", (jti,))
        return cur.fetchone() is not None
