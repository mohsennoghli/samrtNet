package ir.negahdar.salamat.modules.identity.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** ورود با نام کاربری و رمز عبور (Spring Security + JWT). */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "نام کاربری الزامی است") String username,
            @NotBlank(message = "رمز عبور الزامی است") String password
    ) {
    }

    /** پاسخ ورود؛ بدون هیچ فیلد رمزی؛ token در انتها اضافه شده است */
    public record LoginResponse(
            Long id, String fullName, String username,
            Long roleId, String roleName, String token,
            boolean mustChangePassword, String department
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "رمز عبور فعلی الزامی است") String oldPassword,
            @NotBlank(message = "رمز عبور جدید الزامی است")
            @Size(min = 6, message = "رمز عبور جدید حداقل ۶ کاراکتر باشد") String newPassword
    ) {
    }
}
