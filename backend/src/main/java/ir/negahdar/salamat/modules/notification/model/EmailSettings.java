package ir.negahdar.salamat.modules.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * تنظیم سرور ایمیل (SMTP) که مدیر از داخل برنامه وارد می‌کند — یک سطر (id=1).
 * اگر خالی باشد، متغیرهای محیطی SMTP_* نصب داکری بیمارستان پیش‌فرض‌اند.
 * رمز فقط در دیتابیس می‌ماند و هرگز در پاسخ API برنمی‌گردد.
 */
@Entity
@Table(name = "email_settings")
public class EmailSettings {

    public static final Long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(length = 200)
    private String host;

    @Column(nullable = false)
    private int port = 587;

    @Column(length = 200)
    private String username;

    @Column(length = 500)
    private String password;

    @Column(name = "mail_from", length = 200)
    private String mailFrom;

    /** STARTTLS (پورت 587، مثل جیمیل) یا SSL مستقیم (پورت 465) یا هیچ‌کدام. */
    @Column(name = "security_mode", nullable = false, length = 10)
    private String securityMode = "STARTTLS";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getMailFrom() { return mailFrom; }
    public void setMailFrom(String mailFrom) { this.mailFrom = mailFrom; }
    public String getSecurityMode() { return securityMode; }
    public void setSecurityMode(String securityMode) { this.securityMode = securityMode; }
}
