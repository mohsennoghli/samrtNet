package ir.negahdar.salamat.modules.dashboard.web;

import ir.negahdar.salamat.modules.dashboard.service.DashboardService;
import ir.negahdar.salamat.modules.dashboard.service.ManagerDashboardService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** آمار خواندنی داشبورد و داشبورد مدیر (گام ۱۶) */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final ManagerDashboardService managerDashboardService;

    public DashboardController(DashboardService dashboardService,
                               ManagerDashboardService managerDashboardService) {
        this.dashboardService = dashboardService;
        this.managerDashboardService = managerDashboardService;
    }

    @GetMapping("/stats")
    public DashboardDtos.Stats getStats() {
        return dashboardService.getStats();
    }

    /** گزینه‌های فیلتر بخش و دسته داشبورد مدیر. */
    @GetMapping("/manager/options")
    public DashboardDtos.Options getManagerOptions() {
        return managerDashboardService.options();
    }

    /**
     * داشبورد مدیر برای بازه و فیلتر بخش/دسته؛ بدون بازه، ۱۲ ماه
     * اخیر (امروز و ۳۶۴ روز پیش از آن) حساب می‌شود.
     */
    @GetMapping("/manager")
    public DashboardDtos.Manager getManager(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) Long categoryId) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(364) : from;
        return managerDashboardService.manager(start, end, locationId,
                categoryId);
    }

    /** اکسل راست‌چین چندشیتی داشبورد مدیر با همان بازه و فیلترها. */
    @GetMapping("/manager.xlsx")
    public ResponseEntity<byte[]> getManagerExcel(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) Long categoryId) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(364) : from;
        byte[] body = managerDashboardService.managerExcel(start, end,
                locationId, categoryId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("manager-dashboard.xlsx")
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument"
                                + ".spreadsheetml.sheet"))
                .body(body);
    }
}
