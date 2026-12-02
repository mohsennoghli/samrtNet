package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import java.util.List;

/** دسترسی متمرکز به کاربران؛ ماژول‌های دیگر به‌جای UserRepository مستقیم، از این سرویس استفاده می‌کنند. */
public interface UserService {
    User findOrThrow(Long id);
    /** ورود با موبایل و رمز عبور؛ در صورت نادرست بودن، خطا می‌دهد. */
    UserDtos.Response authenticate(String mobile, String rawPassword);
    List<UserDtos.Response> listAll();
    List<UserDtos.RoleDto> listRoles();
    UserDtos.Response create(UserDtos.Create dto);
    /** فعال/غیرفعال کردن کاربر (حذف فیزیکی نداریم). */
    UserDtos.Response setActive(Long id, boolean active);
    UserDtos.Response toResponse(User user);
}
