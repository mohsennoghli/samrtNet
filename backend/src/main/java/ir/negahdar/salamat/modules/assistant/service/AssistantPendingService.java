package ir.negahdar.salamat.modules.assistant.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.assistant.model.AssistantChangeHistory;
import ir.negahdar.salamat.modules.assistant.model.AssistantConversationContext;
import ir.negahdar.salamat.modules.assistant.model.AssistantPendingAction;
import ir.negahdar.salamat.modules.assistant.repository.AssistantChangeHistoryRepository;
import ir.negahdar.salamat.modules.assistant.repository.AssistantConversationContextRepository;
import ir.negahdar.salamat.modules.assistant.repository.AssistantPendingActionRepository;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * نگهداری اقدام مهم در انتظار تأیید، زمینه ارجاع «همون رو» و سابقه
 * تغییر دستیار چتی (گام ۱۸). هر کاربر حداکثر یک اقدام در انتظار دارد
 * و اقدام پس از ۱۵ دقیقه بی‌اعتبار می‌شود تا تأیید دیرهنگام، رکوردی
 * را که در این فاصله عوض شده اشتباهی تغییر ندهد؛ هنگام تأیید هم همه
 * اعتبارسنجی‌ها دوباره انجام می‌شود.
 */
@Service
@Transactional
public class AssistantPendingService {

    static final int EXPIRY_MINUTES = 15;

    private final AssistantPendingActionRepository pendingRepository;
    private final AssistantConversationContextRepository contextRepository;
    private final AssistantChangeHistoryRepository historyRepository;
    private final ObjectMapper mapper = new ObjectMapper();

    public AssistantPendingService(AssistantPendingActionRepository pendingRepository,
                                   AssistantConversationContextRepository contextRepository,
                                   AssistantChangeHistoryRepository historyRepository) {
        this.pendingRepository = pendingRepository;
        this.contextRepository = contextRepository;
        this.historyRepository = historyRepository;
    }

    /** اقدام در انتظار معتبر کاربر؛ منقضی‌شده حذف و null برگردانده می‌شود. */
    public AssistantPendingAction current(Long userId) {
        if (userId == null) {
            return null;
        }
        AssistantPendingAction pending = pendingRepository.findByUserId(userId).orElse(null);
        if (pending != null && pending.getExpiresAt().isBefore(LocalDateTime.now())) {
            pendingRepository.delete(pending);
            return null;
        }
        return pending;
    }

    public boolean hasExpired(Long userId) {
        if (userId == null) {
            return false;
        }
        return pendingRepository.findByUserId(userId)
                .map(p -> p.getExpiresAt().isBefore(LocalDateTime.now()))
                .orElse(false);
    }

    /** ذخیره پیش‌نویس ناقص یا پیش‌نمایش منتظر تأیید (جای اقدام قبلی). */
    public AssistantPendingAction save(Long userId, String actionType, String state,
                                       Map<String, Object> payload, String previewText) {
        AssistantPendingAction pending = pendingRepository.findByUserId(userId)
                .orElseGet(AssistantPendingAction::new);
        LocalDateTime now = LocalDateTime.now();
        if (pending.getId() == null) {
            pending.setUserId(userId);
            pending.setCreatedAt(now);
        }
        pending.setActionType(actionType);
        pending.setState(state);
        pending.setPayloadJson(writePayload(payload));
        pending.setPreviewText(previewText);
        pending.setUpdatedAt(now);
        pending.setExpiresAt(now.plusMinutes(EXPIRY_MINUTES));
        return pendingRepository.save(pending);
    }

    public void clear(Long userId) {
        if (userId != null) {
            pendingRepository.deleteByUserId(userId);
        }
    }

    public Map<String, Object> payloadOf(AssistantPendingAction pending) {
        try {
            return mapper.readValue(pending.getPayloadJson(),
                    new TypeReference<LinkedHashMap<String, Object>>() { });
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String writePayload(Map<String, Object> payload) {
        try {
            return mapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("ذخیره پیش‌نویس فرمان ممکن نشد", e);
        }
    }

    // ---------- زمینه «همون رو» ----------

    @Transactional(readOnly = true)
    public AssistantConversationContext context(Long userId) {
        return userId == null ? null
                : contextRepository.findById(userId).orElse(null);
    }

    public void remember(Long userId, Long equipmentId, Long workOrderId,
                         Long repairRequestId) {
        if (userId == null) {
            return;
        }
        AssistantConversationContext context = contextRepository.findById(userId)
                .orElseGet(() -> {
                    AssistantConversationContext created = new AssistantConversationContext();
                    created.setUserId(userId);
                    return created;
                });
        if (equipmentId != null) {
            context.setLastEquipmentId(equipmentId);
        }
        if (workOrderId != null) {
            context.setLastWorkOrderId(workOrderId);
        }
        if (repairRequestId != null) {
            context.setLastRepairRequestId(repairRequestId);
        }
        context.setUpdatedAt(LocalDateTime.now());
        contextRepository.save(context);
    }

    // ---------- سابقه تغییر ----------

    public void recordHistory(Long userId, String entityType, Long entityId,
                              String entityLabel, String fieldName,
                              String oldValue, String newValue, String summary) {
        AssistantChangeHistory history = new AssistantChangeHistory();
        history.setUserId(userId);
        history.setEntityType(entityType);
        history.setEntityId(entityId);
        history.setEntityLabel(entityLabel);
        history.setFieldName(fieldName);
        history.setOldValue(truncate(oldValue));
        history.setNewValue(truncate(newValue));
        history.setSummary(summary);
        history.setCreatedAt(LocalDateTime.now());
        historyRepository.save(history);
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }

    @Transactional(readOnly = true)
    public List<AssistantChangeHistory> historyFor(Long userId, boolean all) {
        return all
                ? historyRepository.findTop50ByOrderByCreatedAtDescIdDesc()
                : historyRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(userId);
    }
}
