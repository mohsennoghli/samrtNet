package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;

/** دسترسی متمرکز به کاربران؛ ماژول‌های دیگر به‌جای UserRepository مستقیم، از این سرویس استفاده می‌کنند. */
public interface UserService {
    User findOrThrow(Long id);
}
