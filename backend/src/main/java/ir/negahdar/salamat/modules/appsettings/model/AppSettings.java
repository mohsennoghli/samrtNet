package ir.negahdar.salamat.modules.appsettings.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** تنظیمات عمومی برنامه که مدیر از داخل برنامه تعیین می‌کند — یک سطر (id=1). */
@Entity
@Table(name = "app_settings")
public class AppSettings {

    public static final Long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    /**
     * آدرس عمومی/شبکه‌ای برنامه برای لینک داخل QR برچسب دستگاه؛ مثلاً
     * http://192.168.1.10:5173 یا دامنه داخلی بیمارستان. خالی یعنی آدرس فعلی
     * مرورگر کاربر هنگام ساخت برچسب استفاده شود.
     */
    @Column(name = "public_base_url", length = 500)
    private String publicBaseUrl;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPublicBaseUrl() { return publicBaseUrl; }
    public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
}
