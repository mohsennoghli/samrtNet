// گفت‌وگوی چتی دستیار — مشترک بین چت شناور و صفحه اختصاصی «دستیار چتی».
// کاربر با یک جمله فارسی کار را انجام می‌دهد و نتیجه، دکمه «مشاهده» دارد.
import { useEffect, useRef, useState } from 'react';
import { getVoiceStatus, sendAssistantMessage } from '@/features/assistant/api.ts';
import type { AssistantChatAction, VoiceStatus } from '@/features/assistant/types.ts';
import Icon from '@/shared/components/icons.tsx';
import { useOfflineVoiceInput, useVoiceInput } from '@/features/assistant/hooks/useVoiceInput.ts';

type VoiceMode = 'browser' | 'offline';

const VOICE_MODE_KEY = 'negahdar-voice-mode';

function savedVoiceMode(): VoiceMode | null {
  try {
    const saved = localStorage.getItem(VOICE_MODE_KEY);
    return saved === 'browser' || saved === 'offline' ? saved : null;
  } catch {
    return null;
  }
}

interface ChatMessage {
  role: 'user' | 'assistant';
  text: string;
  actions?: AssistantChatAction[];
}

export interface AssistantNavigation {
  onOpenWorkOrder: (id: number) => void;
  onOpenWorkOrders: () => void;
  onOpenRepairRequests: () => void;
  onOpenEquipment: (id: number) => void;
  onOpenEquipmentList: () => void;
  onOpenReports: () => void;
  onOpenPrediction?: () => void;
  onOpenUsers?: () => void;
}

const SUGGESTIONS = [
  'برای ونتیلاتور ICU حکم کار بزن',
  'دستگاه جدید بساز: نام مانیتور تست، دسته مانیتورینگ، محل ICU، سازنده Philips، مدل MX500، سریال SN-123',
  'کاربر جدید بساز: نام رضا احمدی، نام کاربری reza.ahmadi، نقش تکنسین، بخش ICU، تلفن 09123456789',
  'دستور کار WO-0007 رو به محمد کریمی تخصیص بده',
  'درخواست REQ-0001 رو با اولویت بالا به دستور کار تبدیل کن',
  'درخواست REQ-0005 رو رد کن، دلیل: تکراری است',
  'محل مانیتور علائم حیاتی رو به CCU تغییر بده',
  'کدام دستگاه‌ها در خطر خرابی‌اند؟',
  'اولویت دستور کار WO-0007 رو بالا کن',
  'دستور کارهای باز چیه؟',
  'درخواست‌های تعمیر رو نشون بده',
  'کدوم سرویس‌ها سررسیدشون گذشته؟',
  'لیست تجهیزات رو بگو',
  'گزارش اعتباربخشی رو نشون بده',
  'راهنما',
];

const WELCOME: ChatMessage = {
  role: 'assistant',
  text: 'سلام! من دستیار چتی نگهدارم. رابط قبلی برنامه سر جایش است؛ اینجا با تایپ یا میکروفون و یک جمله فارسی کارت را انجام می‌دهم: حکم کار، ساخت دستگاه و کاربر، تخصیص، تبدیل یا رد درخواست و ویرایش رکورد. اقدام مهم اول پیش‌نمایش می‌شود و تا «تایید کن» نگویی اجرا نمی‌شود؛ در ابهام می‌پرسم و حدس نمی‌زنم. حذف و رمز عبور از چت انجام نمی‌شود. متن صدا اول در کادر نوشته می‌شود تا اصلاحش کنی و بعد ارسال بزنی.',
};

