package ir.negahdar.salamat.modules.identity.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** DTOهای مدیریت کاربران؛ هیچ‌کدام فیلد رمز عبور را برنمی‌گردانند. */
public final class UserDtos {

    private UserDtos() {
    }

    public record Create(
            @NotBlank(message = "نام و نام خانوادگی الزامی است") String fullName,
            @NotBlank(message = "شماره موبایل الزامی است") String mobile,
            @NotNull(message = "نقش الزامی است") Long roleId,
            @NotBlank(message = "رمز عبور الزامی است")
            @Size(min = 6, message = "رمز عبور حداقل ۶ کاراکتر باشد") String password
    ) {
    }

    public record ActiveUpdate(boolean active) {
    }

    /** پاسخ کاربر؛ بدون هیچ فیلد رمزی */
    public record Response(
            Long id, String fullName, String mobile,
            Long roleId, String roleName, boolean active
    ) {
    }

    public record RoleDto(Long id, String name) {
    }
}
