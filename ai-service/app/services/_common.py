"""کمک‌تابع‌های مشترک سرویس‌ها؛ خواندن یک ردیف با خطای «یافت نشد» فارسی."""

from app.core.errors import NotFoundError


def fetch_one_or_404(cur, query: str, params: tuple, message: str) -> dict:
    """یک ردیف با کوئری داده‌شده می‌خواند؛ نبودنش NotFoundError است."""
    cur.execute(query, params)
    row = cur.fetchone()
    if row is None:
        raise NotFoundError(message)
    return dict(row)


def require_row(cur, table: str, row_id: int, message: str) -> dict:
    """وجود ردیفی با این شناسه در جدول را الزامی می‌کند و خودش را برمی‌گرداند.

    نام جدول فقط از ثابت‌های داخلی کد می‌آید، نه ورودی کاربر.
    """
    cur.execute(f"SELECT * FROM {table} WHERE id = %s", (row_id,))
    row = cur.fetchone()
    if row is None:
        raise NotFoundError(f"{message}: {row_id}")
    return row
