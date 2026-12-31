package ir.negahdar.salamat.modules.missing.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.equipment.model.Location;
import ir.negahdar.salamat.modules.identity.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * پرونده «دستگاه پیدا نشد» (گام ۱۲): گزارش پیدا نشدن با آخرین محل و
 * تاریخ آخرین مشاهده و گزارش‌دهنده، گردش جستجو با مسئول و مهلت،
 * پیدا شدن با محل جدید و وضعیت سلامت، و UTL (Unable To Locate)
 * بعد از مهلت جستجو با تأیید سرپرست نت. سابقه دستگاه پاک نمی‌شود؛
 * پرونده بسته‌شده (پیدا‌شده یا اسقاط‌شده) در پرونده دستگاه می‌ماند.
 */
@Entity
@Table(name = "missing_cases")
public class MissingCase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MissingCaseState state = MissingCaseState.SEARCHING;

    /** وضعیت دستگاه قبل از پیدا نشدن، برای برگشت درست بعد از پیدا شدن. */
    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 20)
    private EquipmentStatus previousStatus;

    /** آخرین محلی که دستگاه آنجا دیده شده است. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_known_location_id")
    private Location lastKnownLocation;

    @Column(name = "last_seen_date")
    private LocalDate lastSeenDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by")
    private User reportedBy;

    @Column(name = "reported_at", nullable = false)
    private LocalDateTime reportedAt = LocalDateTime.now();

    @Column(columnDefinition = "TEXT")
    private String description;

    /** مسئول پیگیری جستجو. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "search_responsible_id")
    private User searchResponsible;

    /** مهلت پایان جستجو؛ بعد از آن UTL با تأیید سرپرست ممکن است. */
    @Column(name = "search_deadline", nullable = false)
    private LocalDate searchDeadline;

    @Column(name = "found_at")
    private LocalDateTime foundAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "found_by")
    private User foundBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "found_location_id")
    private Location foundLocation;

    @Enumerated(EnumType.STRING)
    @Column(name = "found_condition", length = 30)
    private FoundCondition foundCondition;

    @Column(name = "found_note", columnDefinition = "TEXT")
    private String foundNote;

    @Column(name = "utl_at")
    private LocalDateTime utlAt;

    /** سرپرستی که UTL را بعد از مهلت جستجو تأیید کرده است. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utl_approved_by")
    private User utlApprovedBy;

    @Column(name = "utl_note", columnDefinition = "TEXT")
    private String utlNote;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public MissingCaseState getState() { return state; }
    public void setState(MissingCaseState state) { this.state = state; }
    public EquipmentStatus getPreviousStatus() { return previousStatus; }
    public void setPreviousStatus(EquipmentStatus previousStatus) {
        this.previousStatus = previousStatus;
    }
    public Location getLastKnownLocation() { return lastKnownLocation; }
    public void setLastKnownLocation(Location lastKnownLocation) {
        this.lastKnownLocation = lastKnownLocation;
    }
    public LocalDate getLastSeenDate() { return lastSeenDate; }
    public void setLastSeenDate(LocalDate lastSeenDate) {
        this.lastSeenDate = lastSeenDate;
    }
    public User getReportedBy() { return reportedBy; }
    public void setReportedBy(User reportedBy) { this.reportedBy = reportedBy; }
    public LocalDateTime getReportedAt() { return reportedAt; }
    public void setReportedAt(LocalDateTime reportedAt) {
        this.reportedAt = reportedAt;
    }
    public String getDescription() { return description; }
    public void setDescription(String description) {
        this.description = description;
    }
    public User getSearchResponsible() { return searchResponsible; }
    public void setSearchResponsible(User searchResponsible) {
        this.searchResponsible = searchResponsible;
    }
    public LocalDate getSearchDeadline() { return searchDeadline; }
    public void setSearchDeadline(LocalDate searchDeadline) {
        this.searchDeadline = searchDeadline;
    }
    public LocalDateTime getFoundAt() { return foundAt; }
    public void setFoundAt(LocalDateTime foundAt) { this.foundAt = foundAt; }
    public User getFoundBy() { return foundBy; }
    public void setFoundBy(User foundBy) { this.foundBy = foundBy; }
    public Location getFoundLocation() { return foundLocation; }
    public void setFoundLocation(Location foundLocation) {
        this.foundLocation = foundLocation;
    }
    public FoundCondition getFoundCondition() { return foundCondition; }
    public void setFoundCondition(FoundCondition foundCondition) {
        this.foundCondition = foundCondition;
    }
    public String getFoundNote() { return foundNote; }
    public void setFoundNote(String foundNote) { this.foundNote = foundNote; }
    public LocalDateTime getUtlAt() { return utlAt; }
    public void setUtlAt(LocalDateTime utlAt) { this.utlAt = utlAt; }
    public User getUtlApprovedBy() { return utlApprovedBy; }
    public void setUtlApprovedBy(User utlApprovedBy) {
        this.utlApprovedBy = utlApprovedBy;
    }
    public String getUtlNote() { return utlNote; }
    public void setUtlNote(String utlNote) { this.utlNote = utlNote; }
}
