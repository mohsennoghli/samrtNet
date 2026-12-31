"""زمان‌بند روزانه ساخت دستور کار PM؛ مثل PmGenerationScheduler جاوا.

هر روز ساعت ۶ صبح دستور کار برنامه‌های سررسیدشده ساخته می‌شود؛
با یک نخ پس‌زمینه که در راه‌اندازی سرویس (lifespan در app.main)
شروع و هنگام خاموشی متوقف می‌شود.
"""

import logging
import threading
from datetime import datetime, timedelta

from app.services import pm_plans as pm_service

LOG = logging.getLogger("negahdar-ai")


def _daily_pm_loop(stop: threading.Event) -> None:
    while not stop.is_set():
        now = datetime.now()
        next_run = now.replace(hour=6, minute=0, second=0, microsecond=0)
        if next_run <= now:
            next_run += timedelta(days=1)
        while not stop.is_set():
            remaining = (next_run - datetime.now()).total_seconds()
            if remaining <= 0:
                break
            stop.wait(timeout=min(remaining, 60))
        if stop.is_set():
            break
        try:
            created = pm_service.generate_due_work_orders()
            LOG.info("ساخت خودکار دستور کار PM روزانه: %s مورد ساخته شد", created)
        except Exception:
            LOG.exception("ساخت خودکار دستور کار PM روزانه ناموفق بود")


def start_daily_pm_scheduler() -> threading.Event:
    """نخ زمان‌بند را شروع می‌کند و رویداد توقف آن را برمی‌گرداند."""
    stop = threading.Event()
    thread = threading.Thread(
        target=_daily_pm_loop, args=(stop,), daemon=True, name="pm-scheduler"
    )
    thread.start()
    return stop
