package ir.negahdar.salamat.modules.dashboard.web;

/** آمار خواندنی داشبورد (فقط شمارنده؛ بدون جدول جدید) */
public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record Stats(
            long equipmentTotal,
            long openWorkOrders,
            long overduePmPlans,
            long calibrationsDueSoon,
            long newRepairRequests,
            // هشدار پیدا‌نشده و UTL داشبورد (گام ۱۲)
            long missingSearching,
            long missingOverdueSearches,
            long utlEquipment,
            long pendingDisposals
    ) {
    }
}
