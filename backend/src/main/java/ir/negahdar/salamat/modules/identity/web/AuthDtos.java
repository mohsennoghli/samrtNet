package ir.negahdar.salamat.modules.identity.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** ورود ساده با موبایل و رمز عبور (بدون Spring Security). */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "شماره موبایل الزامی است") String mobile,
            @NotBlank(message = "رمز عبور الزامی است") String password
    ) {
    }

    /** پاسخ ورود؛ بدون هیچ فیلد رمزی؛ token در انتها اضافه شده است */
    public record LoginResponse(
            Long id, String fullName, String mobile,
            Long roleId, String roleName, String token
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "رمز عبور فعلی الزامی است") String oldPassword,
            @NotBlank(message = "رمز عبور جدید الزامی است")
            @Size(min = 6, message = "رمز عبور جدید حداقل ۶ کاراکتر باشد") String newPassword
    ) {
    }
}
