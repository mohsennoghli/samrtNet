package ir.negahdar.salamat.modules.identity.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** DTOهای مدیریت کاربران؛ هیچ‌کدام فیلد رمز عبور را برنمی‌گردانند. */
public final class UserDtos {

    private UserDtos() {
    }

    public record Create(
            @NotBlank(message = "نام و نام خانوادگی الزامی است") String fullName,
            @NotBlank(message = "نام کاربری الزامی است")
            @Size(min = 3, max = 64, message = "نام کاربری حداقل ۳ کاراکتر باشد") String username,
            @NotBlank(message = "شماره موبایل الزامی است") String mobile,
            @Email(message = "ایمیل معتبر نیست") String email,
            @Size(max = 200, message = "بخش حداکثر ۲۰۰ کاراکتر باشد") String department,
            @NotNull(message = "نقش الزامی است") Long roleId,
            @NotBlank(message = "رمز عبور الزامی است")
            @Size(min = 6, message = "رمز عبور حداقل ۶ کاراکتر باشد") String password
    ) {
    }

    public record ActiveUpdate(boolean active) {
    }

    public record Update(
            @NotBlank(message = "نام و نام خانوادگی الزامی است") String fullName,
            @NotBlank(message = "نام کاربری الزامی است")
            @Size(min = 3, max = 64, message = "نام کاربری حداقل ۳ کاراکتر باشد") String username,
            @NotBlank(message = "شماره موبایل الزامی است") String mobile,
            @Email(message = "ایمیل معتبر نیست") String email,
            @Size(max = 200, message = "بخش حداکثر ۲۰۰ کاراکتر باشد") String department,
            @NotNull(message = "نقش الزامی است") Long roleId
    ) {
    }

    public record ResetPassword(
            @NotBlank(message = "رمز عبور جدید الزامی است")
            @Size(min = 6, message = "رمز عبور جدید حداقل ۶ کاراکتر باشد") String newPassword
    ) {
    }

    /** پاسخ کاربر؛ بدون هیچ فیلد رمزی */
    public record Response(
            Long id, String fullName, String username, String mobile, String email,
            String department,
            Long roleId, String roleName, boolean active,
            boolean mustChangePassword
    ) {
    }

    public record RoleDto(Long id, String name) {
    }
}
