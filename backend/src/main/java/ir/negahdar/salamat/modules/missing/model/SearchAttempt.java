package ir.negahdar.salamat.modules.missing.model;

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
import java.time.LocalDateTime;

/** یک تلاش جستجو در پرونده دستگاه پیدا‌نشده (گام ۱۲). */
@Entity
@Table(name = "missing_search_attempts")
public class SearchAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "missing_case_id", nullable = false)
    private MissingCase missingCase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempted_by")
    private User attemptedBy;

    @Column(name = "attempted_at", nullable = false)
    private LocalDateTime attemptedAt = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SearchMethod method;

    /** محلی که جستجو شد، اگر از فهرست مکان‌ها باشد. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "searched_location_id")
    private Location searchedLocation;

    /** شرح آزاد محل جستجو وقتی مکان در فهرست نیست. */
    @Column(name = "searched_place", length = 300)
    private String searchedPlace;

    @Column(columnDefinition = "TEXT")
    private String resultNote;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public MissingCase getMissingCase() { return missingCase; }
    public void setMissingCase(MissingCase missingCase) {
        this.missingCase = missingCase;
    }
    public User getAttemptedBy() { return attemptedBy; }
    public void setAttemptedBy(User attemptedBy) {
        this.attemptedBy = attemptedBy;
    }
    public LocalDateTime getAttemptedAt() { return attemptedAt; }
    public void setAttemptedAt(LocalDateTime attemptedAt) {
        this.attemptedAt = attemptedAt;
    }
    public SearchMethod getMethod() { return method; }
    public void setMethod(SearchMethod method) { this.method = method; }
    public Location getSearchedLocation() { return searchedLocation; }
    public void setSearchedLocation(Location searchedLocation) {
        this.searchedLocation = searchedLocation;
    }
    public String getSearchedPlace() { return searchedPlace; }
    public void setSearchedPlace(String searchedPlace) {
        this.searchedPlace = searchedPlace;
    }
    public String getResultNote() { return resultNote; }
    public void setResultNote(String resultNote) {
        this.resultNote = resultNote;
    }
}
