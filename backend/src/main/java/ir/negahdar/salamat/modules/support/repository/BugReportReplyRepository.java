package ir.negahdar.salamat.modules.support.repository;

import ir.negahdar.salamat.modules.support.model.BugReportReply;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BugReportReplyRepository extends JpaRepository<BugReportReply, Long> {
    /** پاسخ‌های یک گزارش به ترتیب زمان ثبت (گفت‌وگو از قدیمی به جدید). */
    List<BugReportReply> findByReportIdOrderByCreatedAtAscIdAsc(Long reportId);
}
