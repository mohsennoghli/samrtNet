package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.common.exception.ConflictException;
import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.identity.model.Role;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.RoleRepository;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.web.UserDtos;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UserServiceImpl(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("کاربر یافت نشد: " + id));
    }

    /** ورود: کاربر باید فعال باشد و رمز با هش ذخیره‌شده مطابقت کند. */
    @Override
    public UserDtos.Response authenticate(String mobile, String rawPassword) {
        User user = userRepository.findByMobile(mobile)
                .orElseThrow(() -> new IllegalArgumentException("شماره موبایل یا رمز عبور نادرست است"));
        if (!user.isActive()) {
            throw new IllegalStateException("این کاربر غیرفعال شده است");
        }
        if (!PasswordHasher.matches(rawPassword, user.getPasswordSalt(), user.getPasswordHash())) {
            throw new IllegalArgumentException("شماره موبایل یا رمز عبور نادرست است");
        }
        return toResponse(user);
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
        if (userRepository.existsByMobile(dto.mobile())) {
            throw new ConflictException("کاربری با این شماره موبایل وجود دارد: " + dto.mobile());
        }
        Role role = roleRepository.findById(dto.roleId())
                .orElseThrow(() -> new NotFoundException("نقش یافت نشد: " + dto.roleId()));
        User user = new User();
        user.setFullName(dto.fullName());
        user.setMobile(dto.mobile());
        user.setRole(role);
        user.setActive(true);
        String salt = PasswordHasher.generateSalt();
        user.setPasswordSalt(salt);
        user.setPasswordHash(PasswordHasher.hash(dto.password(), salt));
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDtos.Response changePassword(Long userId, String oldPassword, String newPassword) {
        User user = findOrThrow(userId);
        if (!PasswordHasher.matches(oldPassword, user.getPasswordSalt(), user.getPasswordHash())) {
            throw new IllegalArgumentException("رمز عبور فعلی نادرست است");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("رمز عبور جدید حداقل ۶ کاراکتر باشد");
        }
        String salt = PasswordHasher.generateSalt();
        user.setPasswordSalt(salt);
        user.setPasswordHash(PasswordHasher.hash(newPassword, salt));
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDtos.Response setActive(Long id, boolean active) {
        User user = findOrThrow(id);
        user.setActive(active);
        return toResponse(userRepository.save(user));
    }

    @Override
    public UserDtos.Response toResponse(User user) {
        return new UserDtos.Response(
                user.getId(), user.getFullName(), user.getMobile(),
                user.getRole() == null ? null : user.getRole().getId(),
                user.getRole() == null ? null : user.getRole().getName(),
                user.isActive()
        );
    }
}
