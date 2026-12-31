package ir.negahdar.salamat.modules.inventory.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * دستگاه مرتبط یک قطعه (گام ۱۴): این قطعه برای کدام دستگاه‌ها به کار
 * می‌رود. در پرونده دستگاه قطعات مرتبط و در جزئیات قطعه دستگاه‌هایش
 * دیده می‌شود و تطبیق فراخوان قطعه (گام ۹) هم از همین رابطه و هم از
 * مصرف روی دستور کار دستگاه را پیدا می‌کند.
 */
@Entity
@Table(name = "part_equipment",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_part_equipment",
                columnNames = {"part_id", "equipment_id"}))
public class PartEquipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "part_id", nullable = false)
    private Part part;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(length = 300)
    private String note;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Part getPart() { return part; }
    public void setPart(Part part) { this.part = part; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
