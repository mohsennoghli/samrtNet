"""روت‌های نت برنامه‌ای؛ معادل PmPlanController جاوا."""

from datetime import date

from fastapi import APIRouter, Depends, Query

from app.api.deps import get_current_user
from app.services import pm_plans as service

router = APIRouter(prefix="/api/pm-plans", tags=["نت برنامه‌ای"])


@router.get("")
def list_all(
    from_date: date | None = Query(default=None, alias="from"),
    to_date: date | None = Query(default=None, alias="to"),
    _user=Depends(get_current_user),
):
    if from_date is None and to_date is None:
        return service.list_all()
    return service.list_in_range(from_date, to_date)


@router.post("/generate-due-work-orders")
def generate_due_work_orders(_user=Depends(get_current_user)):
    return {"created": service.generate_due_work_orders()}
