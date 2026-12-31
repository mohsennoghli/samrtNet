"""روت‌های درخواست تعمیر؛ معادل RepairRequestController جاوا."""

from fastapi import APIRouter, Depends

from app.api.deps import get_current_user
from app.api.schemas import RejectRequest, RepairRequestCreate
from app.services import repair_requests as service

router = APIRouter(prefix="/api/repair-requests", tags=["درخواست تعمیر"])


@router.post("", status_code=201)
def create(dto: RepairRequestCreate, _user=Depends(get_current_user)):
    return service.create(dto)


@router.get("")
def list_all(_user=Depends(get_current_user)):
    return service.list_all()


@router.get("/{request_id}")
def get_by_id(request_id: int, _user=Depends(get_current_user)):
    return service.get_by_id(request_id)


@router.post("/{request_id}/convert")
def convert(request_id: int, _user=Depends(get_current_user)):
    """تبدیل درخواست به دستور کار تعمیر."""
    return service.convert_to_work_order(request_id)


@router.post("/{request_id}/reject")
def reject(
    request_id: int,
    body: RejectRequest | None = None,
    _user=Depends(get_current_user),
):
    """رد درخواست با دلیل."""
    reason = body.reason if body else None
    return service.reject(request_id, reason)
