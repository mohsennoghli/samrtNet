package ir.negahdar.salamat.modules.identity.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    /** نام کاربری یکتا برای ورود (به‌جای موبایل) */
    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(nullable = false, unique = true, length = 20)
    private String mobile;

    /** ایمیل برای یادآوری سررسید؛ اختیاری است و ممکن است خالی باشد. */
    @Column(length = 200)
    private String email;

    /** بخش سازمانی کاربر (مثل ICU یا مهندسی پزشکی)؛ اختیاری (گام ۱۸). */
    @Column(length = 200)
    private String department;

    /**
     * اجبار تغییر رمز در اولین ورود (گام ۱۸): کاربر تازه و کاربری که
     * رمز موقتش توسط مدیر بازنشانی شده، تا رمز خودش را نگذارد به هیچ
     * بخش برنامه دسترسی ندارد (فیلتر JWT جلوی بقیه مسیرها را می‌گیرد).
     */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    // نقش با EAGER خوانده می‌شود: فیلتر JWT کاربر را بدون تراکنش می‌خواند و
    // بلافاصله مجوزهای نقش را لازم دارد؛ با LAZY نشست بسته شده و
    // LazyInitializationException می‌داد و همه درخواست‌های بعد از ورود 500 می‌شدند.
    // جدول نقش فقط ۵ سطر دارد، پس هزینه EAGER ناچیز است.
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    /** هش BCrypt رمز عبور (نمک داخل خود هش است)؛ رمز هرگز به‌صورت متن ساده ذخیره نمی‌شود. */
    @Column(name = "password_hash", length = 128)
    private String passwordHash;

    /** نسخه توکن؛ با تغییر رمز یا غیرفعال‌شدن، یک واحد زیاد می‌شود و همه توکن‌های قبلی باطل می‌شوند. */
    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 1;

    /** شمارنده ورودهای ناموفق متوالی (برای قفل حساب) */
    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    /** پایان قفل موقت حساب؛ null یعنی قفل نیست. */
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public int getTokenVersion() { return tokenVersion; }
    public void setTokenVersion(int tokenVersion) { this.tokenVersion = tokenVersion; }
    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public void setFailedLoginAttempts(int failedLoginAttempts) { this.failedLoginAttempts = failedLoginAttempts; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(LocalDateTime lockedUntil) { this.lockedUntil = lockedUntil; }
}
