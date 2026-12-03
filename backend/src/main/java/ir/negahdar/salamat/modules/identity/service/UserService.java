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
    /** ویرایش مشخصات کاربر (نام، نام کاربری، موبایل، نقش)؛ یکتا بودن نام کاربری و موبایل بررسی می‌شود. */
    UserDtos.Response updateUser(Long id, UserDtos.Update dto);
    /** بازنشانی رمز عبور کاربر توسط مدیر؛ رمز قدیمی لازم نیست و نشست‌های کاربر باطل می‌شوند. */
    UserDtos.Response resetPassword(Long id, String newPassword);
    /** فعال/غیرفعال کردن کاربر. */
    UserDtos.Response setActive(Long id, boolean active);
    /** حذف کاربر؛ خودِ مدیر و آخرین مدیر فعال قابل حذف نیستند؛
     * کاربری که در سوابق (دستور کار، درخواست، تجهیز) استفاده شده قابل حذف نیست و باید غیرفعال شود. */
    void deleteUser(Long id, Long currentUserId);
    UserDtos.Response toResponse(User user);
}
