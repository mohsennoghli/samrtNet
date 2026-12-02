package ir.negahdar.salamat.modules.identity.web;

import jakarta.validation.constraints.NotBlank;

/** ورود ساده با موبایل و رمز عبور (بدون Spring Security). */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "شماره موبایل الزامی است") String mobile,
            @NotBlank(message = "رمز عبور الزامی است") String password
    ) {
    }

    /** پاسخ ورود؛ بدون هیچ فیلد رمزی */
    public record LoginResponse(
            Long id, String fullName, String mobile,
            Long roleId, String roleName
    ) {
    }
}
