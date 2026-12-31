package ir.negahdar.salamat.modules.pilot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** وضعیت دستی هر مورد چک‌لیست راه‌اندازی پایلوت (گام ۲۰). */
@Entity
@Table(name = "pilot_checklist_state")
public class PilotChecklistState {
    @Id
    @Column(name = "item_key", length = 80)
    private String itemKey;

    @Column(nullable = false)
    private boolean done = false;

    @Column(length = 1000)
    private String note;

    @Column(name = "updated_by", length = 200)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public String getItemKey() { return itemKey; }
    public void setItemKey(String itemKey) { this.itemKey = itemKey; }
    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
