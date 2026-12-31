package ir.negahdar.salamat.modules.reports.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * تنظیم تک‌سطری سربرگ بسته اسناد اعتباربخشی (گام ۱۷): نام بیمارستان
 * و واحدی که روی صفحه گزارش، اکسل و PDF چاپ می‌شود. فقط یک سطر با
 * شناسه ۱ دارد و از صفحه «بسته اسناد اعتباربخشی» ویرایش می‌شود.
 */
@Entity
@Table(name = "accreditation_settings")
public class AccreditationSettings {

    @Id
    private Long id;

    @Column(name = "hospital_name", nullable = false, length = 200)
    private String hospitalName;

    @Column(name = "unit_name", nullable = false, length = 200)
    private String unitName;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getHospitalName() {
        return hospitalName;
    }

    public void setHospitalName(String hospitalName) {
        this.hospitalName = hospitalName;
    }

    public String getUnitName() {
        return unitName;
    }

    public void setUnitName(String unitName) {
        this.unitName = unitName;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