export default function AssistantConversation({
  navigation,
  onAction,
}: {
  navigation: AssistantNavigation;
  onAction?: () => void;
}) {
  const [messages, setMessages] = useState<ChatMessage[]>([WELCOME]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const listRef = useRef<HTMLDivElement>(null);
  const voice = useVoiceInput(setInput);
  const offlineVoice = useOfflineVoiceInput(setInput);
  const [voiceMode, setVoiceMode] = useState<VoiceMode>(
    () => savedVoiceMode() ?? 'browser',
  );
  const [offlineStatus, setOfflineStatus] = useState<VoiceStatus | null>(
    null,
  );

  const voiceBusy =
    voice.listening || offlineVoice.recording || offlineVoice.transcribing;
  const voiceError =
    voiceMode === 'offline' ? offlineVoice.error : voice.error;

  useEffect(() => {
    const el = listRef.current;
    if (el) el.scrollTop = el.scrollHeight;
  }, [messages, sending]);

  // وضعیت مدل آفلاین را می‌پرسیم؛ اگر آماده بود و کاربر انتخابی ذخیره
  // نکرده بود، پیش‌فرض همان آفلاین محلی می‌شود (بدون اینترنت).
  useEffect(() => {
    let cancelled = false;
    getVoiceStatus()
      .then((status) => {
        if (cancelled) return;
        setOfflineStatus(status);
        if (status.available && !savedVoiceMode()) {
          setVoiceMode('offline');
        }
      })
      .catch(() => {
        if (!cancelled) {
          setOfflineStatus({
            available: false,
            model: '',
            reason: 'سرویس تبدیل صدای آفلاین (ai-service) در دسترس نیست',
          });
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  function chooseVoiceMode(mode: VoiceMode) {
    voice.stop();
    offlineVoice.cancel();
    setVoiceMode(mode);
    try {
      localStorage.setItem(VOICE_MODE_KEY, mode);
    } catch {
      // ذخیره‌سازی در دسترس نیست؛ انتخاب فقط برای همین نشست می‌ماند.
    }
  }

  function toggleVoice() {
    if (voiceMode === 'offline') {
      if (offlineVoice.recording) offlineVoice.stop();
      else offlineVoice.start(input);
    } else if (voice.listening) {
      voice.stop();
    } else {
      voice.start(input);
    }
  }

  async function send(text: string) {
    const message = text.trim();
    if (!message || sending) return;
    voice.stop();
    offlineVoice.cancel();
    setMessages((prev) => [...prev, { role: 'user', text: message }]);
    setInput('');
    setSending(true);
    try {
      const res = await sendAssistantMessage(message);
      setMessages((prev) => [
        ...prev,
        { role: 'assistant', text: res.reply, actions: res.actions },
      ]);
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          text:
            err instanceof Error
              ? `مشکلی پیش اومد: ${err.message}`
              : 'مشکلی پیش اومد؛ دوباره تلاش کن.',
        },
      ]);
    } finally {
      setSending(false);
    }
  }

  function runAction(action: AssistantChatAction) {
    if (action.type === 'confirm') {
      void send('تایید کن');
      return;
    }
    if (action.type === 'cancel') {
      void send('لغو کن');
      return;
    }
    onAction?.();
    if (action.type === 'work-order' && action.workOrderId) {
      navigation.onOpenWorkOrder(action.workOrderId);
    } else if (action.type === 'work-order') {
      navigation.onOpenWorkOrders();
    } else if (action.type === 'repair-request') {
      navigation.onOpenRepairRequests();
    } else if (action.type === 'equipment' && action.equipmentId) {
      navigation.onOpenEquipment(action.equipmentId);
    } else if (action.type === 'equipment-list') {
      navigation.onOpenEquipmentList();
    } else if (action.type === 'report') {
      navigation.onOpenReports();
    } else if (action.type === 'prediction') {
      navigation.onOpenPrediction?.();
    } else if (action.type === 'users') {
      navigation.onOpenUsers?.();
    }
  }

  return (
    <>
      <div className="assistant-messages" ref={listRef}>
        {messages.map((m, i) => (
          <div key={i} className={`assistant-msg assistant-msg-${m.role}`}>
            {m.role === 'assistant' && (
              <span className="assistant-msg-avatar">
                <Icon name="chat" />
              </span>
            )}
            <div className="assistant-bubble">
              <p>{m.text}</p>
              {m.actions && m.actions.length > 0 && (
                <div className="assistant-actions">
                  {m.actions.map((a, j) => (
                    <button
                      key={j}
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => runAction(a)}
                    >
                      {a.label}
                    </button>
                  ))}
                </div>
              )}
            </div>
          </div>
        ))}
        {sending && (
          <div className="assistant-msg assistant-msg-assistant">
            <span className="assistant-msg-avatar">
              <Icon name="chat" />
            </span>
            <div className="assistant-bubble assistant-typing">
              <span />
              <span />
              <span />
            </div>
          </div>
        )}
      </div>

      <div className="assistant-suggestions">
        {SUGGESTIONS.map((s) => (
          <button
            key={s}
            type="button"
            className="assistant-chip"
            disabled={sending || voiceBusy}
            onClick={() => void send(s)}
          >
            {s}
          </button>
        ))}
      </div>

      <div className="assistant-voice-mode" aria-label="حالت فرمان صوتی">
        <span>فرمان صوتی:</span>
        <div className="assistant-voice-mode-switch">
          <button
            type="button"
            className={voiceMode === 'offline' ? 'active' : ''}
            aria-pressed={voiceMode === 'offline'}
            disabled={voiceBusy}
            onClick={() => chooseVoiceMode('offline')}
          >
            آفلاین محلی
          </button>
          <button
            type="button"
            className={voiceMode === 'browser' ? 'active' : ''}
            aria-pressed={voiceMode === 'browser'}
            disabled={voiceBusy}
            onClick={() => chooseVoiceMode('browser')}
          >
            مرورگر
          </button>
        </div>
        {voiceMode === 'offline' && offlineStatus && !offlineStatus.available && (
          <span className="assistant-voice-mode-note">
            {offlineStatus.reason}؛ فعلاً از حالت مرورگر یا تایپ استفاده کن.
          </span>
        )}
      </div>

      {(voice.listening || offlineVoice.recording) && (
        <div className="assistant-voice-status" role="status">
          <span className="assistant-voice-dot" />
          {offlineVoice.recording
            ? 'در حال ضبط… فرمان را بگو و دوباره دکمه میکروفون را بزن تا متن شود.'
            : 'در حال گوش دادن… صحبت کن؛ متن در کادر نوشته می‌شود و قبل از ارسال می‌توانی اصلاحش کنی.'}
        </div>
      )}
      {offlineVoice.transcribing && (
        <div className="assistant-voice-status" role="status">
          <span className="assistant-voice-dot" />
          در حال تبدیل صدا به متن روی همین سرور…
        </div>
      )}
      {voiceError && (
        <div className="assistant-voice-error" role="alert">
          {voiceError}
        </div>
      )}

      <div className="assistant-input-row">
        <button
          type="button"
          className={`assistant-mic${voiceBusy ? ' listening' : ''}`}
          aria-label={
            voice.listening || offlineVoice.recording
              ? 'توقف فرمان صوتی'
              : 'فرمان صوتی'
          }
          aria-pressed={voice.listening || offlineVoice.recording}
          title={
            voiceMode === 'offline'
              ? 'فرمان صوتی آفلاین؛ بگو، متن را بررسی و ارسال کن'
              : 'فرمان صوتی مرورگر؛ بگو، متن را بررسی و ارسال کن'
          }
          disabled={sending || offlineVoice.transcribing}
          onClick={toggleVoice}
        >
          <Icon name="mic" />
        </button>
        <input
          className="input assistant-input"
          type="text"
          value={input}
          disabled={sending}
          placeholder="بنویس یا با میکروفون بگو… مثلاً: برای ونتیلاتور ICU حکم کار بزن"
          onChange={(e) => {
            // ویرایش دستی یعنی کاربر متن صدا را اصلاح می‌کند؛ ضبط تمام شود.
            if (voice.listening) voice.stop();
            if (offlineVoice.recording) offlineVoice.cancel();
            setInput(e.target.value);
          }}
          onKeyDown={(e) => {
            if (e.key === 'Enter') void send(input);
          }}
        />
        <button
          type="button"
          className="assistant-send"
          aria-label="ارسال"
          disabled={sending || input.trim() === ''}
          onClick={() => void send(input)}
        >
          <Icon name="send" />
        </button>
      </div>
    </>
  );
}
