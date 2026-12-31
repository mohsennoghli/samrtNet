package ir.negahdar.salamat.modules.identity.web;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.JwtService;
import ir.negahdar.salamat.modules.identity.service.LoginAttemptService;
import ir.negahdar.salamat.modules.identity.service.TokenRevocationService;
import ir.negahdar.salamat.modules.identity.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ورود با نام کاربری و رمز عبور و صدور توکن JWT؛ خروج (ابطال توکن) و تغییر رمز.
 * احراز هویت با Spring Security (AuthenticationManager + BCrypt) انجام می‌شود؛
 * ورودهای ناموفق متوالی حساب را موقتاً قفل می‌کنند.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttemptService;
    private final TokenRevocationService tokenRevocationService;

    public AuthController(UserService userService, JwtService jwtService,
                          AuthenticationManager authenticationManager,
                          LoginAttemptService loginAttemptService,
                          TokenRevocationService tokenRevocationService) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.loginAttemptService = loginAttemptService;
        this.tokenRevocationService = tokenRevocationService;
    }

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest dto) {
        User user = userService.findByUsername(dto.username())
                .orElseThrow(() -> new BadCredentialsException("نام کاربری یا رمز عبور نادرست است"));
        loginAttemptService.checkLocked(user);
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(dto.username(), dto.password()));
        } catch (BadCredentialsException e) {
            loginAttemptService.recordFailure(user);
            throw new BadCredentialsException("نام کاربری یا رمز عبور نادرست است");
        }
        loginAttemptService.recordSuccess(user);
        AppUserDetails principal = (AppUserDetails) auth.getPrincipal();
        String token = jwtService.createToken(user.getId(), user.getUsername(),
                user.getRole() == null ? null : user.getRole().getName(),
                user.getTokenVersion());
        return new AuthDtos.LoginResponse(
                user.getId(), user.getFullName(), user.getUsername(),
                user.getRole() == null ? null : user.getRole().getId(),
                user.getRole() == null ? null : user.getRole().getName(), token,
                user.isMustChangePassword(), user.getDepartment());
    }

    /** خروج: توکن جاری باطل می‌شود و دیگر قابل استفاده نیست. */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest request) {
        Object userId = request.getAttribute("authUserId");
        Object jti = request.getAttribute("authJti");
        Object exp = request.getAttribute("authExpiresAt");
        if (userId instanceof Long id && jti instanceof String tokenId && exp instanceof Long expEpoch) {
            User user = userService.findOrThrow(id);
            tokenRevocationService.revoke(tokenId, user,
                    LocalDateTime.ofInstant(Instant.ofEpochSecond(expEpoch), ZoneId.systemDefault()));
        }
        return ResponseEntity.ok(Map.of("message", "خروج انجام شد"));
    }

    @PatchMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody AuthDtos.ChangePasswordRequest dto,
                                            @AuthenticationPrincipal AppUserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "توکن نامعتبر است یا منقضی شده است"));
        }
        return ResponseEntity.ok(userService.changePassword(
                principal.getUserId(), dto.oldPassword(), dto.newPassword()));
    }
}
