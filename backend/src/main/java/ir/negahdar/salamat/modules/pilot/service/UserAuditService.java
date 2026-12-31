package ir.negahdar.salamat.modules.pilot.service;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.pilot.model.UserChangeHistory;
import ir.negahdar.salamat.modules.pilot.repository.UserChangeHistoryRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * ثبت سابقه تغییرهای مهم کاربر و نقش (گام ۲۰). انجام‌دهنده از
 * نشست جاری خوانده می‌شود؛ رمز عبور هرگز در سابقه نوشته نمی‌شود.
 */
@Service
public class UserAuditService {

    private final UserChangeHistoryRepository repository;

    public UserAuditService(UserChangeHistoryRepository repository) {
        this.repository = repository;
    }

    public void record(String action, User target, String detail) {
        UserChangeHistory row = new UserChangeHistory();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails principal) {
            row.setActorUserId(principal.getUserId());
            row.setActorName(principal.getUsername());
        } else {
            row.setActorName("سیستم");
        }
        if (target != null) {
            row.setTargetUserId(target.getId());
            row.setTargetUsername(target.getUsername());
        }
        row.setAction(action);
        row.setDetail(detail);
        repository.save(row);
    }
}
