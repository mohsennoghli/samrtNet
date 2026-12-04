package ir.negahdar.salamat.modules.support.service;

import ir.negahdar.salamat.common.exception.ForbiddenException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.identity.service.UserService;
import ir.negahdar.salamat.modules.support.model.BugReport;
import ir.negahdar.salamat.modules.support.model.BugReportReply;
import ir.negahdar.salamat.modules.support.model.BugSeverity;
import ir.negahdar.salamat.modules.support.model.BugStatus;
import ir.negahdar.salamat.modules.support.repository.BugReportReplyRepository;
import ir.negahdar.salamat.modules.support.repository.BugReportRepository;
import ir.negahdar.salamat.modules.support.web.BugReportDtos;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BugReportServiceImpl implements BugReportService {

    private static final String SUPERVISOR_ROLE_NAME = "سرپرست نت";

    private final BugReportRepository reportRepository;
    private final BugReportReplyRepository replyRepository;
    private final UserService userService;

    public BugReportServiceImpl(BugReportRepository reportRepository,
                                BugReportReplyRepository replyRepository,
                                UserService userService) {
        this.reportRepository = reportRepository;
        this.replyRepository = replyRepository;
        this.userService = userService;
    }

    @Override
    public BugReportDtos.Response create(Long reporterId, BugReportDtos.Create dto) {
        User reporter = userService.findOrThrow(reporterId);
        String title = dto.title() == null ? null : dto.title().trim();
        String section = dto.section() == null ? null : dto.section().trim();
        if (title == null || title.isEmpty()) {
            throw new IllegalArgumentException("عنوان اشکال الزامی است");
        }
        if (section == null || section.isEmpty()) {
            throw new IllegalArgumentException("بخش الزامی است");
        }
        BugReport report = new BugReport();
        report.setTitle(title);
        report.setSection(section);
        report.setDescription(dto.description() == null ? null : dto.description().trim());
        report.setSeverity(dto.severity() == null || dto.severity().isBlank()
                ? BugSeverity.MEDIUM
                : BugSeverity.valueOf(dto.severity().trim().toUpperCase()));
        report.setStatus(BugStatus.NEW);
        report.setReporter(reporter);
        return toResponse(reportRepository.save(report));
    }

    @Transactional(readOnly = true)
    @Override
    public List<BugReportDtos.Response> list(Long userId, String q, String status) {
        User user = userService.findOrThrow(userId);
        BugStatus statusFilter = parseStatus(status);
        String query = q == null || q.isBlank() ? null : q.trim();
        List<BugReport> reports = canManage(user)
                ? reportRepository.search(statusFilter, query)
                : reportRepository.searchMine(userId, statusFilter, query);
        return reports.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    @Override
    public BugReportDtos.Response getById(Long userId, Long id) {
        User user = userService.findOrThrow(userId);
        BugReport report = findOrThrow(id);
        requireVisible(user, report);
        return toResponse(report);
    }

    @Override
    public BugReportDtos.Response reply(Long userId, Long id, BugReportDtos.ReplyRequest dto) {
        User author = userService.findOrThrow(userId);
        requireManage(author);
        BugReport report = findOrThrow(id);
        String message = dto.message() == null ? null : dto.message().trim();
        if (message == null || message.isEmpty()) {
            throw new IllegalArgumentException("متن پاسخ الزامی است");
        }
        BugReportReply reply = new BugReportReply();
        reply.setReport(report);
        reply.setAuthor(author);
        reply.setMessage(message);
        replyRepository.save(reply);

        // پاسخ مدیر، وضعیت گزارش را خودکار به «پاسخ داده شد» می‌برد.
        report.setStatus(BugStatus.ANSWERED);
        report.setUpdatedAt(LocalDateTime.now());
        return toResponse(reportRepository.save(report));
    }

    @Override
    public BugReportDtos.Response updateStatus(Long userId, Long id, String status) {
        User user = userService.findOrThrow(userId);
        BugReport report = findOrThrow(id);
        BugStatus target = parseStatus(status);
        if (target == null) {
            throw new IllegalArgumentException("وضعیت الزامی است");
        }
        switch (target) {
            case IN_REVIEW -> {
                requireManage(user);
                if (report.getStatus() != BugStatus.NEW) {
                    throw new IllegalStateException("فقط گزارش جدید (NEW) به «در حال بررسی» می‌رود؛ وضعیت فعلی: " + report.getStatus());
                }
            }
            case CLOSED -> {
                if (!canManage(user) && !report.getReporter().getId().equals(userId)) {
                    throw new ForbiddenException("فقط گزارش‌دهنده یا مدیر می‌تواند گزارش را ببندد");
                }
                if (report.getStatus() != BugStatus.ANSWERED) {
                    throw new IllegalStateException("فقط گزارش پاسخ‌داده‌شده (ANSWERED) بسته می‌شود؛ وضعیت فعلی: " + report.getStatus());
                }
            }
            default -> throw new IllegalStateException("تغییر وضعیت به " + target + " از این مسیر مجاز نیست");
        }
        report.setStatus(target);
        report.setUpdatedAt(LocalDateTime.now());
        return toResponse(reportRepository.save(report));
    }

    @Override
    public BugReport findOrThrow(Long id) {
        return reportRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("گزارش اشکال یافت نشد: " + id));
    }

    @Override
    public BugReportDtos.Response toResponse(BugReport report) {
        List<BugReportDtos.ReplyResponse> replies = replyRepository
                .findByReportIdOrderByCreatedAtAscIdAsc(report.getId()).stream()
                .map(r -> new BugReportDtos.ReplyResponse(
                        r.getId(),
                        r.getAuthor().getFullName(),
                        canManage(r.getAuthor()),
                        r.getMessage(),
                        r.getCreatedAt()))
                .toList();
        return new BugReportDtos.Response(
                report.getId(), report.getTitle(), report.getSection(),
                report.getSeverity().name(), report.getDescription(),
                report.getReporter().getId(), report.getReporter().getFullName(),
                report.getStatus().name(),
                report.getCreatedAt(), report.getUpdatedAt(),
                replies);
    }

    /** مدیر سیستم (مجوز "*") یا سرپرست نت: همه گزارش‌ها را می‌بیند و پاسخ می‌دهد. */
    private boolean canManage(User user) {
        if (user.getRole() == null) {
            return false;
        }
        return SecurityAuthorities.isAdmin(user.getRole())
                || SUPERVISOR_ROLE_NAME.equals(user.getRole().getName());
    }

    private void requireManage(User user) {
        if (!canManage(user)) {
            throw new ForbiddenException("فقط مدیر سیستم یا سرپرست نت می‌تواند پاسخ بدهد");
        }
    }

    private void requireVisible(User user, BugReport report) {
        if (!canManage(user) && !report.getReporter().getId().equals(user.getId())) {
            throw new ForbiddenException("به این گزارش دسترسی ندارید");
        }
    }

    private BugStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return BugStatus.valueOf(status.trim().toUpperCase());
    }
}
