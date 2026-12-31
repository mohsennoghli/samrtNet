package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.identity.model.Role;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.RevokedTokenRepository;
import ir.negahdar.salamat.modules.identity.repository.RoleRepository;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import ir.negahdar.salamat.modules.pilot.service.UserAuditService;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserAuditService auditService;

    public UserServiceImpl(UserRepository userRepository, RoleRepository roleRepository,
                           RevokedTokenRepository revokedTokenRepository,
                           PasswordEncoder passwordEncoder,
                           UserAuditService auditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    /** آیا کاربر دیگری به‌جز این کاربر، مدیر سیستم فعال است؟ */
    private boolean anotherActiveAdminExists(Long excludeUserId) {
        return userRepository.findAll().stream()
                .anyMatch(u -> !u.getId().equals(excludeUserId) && u.isActive()
                        && SecurityAuthorities.isAdmin(u.getRole()));
    }

    /**
     * آخرین مدیر سیستم فعال نباید حذف، غیرفعال یا از نقش مدیر
     * خارج شود؛ وگرنه بیمارستان از مدیریت سامانه قفل می‌شود (گام ۲۰).
     */
    private void guardLastAdmin(User user, String action) {
        if (user.isActive() && SecurityAuthorities.isAdmin(user.getRole())
                && !anotherActiveAdminExists(user.getId())) {
            throw new IllegalArgumentException(
                    "این کاربر آخرین مدیر سیستم فعال است و نمی‌توان او را "
                            + action + "؛ اول یک مدیر سیستم دوم بسازید.");
        }
    }

    @Override
    public User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("کاربر یافت نشد: " + id));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    @Override
    public List<UserDtos.Response> listAll() {
        return userRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    public List<UserDtos.RoleDto> listRoles() {
        return roleRepository.findAll().stream()
                .map(r -> new UserDtos.RoleDto(r.getId(), r.getName()))
                .toList();
    }

    @Override
    @Transactional
    public UserDtos.Response create(UserDtos.Create dto) {
        if (userRepository.existsByUsername(dto.username())) {
            throw new ConflictException("کاربری با این نام کاربری وجود دارد: " + dto.username());
        }
        if (userRepository.existsByMobile(dto.mobile())) {
            throw new ConflictException("کاربری با این شماره موبایل وجود دارد: " + dto.mobile());
        }
        Role role = roleRepository.findById(dto.roleId())
                .orElseThrow(() -> new NotFoundException("نقش یافت نشد: " + dto.roleId()));
        User user = new User();
        user.setFullName(dto.fullName());
        user.setUsername(dto.username());
        user.setMobile(dto.mobile());
        user.setEmail(blankToNull(dto.email()));
        user.setDepartment(blankToNull(dto.department()));
        user.setRole(role);
        user.setActive(true);
        // رمز اولیه را مدیر گذاشته است؛ کاربر در اولین ورود مجبور به تغییر آن است.
        user.setMustChangePassword(true);
        user.setPasswordHash(passwordEncoder.encode(dto.password()));
        User saved = userRepository.save(user);
        auditService.record("CREATE", saved,
                "کاربر با نقش «" + role.getName() + "» ساخته شد.");
        return toResponse(saved);
    }

    @Override
    @Transactional
    public UserDtos.Response changePassword(Long userId, String oldPassword, String newPassword) {
        User user = findOrThrow(userId);
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("رمز عبور فعلی نادرست است");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("رمز عبور جدید حداقل ۶ کاراکتر باشد");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        // نسخه توکن زیاد می‌شود؛ همه توکن‌های قبلی (حتی همین نشست) باطل می‌شوند.
        user.setTokenVersion(user.getTokenVersion() + 1);
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDtos.Response updateUser(Long id, UserDtos.Update dto) {
        User user = findOrThrow(id);
        if (!dto.username().equals(user.getUsername())
                && userRepository.existsByUsername(dto.username())) {
            throw new ConflictException("کاربری با این نام کاربری وجود دارد: " + dto.username());
        }
        if (!dto.mobile().equals(user.getMobile())
                && userRepository.existsByMobile(dto.mobile())) {
            throw new ConflictException("کاربری با این شماره موبایل وجود دارد: " + dto.mobile());
        }
        Role role = roleRepository.findById(dto.roleId())
                .orElseThrow(() -> new NotFoundException("نقش یافت نشد: " + dto.roleId()));
        String oldRoleName = user.getRole() == null ? null : user.getRole().getName();
        boolean roleChanged = user.getRole() == null
                || !role.getId().equals(user.getRole().getId());
        if (roleChanged && !SecurityAuthorities.isAdmin(role)) {
            guardLastAdmin(user, "از نقش مدیر سیستم خارج کرد");
        }
        user.setFullName(dto.fullName());
        user.setUsername(dto.username());
        user.setMobile(dto.mobile());
        user.setEmail(blankToNull(dto.email()));
        user.setDepartment(blankToNull(dto.department()));
        user.setRole(role);
        User saved = userRepository.save(user);
        if (roleChanged) {
            auditService.record("ROLE_CHANGE", saved,
                    "نقش از «" + oldRoleName + "» به «" + role.getName() + "» تغییر کرد.");
        } else {
            auditService.record("UPDATE", saved, "مشخصات کاربر ویرایش شد.");
        }
        return toResponse(saved);
    }

    @Override
    @Transactional
    public UserDtos.Response resetPassword(Long id, String newPassword) {
        User user = findOrThrow(id);
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("رمز عبور جدید حداقل ۶ کاراکتر باشد");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        // رمز بازنشانی‌شده موقت است؛ در اولین ورود باید عوض شود.
        user.setMustChangePassword(true);
        // نشست‌های کاربر با رمز جدید باطل می‌شوند؛ باید دوباره وارد شود.
        user.setTokenVersion(user.getTokenVersion() + 1);
        User saved = userRepository.save(user);
        auditService.record("RESET_PASSWORD", saved,
                "رمز عبور توسط مدیر بازنشانی شد؛ در اولین ورود باید عوض شود.");
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void deleteUser(Long id, Long currentUserId) {
        User user = findOrThrow(id);
        if (currentUserId != null && currentUserId.equals(id)) {
            throw new IllegalArgumentException("نمی‌توانید حساب خودتان را حذف کنید");
        }
        guardLastAdmin(user, "حذف کرد");
        auditService.record("DELETE", user,
                "کاربر با نقش «"
                        + (user.getRole() == null ? "-" : user.getRole().getName())
                        + "» حذف شد.");
        revokedTokenRepository.deleteByUserId(id);
        userRepository.delete(user);
        try {
            // تخلف کلید خارجی را همین‌جا آشکار می‌کنیم، نه هنگام commit.
            userRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(
                    "این کاربر در سوابق (دستور کار، درخواست تعمیر یا تجهیز) استفاده شده است؛ "
                            + "به‌جای حذف، او را غیرفعال کنید");
        }
    }

    @Override
    @Transactional
    public UserDtos.Response setActive(Long id, boolean active) {
        User user = findOrThrow(id);
        if (!active) {
            guardLastAdmin(user, "غیرفعال کرد");
        }
        user.setActive(active);
        if (!active) {
            // توکن‌های کاربر غیرفعال‌شده فوراً باطل شوند.
            user.setTokenVersion(user.getTokenVersion() + 1);
        }
        User saved = userRepository.save(user);
        auditService.record(active ? "ACTIVATE" : "DEACTIVATE", saved,
                active ? "کاربر فعال شد." : "کاربر غیرفعال و نشست‌هایش باطل شد.");
        return toResponse(saved);
    }

    @Override
    public UserDtos.Response toResponse(User user) {
        return new UserDtos.Response(
                user.getId(), user.getFullName(), user.getUsername(), user.getMobile(), user.getEmail(),
                user.getDepartment(),
                user.getRole() == null ? null : user.getRole().getId(),
                user.getRole() == null ? null : user.getRole().getName(),
                user.isActive(), user.isMustChangePassword()
        );
    }

    private static String blankToNull(String email) {
        return email == null || email.isBlank() ? null : email.trim();
    }
}
