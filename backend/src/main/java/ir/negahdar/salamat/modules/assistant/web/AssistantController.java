package ir.negahdar.salamat.modules.assistant.web;

import ir.negahdar.salamat.modules.assistant.service.AssistantService;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** چت دستیار هوشمند فاز ۲. */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/chat")
    public AssistantDtos.ChatResponse chat(
            @AuthenticationPrincipal AppUserDetails principal,
            @Valid @RequestBody AssistantDtos.ChatRequest request) {
        Long userId = principal == null ? null : principal.getUserId();
        return assistantService.chat(userId, request.message());
    }

    /** سابقه تغییر اقدام‌های مهم دستیار چتی (گام ۱۸). */
    @GetMapping("/history")
    public List<AssistantDtos.HistoryItem> history(
            @AuthenticationPrincipal AppUserDetails principal) {
        Long userId = principal == null ? null : principal.getUserId();
        return assistantService.history(userId);
    }
}
