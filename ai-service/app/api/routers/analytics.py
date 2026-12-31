"""endpointهای تحلیل و پیش‌بینی (فاز کامل) — عمومی، بدون احراز هویت.

مثل بقیه مسیرهای خارج از /api در جاوا (anyRequest().permitAll()).
"""

from datetime import date, datetime, timedelta

from fastapi import APIRouter, HTTPException

from app.analytics.stats import failure_risk, mtbf_days, pareto, risk_score
from app.infrastructure.db import get_conn

router = APIRouter(tags=["هوش مصنوعی"])


@router.get("/health")
def health():
    """سلامت سرویس."""
    return {"status": "ok"}


@router.get("/stats/mtbf")
def stats_mtbf():
    """برای هر تجهیز: تعداد دستور کار و MTBF (روز).

    بازه مشاهده از اولین دستور کار تا امروز تقسیم بر تعداد خرابی است؛
    تجهیزی که خرابی ندارد MTBF ندارد (null).
    """
    with get_conn() as conn, conn.cursor() as cur:
        cur.execute(
            """
            SELECT e.id AS equipment_id, e.name AS equipment_name,
                   COUNT(w.id) AS failures,
                   (CURRENT_DATE - MIN(w.opened_at)::date) AS window_days
            FROM equipment e
            LEFT JOIN work_orders w ON w.equipment_id = e.id
            GROUP BY e.id, e.name
            ORDER BY e.name
            """
        )
        rows = cur.fetchall()
    result = []
    for row in rows:
        failures = row["failures"]
        window_days = row["window_days"] or 0
        result.append(
            {
                "equipment_id": row["equipment_id"],
                "equipment_name": row["equipment_name"],
                "failures": failures,
                "mtbf_days": mtbf_days(window_days, failures),
            }
        )
    return result


@router.get("/stats/pareto")
def stats_pareto():
    """علت‌های خرابی بر اساس تعداد دستور کار (۱۰ مورد اول).

    سهم درصد نسبت به همه دستور کارهایی است که علت خرابی دارند؛
    دستور کارهای بدون علت ثبت‌شده در این رتبه‌بندی نیستند.
    """
    with get_conn() as conn, conn.cursor() as cur:
        cur.execute(
            """
            SELECT fc.name AS cause, COUNT(w.id) AS failures
            FROM work_orders w
            JOIN failure_causes fc ON fc.id = w.failure_cause_id
            WHERE w.failure_cause_id IS NOT NULL
            GROUP BY fc.name
            ORDER BY failures DESC
            """
        )
        rows = cur.fetchall()
    ranked = pareto([(row["cause"], row["failures"]) for row in rows])[:10]
    return [
        {
            "cause": item["key"],
            "failures": item["count"],
            "share_pct": item["share_pct"],
            "cumulative_pct": item["cumulative_pct"],
        }
        for item in ranked
    ]


@router.get("/predict/next-service/{equipment_id}")
def predict_next_service(equipment_id: int):
    """تاریخ سرویس بعدی یک تجهیز، عقب‌افتاده بودن و امتیاز ریسک آن."""
    today = date.today()
    with get_conn() as conn, conn.cursor() as cur:
        cur.execute("SELECT id, name FROM equipment WHERE id = %s", (equipment_id,))
        equipment = cur.fetchone()
        if equipment is None:
            raise HTTPException(status_code=404, detail="تجهیز یافت نشد")

        cur.execute(
            """
            SELECT next_due_date FROM pm_plans
            WHERE equipment_id = %s AND is_active = TRUE
              AND next_due_date IS NOT NULL
            ORDER BY next_due_date ASC
            LIMIT 1
            """,
            (equipment_id,),
        )
        plan = cur.fetchone()

        cur.execute(
            """
            SELECT COUNT(*) FILTER (WHERE opened_at >= %s) AS failures_90d,
                   MAX(opened_at) AS last_wo_at
            FROM work_orders
            WHERE equipment_id = %s
            """,
            (today - timedelta(days=90), equipment_id),
        )
        wo = cur.fetchone()

    next_due = plan["next_due_date"] if plan else None
    overdue = next_due is not None and next_due < today
    failures_90d = wo["failures_90d"]
    last_wo_at = wo["last_wo_at"]
    if last_wo_at is None:
        days_since = None
    else:
        last_day = last_wo_at.date() if isinstance(last_wo_at, datetime) else last_wo_at
        days_since = (today - last_day).days
    score = risk_score(overdue, failures_90d, days_since)

    if next_due is None:
        days_until = None
        explanation = "برنامه سرویس فعالی برای این تجهیز ثبت نشده است."
    elif overdue:
        days_until = (next_due - today).days  # منفی یعنی عقب‌افتاده
        explanation = f"سرویس این تجهیز {-days_until} روز از سررسید گذشته است."
    else:
        days_until = (next_due - today).days
        explanation = f"سرویس بعدی {days_until} روز دیگر سررسید می‌شود."
    if failures_90d:
        explanation += f" در ۹۰ روز اخیر {failures_90d} خرابی ثبت شده است."

    return {
        "equipment_id": equipment["id"],
        "equipment_name": equipment["name"],
        "next_service_date": next_due.isoformat() if next_due else None,
        "overdue": overdue,
        "days_until_service": days_until,
        "risk_score": score,
        "explanation": explanation,
    }


@router.get("/equipment/{equipment_id}/history")
def equipment_history(equipment_id: int):
    """خلاصه سوابق یک تجهیز: تعداد دستور کار بر اساس وضعیت و ۵ مورد آخر."""
    with get_conn() as conn, conn.cursor() as cur:
        cur.execute("SELECT id, name FROM equipment WHERE id = %s", (equipment_id,))
        equipment = cur.fetchone()
        if equipment is None:
            raise HTTPException(status_code=404, detail="تجهیز یافت نشد")

        cur.execute(
            """
            SELECT status, COUNT(*) AS total
            FROM work_orders WHERE equipment_id = %s
            GROUP BY status
            """,
            (equipment_id,),
        )
        by_status = {row["status"]: row["total"] for row in cur.fetchall()}

        cur.execute(
            """
            SELECT wo_no, opened_at, status FROM work_orders
            WHERE equipment_id = %s
            ORDER BY opened_at DESC
            LIMIT 5
            """,
            (equipment_id,),
        )
        recent = [
            {
                "wo_no": row["wo_no"],
                "opened_at": row["opened_at"].isoformat() if row["opened_at"] else None,
                "status": row["status"],
            }
            for row in cur.fetchall()
        ]

    return {
        "equipment_id": equipment["id"],
        "equipment_name": equipment["name"],
        "total_work_orders": sum(by_status.values()),
        "by_status": by_status,
        "recent": recent,
    }


@router.post("/predict/failure-risk")
def predict_failure_risk(payload: dict):
    """امتیاز خطر خرابی دستگاه‌ها (گام ۱۹) روی ویژگی‌هایی که جاوا از
    داده واقعی برنامه حساب کرده می‌فرستد: {"items": [features...]}.
    محاسبه قاعده‌محور و شفاف است، نه مدل آموخته‌شده؛ اگر این سرویس
    خاموش باشد جاوا با همان قواعد خودش حساب می‌کند (fallback)."""
    items = payload.get("items") or []
    return {"engine": "python",
            "results": [failure_risk(item) for item in items]}
