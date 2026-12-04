package ir.negahdar.salamat.modules.support.repository;

import ir.negahdar.salamat.modules.support.model.BugReport;
import ir.negahdar.salamat.modules.support.model.BugStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BugReportRepository extends JpaRepository<BugReport, Long> {

    /** همه گزارش‌ها با فیلتر اختیاری وضعیت و جست‌وجو در عنوان و توضیح؛ تازه‌ترین اول. */
    @Query("SELECT r FROM BugReport r"
            + " WHERE (:status IS NULL OR r.status = :status)"
            + " AND (:q IS NULL OR r.title LIKE CONCAT('%', :q, '%') OR r.description LIKE CONCAT('%', :q, '%'))"
            + " ORDER BY r.createdAt DESC, r.id DESC")
    List<BugReport> search(@Param("status") BugStatus status, @Param("q") String q);

    /** فقط گزارش‌های خود کاربر، با همان فیلترها. */
    @Query("SELECT r FROM BugReport r"
            + " WHERE r.reporter.id = :reporterId"
            + " AND (:status IS NULL OR r.status = :status)"
            + " AND (:q IS NULL OR r.title LIKE CONCAT('%', :q, '%') OR r.description LIKE CONCAT('%', :q, '%'))"
            + " ORDER BY r.createdAt DESC, r.id DESC")
    List<BugReport> searchMine(@Param("reporterId") Long reporterId,
                               @Param("status") BugStatus status, @Param("q") String q);
}
