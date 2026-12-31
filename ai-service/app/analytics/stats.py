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


def failure_risk(f: dict) -> dict:
    """امتیاز خطر خرابی یک دستگاه (گام ۱۹) از عامل‌های شفاف، ۰ تا ۱۰۰.

    ورودی ویژگی‌هایی است که جاوا از داده واقعی برنامه حساب کرده و
    می‌فرستد؛ این تابع مدل آموخته‌شده نیست و ادعای دقت ندارد —
    امتیاز قاعده‌محور است تا با داده کم هم صادق بماند. قواعد دقیقاً
    همان FailureRiskScoring جاواست (fallback وقتی این سرویس خاموش
    است) و تست هر دو طرف یکسان‌اند.

    عامل‌ها و سقف‌ها: سن/عمر ۱۵، تعداد و روند خرابی ۲۵، MTBF پانزده،
    تازگی آخرین خرابی ۱۰، PM معوق/نزدیک ۱۵، کلاس خطر و AEM ده،
    هزینه ۱۲ ماه اخیر ۵، خرابی تکراری هم‌مدل‌ها ۵.
    """
    age_ratio = f.get("ageRatio")
    if age_ratio is None:
        age = 0
    elif age_ratio >= 1:
        age = 15
    elif age_ratio >= 0.85:
        age = 12
    elif age_ratio >= 0.7:
        age = 9
    elif age_ratio >= 0.5:
        age = 5
    elif age_ratio >= 0.3:
        age = 2
    else:
        age = 0

    failures_12 = max(int(f.get("failures12") or 0), 0)
    failures_prev = max(int(f.get("failuresPrev12") or 0), 0)
    failures = min(failures_12 * 5, 25)
    if failures_12 >= 2 and failures_12 > failures_prev:
        failures = min(failures + 3, 25)

    mtbf = f.get("mtbfDays")
    if mtbf is None:
        mtbf_points = 0
    elif mtbf < 30:
        mtbf_points = 15
    elif mtbf < 60:
        mtbf_points = 12
    elif mtbf < 90:
        mtbf_points = 9
    elif mtbf < 180:
        mtbf_points = 5
    elif mtbf < 365:
        mtbf_points = 2
    else:
        mtbf_points = 0

    days_since = f.get("daysSinceLastFailure")
    if days_since is None:
        recency = 0
    elif days_since <= 30:
        recency = 10
    elif days_since <= 90:
        recency = 7
    elif days_since <= 180:
        recency = 4
    elif days_since <= 365:
        recency = 2
    else:
        recency = 0

    pm_overdue = f.get("pmOverdueDays")
    if not f.get("hasActivePmPlan"):
        pm = 8
    elif pm_overdue is not None and pm_overdue > 90:
        pm = 15
    elif pm_overdue is not None and pm_overdue > 30:
        pm = 12
    elif pm_overdue is not None and pm_overdue > 0:
        pm = 9
    elif f.get("pmDueInDays") is not None and f["pmDueInDays"] <= 30:
        pm = 5
    else:
        pm = 0

    aem = f.get("aemScore")
    if aem is None:
        risk = 0
    elif aem >= 80:
        risk = 10
    elif aem >= 65:
        risk = 8
    elif aem >= 50:
        risk = 6
    elif aem >= 40:
        risk = 3
    else:
        risk = 1
    risk_class = f.get("deviceRiskClass")
    if risk_class == "CLASS_III":
        risk = max(risk, 8)
    elif risk_class == "CLASS_IIB":
        risk = max(risk, 5)

    cost_ratio = f.get("costRatio12")
    if cost_ratio is None or cost_ratio <= 0:
        cost = 0
    elif cost_ratio >= 0.4:
        cost = 5
    elif cost_ratio >= 0.25:
        cost = 4
    elif cost_ratio >= 0.1:
        cost = 2
    else:
        cost = 1

    group_failures = max(int(f.get("sameModelFailures90") or 0), 0)
    if group_failures >= 3:
        group = 5
    elif group_failures == 2:
        group = 4
    elif group_failures == 1:
        group = 2
    else:
        group = 0
    if int(f.get("repeatCauseCount12") or 0) >= 2:
        group = min(group + 2, 5)

    factors = {
        "AGE": age,
        "FAILURES": failures,
        "MTBF": mtbf_points,
        "RECENCY": recency,
        "PM": pm,
        "RISK_CLASS": risk,
        "COST": cost,
        "SAME_MODEL": group,
    }
    score = min(sum(factors.values()), 100)
    return {"equipmentId": f.get("equipmentId"), "score": score,
            "factors": factors}
