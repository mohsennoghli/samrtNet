package ir.negahdar.salamat.modules.identity.web;

import ir.negahdar.salamat.modules.identity.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
}
