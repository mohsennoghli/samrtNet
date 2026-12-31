// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// دستیار هوشمند فاز ۲ (چت)
export interface AssistantChatAction {
  type:
    | 'work-order'
    | 'repair-request'
    | 'equipment'
    | 'equipment-list'
    | 'report'
    | 'prediction'
    | 'users'
    | 'confirm'
    | 'cancel';
  label: string;
  workOrderId: number | null;
  equipmentId: number | null;
  repairRequestId: number | null;
}

export interface AssistantChatResponse {
  reply: string;
  actions: AssistantChatAction[];
}

// سابقه تغییر اقدام مهم دستیار چتی (گام ۱۸)؛ بدون هیچ رمزی.
export interface AssistantHistoryItem {
  id: number;
  entityType: string;
  entityId: number | null;
  entityLabel: string;
  fieldName: string | null;
  oldValue: string | null;
  newValue: string | null;
  summary: string;
  actorName: string;
  createdAt: string;
}

// فرمان صوتی آفلاین: تبدیل صدا به متن با مدل محلی در ai-service پایتون.
export interface VoiceStatus {
  available: boolean;
  model: string;
  reason: string | null;
}

export interface TranscribeResponse {
  text: string;
  model: string;
}
