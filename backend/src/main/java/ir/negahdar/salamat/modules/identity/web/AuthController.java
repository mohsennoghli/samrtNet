package ir.negahdar.salamat.modules.identity.web;

import ir.negahdar.salamat.modules.identity.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ورود ساده با موبایل و رمز عبور؛ بدون Spring Security و بدون توکن — فرانت‌اند کاربر برگشتی را نگه می‌دارد. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest dto) {
        UserDtos.Response user = userService.authenticate(dto.mobile(), dto.password());
        return new AuthDtos.LoginResponse(
                user.id(), user.fullName(), user.mobile(), user.roleId(), user.roleName());
    }
}
