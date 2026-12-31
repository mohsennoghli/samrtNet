package ir.negahdar.salamat.modules.dashboard.service;

import ir.negahdar.salamat.modules.dashboard.web.DashboardDtos;
import java.time.LocalDate;

/** داشبورد مدیر (گام ۱۶): KPI، پارتو، MTBF/MTTR، آپ‌تایم و هزینه هر بخش. */
public interface ManagerDashboardService {

    DashboardDtos.Options options();

    DashboardDtos.Manager manager(LocalDate from, LocalDate to,
                                  Long locationId, Long categoryId);

    byte[] managerExcel(LocalDate from, LocalDate to,
                        Long locationId, Long categoryId);
}
