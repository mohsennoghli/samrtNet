package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import java.util.List;
import java.util.Optional;

/** دسترسی متمرکز به کاربران؛ ماژول‌های دیگر به‌جای UserRepository مستقیم، از این سرویس استفاده می‌کنند. */
public interface UserService {
    User findOrThrow(Long id);
    Optional<User> findByUsername(String username);
    List<UserDtos.Response> listAll();
    List<UserDtos.RoleDto> listRoles();
    UserDtos.Response create(UserDtos.Create dto);
    /** تغییر رمز عبور کاربر؛ رمز قدیمی باید درست باشد و رمز جدید حداقل ۶ کاراکتر. */
    UserDtos.Response changePassword(Long userId, String oldPassword, String newPassword);
    /** فعال/غیرفعال کردن کاربر (حذف فیزیکی نداریم). */
    UserDtos.Response setActive(Long id, boolean active);
    UserDtos.Response toResponse(User user);
}
