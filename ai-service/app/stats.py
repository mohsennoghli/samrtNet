"""توابع خالص آمار و پیش‌بینی؛ بدون دیتابیس و HTTP تا مستقیم قابل تست باشند."""

from __future__ import annotations

from datetime import date, timedelta


def mtbf_days(window_days: int, failure_count: int) -> float | None:
    """میانگین زمان بین خرابی‌ها (MTBF) بر حسب روز.

    بازه مشاهده تقسیم بر تعداد خرابی. اگر هیچ خرابی ثبت نشده باشد
    None برمی‌گردد (MTBF تعریف‌نشده است).
    """
    if failure_count <= 0:
        return None
    return window_days / failure_count


def pareto(items: list[tuple[str, int]]) -> list[dict]:
    """تحلیل پارتو: ورودی لیست (کلید، تعداد).

    خروجی مرتب نزولی بر اساس تعداد است و برای هر مورد سهم درصدی
    و درصد تجمعی را دارد.
    """
    total = sum(count for _, count in items)
    result: list[dict] = []
    cumulative = 0.0
    for key, count in sorted(items, key=lambda item: item[1], reverse=True):
        share = (count / total * 100) if total > 0 else 0.0
        cumulative += share
        result.append(
            {
                "key": key,
                "count": count,
                "share_pct": round(share, 1),
                "cumulative_pct": round(cumulative, 1),
            }
        )
    return result


def risk_score(
    overdue_pm: bool,
    failures_last_90d: int,
    days_since_last_wo: int | None,
) -> int:
    """امتیاز ریسک خرابی تجهیز بین ۰ تا ۱۰۰.

    وزن‌ها:
    - برنامه PM سررسیدگذشته: +۴۰
    - هر خرابی در ۹۰ روز اخیر: +۱۰ تا سقف +۳۰
    - بیش از ۱۸۰ روز از آخرین دستور کار گذشته باشد: +۱۵
    - اگر هیچ دستور کاری ثبت نشده باشد، جزء سوم صفر است
      (سابقه‌ای برای ارزیابی نیست).
    امتیاز نهایی بین ۰ تا ۱۰۰ محدود می‌شود.
    """
    score = 0
    if overdue_pm:
        score += 40
    score += min(max(failures_last_90d, 0) * 10, 30)
    if days_since_last_wo is not None and days_since_last_wo > 180:
        score += 15
    return min(max(score, 0), 100)


def next_service_due(last_service_date: date, interval_days: int) -> date:
    """تاریخ سرویس بعدی از روی تاریخ آخرین سرویس و فاصله (روز)."""
    return last_service_date + timedelta(days=interval_days)
