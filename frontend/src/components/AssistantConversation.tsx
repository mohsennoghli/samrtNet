// گفت‌وگوی چتی دستیار — مشترک بین چت شناور و صفحه اختصاصی «دستیار چتی».
// کاربر با یک جمله فارسی کار را انجام می‌دهد و نتیجه، دکمه «مشاهده» دارد.
import { useEffect, useRef, useState } from 'react';
import { sendAssistantMessage } from '../api.ts';
import type { AssistantChatAction } from '../types.ts';
import Icon from './icons.tsx';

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
}

const SUGGESTIONS = [
  'برای ونتیلاتور ICU حکم کار بزن',
  'برای مانیتور درخواست تعمیر ثبت کن',
  'دستور کارهای باز چیه؟',
  'درخواست‌های تعمیر رو نشون بده',
  'کدوم سرویس‌ها سررسیدشون گذشته؟',
  'سرویس‌های نزدیک رو نشون بده',
  'لیست تجهیزات رو بگو',
  'گزارش اعتباربخشی رو نشون بده',
];

const WELCOME: ChatMessage = {
  role: 'assistant',
  text: 'سلام! من دستیار چتی نگهدارم. رابط قبلی برنامه سر جایش است؛ اینجا فقط با یک جمله فارسی کارت را انجام می‌دهم. مثلاً بگو «برای ونتیلاتور ICU حکم کار بزن»، «دستور کار WO-0006 رو شروع کن» یا «درخواست‌های تعمیر رو نشون بده».',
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

  useEffect(() => {
    const el = listRef.current;
    if (el) el.scrollTop = el.scrollHeight;
  }, [messages, sending]);

  async function send(text: string) {
    const message = text.trim();
    if (!message || sending) return;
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
            disabled={sending}
            onClick={() => void send(s)}
          >
            {s}
          </button>
        ))}
      </div>

      <div className="assistant-input-row">
        <input
          className="input assistant-input"
          type="text"
          value={input}
          disabled={sending}
          placeholder="بنویس… مثلاً: برای ونتیلاتور ICU حکم کار بزن"
          onChange={(e) => setInput(e.target.value)}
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
