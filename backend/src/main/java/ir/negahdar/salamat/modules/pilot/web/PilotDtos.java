package ir.negahdar.salamat.modules.pilot.web;

import java.time.LocalDateTime;
import java.util.List;

/** DTOهای آماده‌سازی پایلوت (گام ۲۰): نقش‌ها، چک‌لیست و پشتیبان. */
public final class PilotDtos {

    private PilotDtos() {
    }

    public record PermissionItem(String code, String label, String module) {
    }

    public record RoleItem(Long id, String name, boolean admin,
                           List<String> permissions, long activeUsers,
                           long totalUsers) {
    }

    public record RolesMatrix(List<PermissionItem> permissions,
                              List<RoleItem> roles) {
    }

    public record UserChangeItem(Long id, String actorName,
                                 String targetUsername, String action,
                                 String actionLabel, String detail,
                                 LocalDateTime createdAt) {
    }

    public record ChecklistItem(String key, String group, String title,
                                String description, String route,
                                Boolean autoSatisfied, String autoDetail,
                                boolean manualDone, boolean done,
                                String note, String updatedBy,
                                LocalDateTime updatedAt) {
    }

    public record Checklist(List<ChecklistItem> items, int doneCount,
                            int totalCount, int percent) {
    }

    public record ChecklistUpdate(boolean done, String note) {
    }

    public record BackupItem(String name, String kind, String dbType,
                             String createdAt, String createdBy,
                             int attachmentFiles, long sizeBytes) {
    }

    public record BackupHistoryItem(Long id, String backupName, String kind,
                                    String status, String dbType,
                                    long sizeBytes, String createdBy,
                                    String detail, LocalDateTime createdAt) {
    }

    public record BackupSettings(String dbType, String backupDir,
                                 int retention, boolean scheduleEnabled,
                                 String note) {
    }

    public record BackupsView(BackupSettings settings,
                              List<BackupItem> backups,
                              List<BackupHistoryItem> history) {
    }

    public record RestoreRequest(String confirm) {
    }

    public record RestoreResult(String restoredBackup, String preRestoreBackup,
                                String message) {
    }
}
