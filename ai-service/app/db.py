"""اتصال به PostgreSQL برنامه اصلی.

نشانی اتصال از متغیر محیطی DATABASE_URL خوانده می‌شود؛
پیش‌فرض، همان دیتابیس محلی برنامه اصلی است.
"""

import os

import psycopg
from psycopg.rows import dict_row

DATABASE_URL = os.environ.get(
    "DATABASE_URL",
    "postgresql://negahdar:negahdar@localhost:5432/negahdar",
)


def get_conn():
    """یک اتصال جدید به دیتابیس برمی‌گرداند؛ ردیف‌ها به‌صورت dict هستند."""
    return psycopg.connect(DATABASE_URL, row_factory=dict_row)
