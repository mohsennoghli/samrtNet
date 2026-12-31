"""روت‌های گزارش؛ معادل ReportController جاوا."""

from fastapi import APIRouter, Depends, Response

from app.api.deps import get_current_user
from app.services import reports as service

router = APIRouter(prefix="/api/reports", tags=["گزارش‌ها"])


@router.get("/accreditation")
def get_accreditation(_user=Depends(get_current_user)):
    return service.get_accreditation_pack()


@router.get("/accreditation.csv")
def get_accreditation_csv(_user=Depends(get_current_user)):
    return Response(
        content=service.get_accreditation_csv(),
        media_type="text/csv;charset=UTF-8",
        headers={
            "Content-Disposition": 'attachment; filename="accreditation-report.csv"'
        },
    )
