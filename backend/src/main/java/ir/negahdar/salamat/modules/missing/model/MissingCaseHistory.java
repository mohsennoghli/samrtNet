package ir.negahdar.salamat.modules.missing.model;

import ir.negahdar.salamat.modules.identity.model.User;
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

/**
 * سابقه هر رویداد پرونده پیدا نشد/UTL (گام ۱۲): گزارش، تلاش جستجو،
 * تمدید مهلت، پیدا شدن، UTL، بازگشایی جستجو و اسقاط.
 */
@Entity
@Table(name = "missing_case_history")
public class MissingCaseHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "missing_case_id", nullable = false)
    private MissingCase missingCase;

    /** REPORTED / ATTEMPT / DEADLINE_EXTENDED / FOUND / UTL / REOPENED / SCRAPPED */
    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public MissingCase getMissingCase() { return missingCase; }
    public void setMissingCase(MissingCase missingCase) {
        this.missingCase = missingCase;
    }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public User getActor() { return actor; }
    public void setActor(User actor) { this.actor = actor; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
