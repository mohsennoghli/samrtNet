"""بک‌اند کامل نگهدار سلامت (پایتون) — آینه مستقل بک‌اند جاوا.

همه روال‌های جاوا اینجا هست: تجهیزات، درخواست تعمیر، دستور کار،
نت برنامه‌ای، کاتالوگ خرابی، گزارش‌ها، داشبورد، کاربران، احراز هویت JWT
(سازگار با توکن‌های جاوا) و چت دستیار — مستقیم با همان PostgreSQL،
بدون هیچ وابستگی به جاوا.

مسیرها دقیقاً مثل جاوا زیر /api هستند؛ ورود و چت علاوه بر آن با مسیر
کوتاه (/auth/login و /chat) هم در دسترس‌اند.
endpointهای تحلیل و پیش‌بینی (فاز کامل) عمومی‌اند و زیر /api نیستند.
"""

import logging
import threading
from contextlib import asynccontextmanager
from datetime import datetime, timedelta

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from app import auth
from app.errors import ApiError, error_body
from app.routers import ai as ai_router
from app.routers import assistant as assistant_router
from app.routers import auth as auth_router
from app.routers import catalog as catalog_router
from app.routers import equipment as equipment_router
from app.routers import pm_plans as pm_plans_router
from app.routers import repair_requests as repair_requests_router
from app.routers import reports as reports_router
from app.routers import users as users_router
from app.routers import work_orders as work_orders_router
from app.services import pm_plans as pm_service

LOG = logging.getLogger("negahdar-ai")


def _daily_pm_loop(stop: threading.Event) -> None:
    """زمان‌بند روزانه — مثل PmGenerationScheduler جاوا (هر روز ساعت ۶ صبح)."""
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


@asynccontextmanager
async def lifespan(_app: FastAPI):
    stop = threading.Event()
    thread = threading.Thread(
        target=_daily_pm_loop, args=(stop,), daemon=True, name="pm-scheduler"
    )
    thread.start()
    yield
    stop.set()


app = FastAPI(title="نگهدار سلامت — بک‌اند پایتون", lifespan=lifespan)

# CORS مثل SecurityConfig جاوا: فقط فرانت‌اند محلی، همه مسیرها.
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:5173", "http://localhost:3000"],
    allow_methods=["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"],
    allow_headers=["*"],
)


@app.exception_handler(ApiError)
async def api_error_handler(_request: Request, exc: ApiError):
    # پاسخ 401 فیلتر JWT و 403 دسترسی در جاوا فقط {"message": ...} دارند.
    if exc.status == 401 and exc.message == auth.UNAUTHORIZED_MESSAGE:
        return JSONResponse(status_code=401, content={"message": exc.message})
    if exc.status == 403 and exc.message == "دسترسی ندارید":
        return JSONResponse(status_code=403, content={"message": exc.message})
    return JSONResponse(status_code=exc.status, content=error_body(exc.message))


@app.exception_handler(RequestValidationError)
async def validation_error_handler(_request: Request, exc: RequestValidationError):
    # مثل MethodArgumentNotValid جاوا: 400 با «فیلد: پیام».
    messages = []
    for err in exc.errors():
        loc = ".".join(str(p) for p in err["loc"] if p != "body")
        msg = err["msg"]
        if msg == "Field required":
            msg = "الزامی است"
        messages.append(f"{loc}: {msg}" if loc else msg)
    return JSONResponse(
        status_code=400, content=error_body("; ".join(messages) or "درخواست نامعتبر است")
    )


@app.exception_handler(Exception)
async def unhandled_error_handler(_request: Request, exc: Exception):
    LOG.exception("خطای پیش‌بینی‌نشده: %s", exc)
    return JSONResponse(status_code=500, content=error_body("خطای داخلی سرور"))


# endpointهای عمومی تحلیل و پیش‌بینی (فاز کامل)
app.include_router(ai_router.router)

# روت‌های معادل جاوا (زیر /api)
app.include_router(equipment_router.router)
app.include_router(repair_requests_router.router)
app.include_router(work_orders_router.router)
app.include_router(pm_plans_router.router)
app.include_router(catalog_router.catalog_router)
app.include_router(catalog_router.dashboard_router)
app.include_router(reports_router.router)
app.include_router(users_router.router)

# ورود و چت: هم مسیر جاوا (/api/...) و هم مسیر کوتاه (/auth ،/chat)
app.include_router(auth_router.router, prefix="/api/auth")
app.include_router(auth_router.router, prefix="/auth")
app.include_router(assistant_router.router, prefix="/api/assistant")
app.include_router(assistant_router.router, prefix="")
