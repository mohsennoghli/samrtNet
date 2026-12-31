"""روت‌های دستور کار؛ معادل WorkOrderController جاوا."""

from fastapi import APIRouter, Depends

from app.api.deps import get_current_user
from app.api.schemas import WorkOrderComplete, WorkOrderStatusUpdate
from app.services import work_orders as service

router = APIRouter(prefix="/api/work-orders", tags=["دستور کار"])


@router.get("")
def list_all(
    equipmentId: int | None = None,
    status: str | None = None,
    _user=Depends(get_current_user),
):
    return service.list_all(equipmentId, status)


@router.get("/{work_order_id}")
def get_by_id(work_order_id: int, _user=Depends(get_current_user)):
    return service.get_by_id(work_order_id)


@router.patch("/{work_order_id}/status")
def update_status(
    work_order_id: int,
    body: WorkOrderStatusUpdate,
    _user=Depends(get_current_user),
):
    return service.update_status(work_order_id, body.status)


@router.post("/{work_order_id}/complete")
def complete(
    work_order_id: int,
    dto: WorkOrderComplete,
    _user=Depends(get_current_user),
):
    """ثبت نتیجه کار (ساعت کارکرد، تاریخ انجام، علت تأخیر، شرح نتیجه)."""
    return service.complete(work_order_id, dto)
