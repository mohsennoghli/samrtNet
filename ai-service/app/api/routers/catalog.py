"""روت‌های کاتالوگ خرابی و داشبورد؛ معادل FailureCatalogController و DashboardController جاوا."""

from fastapi import APIRouter, Depends

from app.api.deps import get_current_user
from app.services import catalog as catalog_service
from app.services import dashboard as dashboard_service

catalog_router = APIRouter(prefix="/api/failure-catalog", tags=["کاتالوگ خرابی"])


@catalog_router.get("/systems")
def get_systems(_user=Depends(get_current_user)):
    """کاتالوگ خرابی پزشکی: سیستم‌ها با حالت‌ها و علت‌های تو در تو."""
    return catalog_service.get_systems()


dashboard_router = APIRouter(prefix="/api/dashboard", tags=["داشبورد"])


@dashboard_router.get("/stats")
def get_stats(_user=Depends(get_current_user)):
    """آمار خواندنی داشبورد."""
    return dashboard_service.get_stats()
