package ir.negahdar.salamat.modules.assistant.service;

import ir.negahdar.salamat.modules.assistant.web.AssistantDtos;

/**
 * دستیار هوشمند فاز ۲.
 *
 * فعلاً «مدل» یک مفسر قانون‌محور فارسی است (بدون سرویس بیرونی، بدون کلید،
 * بدون هزینه)؛ ابزارها در AssistantTools جدا هستند تا وقتی مدل زبانی
 * انتخاب شد (Spring AI با OpenAI یا Ollama) همان ابزارها با {@code @Tool}
 * به ChatClient وصل شوند و فقط همین لایه تفسیر جایگزین شود.
 */
public interface AssistantService {
    AssistantDtos.ChatResponse chat(Long userId, String message);

    /** سابقه تغییر اقدام‌های مهم دستیار؛ مدیر/سرپرست همه را می‌بیند. */
    java.util.List<AssistantDtos.HistoryItem> history(Long userId);
}
