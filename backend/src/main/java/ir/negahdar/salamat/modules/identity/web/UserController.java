package ir.negahdar.salamat.modules.identity.web;

import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** تعریف و مدیریت کاربران: فهرست، نقش‌ها، ایجاد و فعال/غیرفعال کردن. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserDtos.Response> listAll() {
        return userService.listAll();
    }

    /** نقش‌های موجود (از داده‌های اولیه) برای انتخاب در فرم تعریف کاربر */
    @GetMapping("/roles")
    public List<UserDtos.RoleDto> listRoles() {
        return userService.listRoles();
    }

    @PostMapping
    public ResponseEntity<UserDtos.Response> create(@Valid @RequestBody UserDtos.Create dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(dto));
    }

    @PatchMapping("/{id}/active")
    public UserDtos.Response setActive(@PathVariable Long id, @RequestBody UserDtos.ActiveUpdate body) {
        return userService.setActive(id, body.active());
    }

    /** ویرایش مشخصات کاربر (نام، نام کاربری، موبایل، نقش) */
    @PatchMapping("/{id}")
    public UserDtos.Response update(@PathVariable Long id, @Valid @RequestBody UserDtos.Update dto) {
        return userService.updateUser(id, dto);
    }

    /** بازنشانی رمز عبور کاربر توسط مدیر؛ رمز قدیمی کاربر لازم نیست */
    @PostMapping("/{id}/reset-password")
    public UserDtos.Response resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody UserDtos.ResetPassword body) {
        return userService.resetPassword(id, body.newPassword());
    }

    /** حذف کاربر؛ محافظت‌ها در سرویس اعمال می‌شود (خود، آخرین مدیر، سوابق) */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @AuthenticationPrincipal AppUserDetails principal) {
        userService.deleteUser(id, principal == null ? null : principal.getUserId());
        return ResponseEntity.noContent().build();
    }
}
