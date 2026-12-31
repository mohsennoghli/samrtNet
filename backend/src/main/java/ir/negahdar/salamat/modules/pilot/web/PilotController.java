package ir.negahdar.salamat.modules.pilot.web;

import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.pilot.service.BackupService;
import ir.negahdar.salamat.modules.pilot.service.PilotService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * آماده‌سازی پایلوت (گام ۲۰): فقط مدیر سیستم (در SecurityConfig
 * مسیر /api/pilot/** با دسترسی ADMIN محافظت می‌شود) — ماتریس
 * نقش‌ها، سابقه تغییر کاربر، چک‌لیست راه‌اندازی و پشتیبان‌گیری.
 */
@RestController
@RequestMapping("/api/pilot")
public class PilotController {

    private final PilotService pilotService;
    private final BackupService backupService;

    public PilotController(PilotService pilotService,
                           BackupService backupService) {
        this.pilotService = pilotService;
        this.backupService = backupService;
    }

    @GetMapping("/roles-matrix")
    public PilotDtos.RolesMatrix rolesMatrix() {
        return pilotService.rolesMatrix();
    }

    @GetMapping("/user-changes")
    public java.util.List<PilotDtos.UserChangeItem> userChanges() {
        return pilotService.userChanges();
    }

    @GetMapping("/checklist")
    public PilotDtos.Checklist checklist() {
        return pilotService.checklist();
    }

    @PutMapping("/checklist/{key}")
    public PilotDtos.Checklist updateChecklist(
            @PathVariable String key,
            @RequestBody PilotDtos.ChecklistUpdate body,
            @AuthenticationPrincipal AppUserDetails principal) {
        return pilotService.updateChecklistItem(key, body.done(), body.note(),
                actor(principal));
    }

    @GetMapping("/backups")
    public PilotDtos.BackupsView backups() {
        return new PilotDtos.BackupsView(backupService.settings(),
                backupService.listBackups(), backupService.history());
    }

    @PostMapping("/backups")
    public PilotDtos.BackupItem createBackup(
            @AuthenticationPrincipal AppUserDetails principal) {
        return backupService.createBackup("MANUAL", actor(principal), null);
    }

    @GetMapping("/backups/{name}/download")
    public ResponseEntity<byte[]> downloadBackup(@PathVariable String name) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + name + ".zip\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(backupService.downloadZip(name));
    }

    @PostMapping("/backups/{name}/restore")
    public PilotDtos.RestoreResult restore(
            @PathVariable String name,
            @RequestBody PilotDtos.RestoreRequest body,
            @AuthenticationPrincipal AppUserDetails principal) {
        return backupService.restore(name, body.confirm(), actor(principal));
    }

    private static String actor(AppUserDetails principal) {
        return principal == null ? "مدیر سیستم" : principal.getUsername();
    }
}
