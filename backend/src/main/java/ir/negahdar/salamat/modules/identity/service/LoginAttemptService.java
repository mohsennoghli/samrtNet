package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.common.exception.LockedException;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** قفل حساب پس از ورودهای ناموفق متوالی: ۵ تلاش اشتباه → قفل ۱۵ دقیقه‌ای. */
@Service
public class LoginAttemptService {

    public static final int MAX_ATTEMPTS = 5;
    public static final int LOCK_MINUTES = 15;

    private final UserRepository userRepository;

    public LoginAttemptService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** اگر حساب قفل است، خطا می‌دهد. */
    @Transactional(readOnly = true)
    public void checkLocked(User user) {
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())) {
            throw new LockedException(
                    "حساب شما به دلیل ورودهای ناموفق متوالی موقتاً قفل شده است؛ لطفاً ۱۵ دقیقه دیگر دوباره تلاش کنید.");
        }
    }

    @Transactional
    public void recordFailure(User user) {
        int attempts = user.getFailedLoginAttempts() + 1;
        if (attempts >= MAX_ATTEMPTS) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_MINUTES));
        } else {
            user.setFailedLoginAttempts(attempts);
        }
        userRepository.save(user);
    }

    @Transactional
    public void recordSuccess(User user) {
        if (user.getFailedLoginAttempts() != 0 || user.getLockedUntil() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        }
    }
}
