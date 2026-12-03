package ir.negahdar.salamat.modules.identity.web;

import ir.negahdar.salamat.modules.identity.service.JwtService;
import ir.negahdar.salamat.modules.identity.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ورود با موبایل و رمز عبور و صدور توکن JWT؛ بدون Spring Security. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;

    public AuthController(UserService userService, JwtService jwtService) {
        this.userService = userService;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest dto) {
        UserDtos.Response user = userService.authenticate(dto.mobile(), dto.password());
        String token = jwtService.createToken(user.id(), user.mobile(), user.roleName());
        return new AuthDtos.LoginResponse(
                user.id(), user.fullName(), user.mobile(), user.roleId(), user.roleName(), token);
    }

    @PatchMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody AuthDtos.ChangePasswordRequest dto,
                                            HttpServletRequest request) {
        Object authUserId = request.getAttribute("authUserId");
        if (!(authUserId instanceof Long userId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "توکن نامعتبر است یا منقضی شده است"));
        }
        return ResponseEntity.ok(userService.changePassword(userId, dto.oldPassword(), dto.newPassword()));
    }
}
