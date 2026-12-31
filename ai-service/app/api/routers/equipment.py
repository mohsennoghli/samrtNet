"""روت‌های تجهیزات؛ معادل EquipmentController جاوا."""

from fastapi import APIRouter, Depends, Response

from app.api.deps import get_current_user
from app.api.schemas import EquipmentCreate, EquipmentUpdate
from app.services import equipment as service

router = APIRouter(prefix="/api/equipment", tags=["تجهیزات"])


@router.get("/search")
def search(q: str, _user=Depends(get_current_user)):
    """جستجوی اول: جستجو در کد، نام، سریال و مدل."""
    return service.search(q)


@router.get("/{equipment_id}/complete-record")
def get_complete_record(equipment_id: int, _user=Depends(get_current_user)):
    """پرونده کامل تجهیز: همه اطلاعات تجهیز."""
    return service.get_complete_record(equipment_id)


@router.get("/{equipment_id}")
def get_by_id(equipment_id: int, _user=Depends(get_current_user)):
    return service.get_by_id(equipment_id)


@router.get("")
def list_all(_user=Depends(get_current_user)):
    return service.list_all()


@router.post("", status_code=201)
def create(dto: EquipmentCreate, _user=Depends(get_current_user)):
    return service.create(dto)


@router.put("/{equipment_id}")
def update(equipment_id: int, dto: EquipmentUpdate, _user=Depends(get_current_user)):
    return service.update(equipment_id, dto)


@router.delete("/{equipment_id}", status_code=204)
def delete(equipment_id: int, _user=Depends(get_current_user)):
    service.delete(equipment_id)
    return Response(status_code=204)
