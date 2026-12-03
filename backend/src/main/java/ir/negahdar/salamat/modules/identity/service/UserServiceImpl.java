package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.identity.model.Role;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.RoleRepository;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import java.util.List;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository, RoleRepository roleRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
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
        user.setRole(role);
        user.setActive(true);
        user.setPasswordHash(passwordEncoder.encode(dto.password()));
        return toResponse(userRepository.save(user));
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
        // نسخه توکن زیاد می‌شود؛ همه توکن‌های قبلی (حتی همین نشست) باطل می‌شوند.
        user.setTokenVersion(user.getTokenVersion() + 1);
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDtos.Response setActive(Long id, boolean active) {
        User user = findOrThrow(id);
        user.setActive(active);
        if (!active) {
            // توکن‌های کاربر غیرفعال‌شده فوراً باطل شوند.
            user.setTokenVersion(user.getTokenVersion() + 1);
        }
        return toResponse(userRepository.save(user));
    }

    @Override
    public UserDtos.Response toResponse(User user) {
        return new UserDtos.Response(
                user.getId(), user.getFullName(), user.getUsername(), user.getMobile(),
                user.getRole() == null ? null : user.getRole().getId(),
                user.getRole() == null ? null : user.getRole().getName(),
                user.isActive()
        );
    }
}
