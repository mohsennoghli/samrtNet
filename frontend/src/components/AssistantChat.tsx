// چت دستیار هوشمند فاز ۲ — دکمه شناور + پنل گفتگو.
// ظاهر جذاب و راحتی کار اولویت کاربر است: دستورهای آماده با یک ضربه
// ارسال می‌شوند و نتیجه هر کار، دکمه «مشاهده» دارد.
import { useEffect, useRef, useState } from 'react';
import { sendAssistantMessage } from '../api.ts';
import type { AssistantChatAction } from '../types.ts';
import Icon from './icons.tsx';

interface ChatMessage {
  role: 'user' | 'assistant';
  text: string;
  actions?: AssistantChatAction[];
}

const SUGGESTIONS = [
  'برای ونتیلاتور ICU دستور کار بزن',
  'گزارش اعتباربخشی رو نشون بده',
  'دستور کارهای باز چیه؟',
  'کدوم سرویس‌ها سررسیدشون گذشته؟',
];

const WELCOME: ChatMessage = {
  role: 'assistant',
  text: 'سلام! من دستیار هوشمند نگهدارم. با یک جمله کارت رو انجام می‌دم؛ مثلاً بگو «برای فلان دستگاه دستور کار بزن» یا «گزارش اعتباربخشی رو نشون بده».',
};

export default function AssistantChat({
  onOpenWorkOrder,
  onOpenWorkOrders,
  onOpenEquipment,
  onOpenReports,
}: {
  onOpenWorkOrder: (id: number) => void;
  onOpenWorkOrders: () => void;
  onOpenEquipment: (id: number) => void;
  onOpenReports: () => void;
}) {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState<ChatMessage[]>([WELCOME]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const listRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const el = listRef.current;
    if (el) el.scrollTop = el.scrollHeight;
  }, [messages, sending, open]);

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
    setOpen(false);
    if (action.type === 'work-order' && action.workOrderId) {
      onOpenWorkOrder(action.workOrderId);
    } else if (action.type === 'work-order') {
      onOpenWorkOrders();
    } else if (action.type === 'equipment' && action.equipmentId) {
      onOpenEquipment(action.equipmentId);
    } else if (action.type === 'report') {
      onOpenReports();
    }
  }

  return (
    <>
      <button
        type="button"
        className="assistant-fab"
        aria-label="دستیار هوشمند"
        title="دستیار هوشمند"
        onClick={() => setOpen((v) => !v)}
      >
        <Icon name={open ? 'x' : 'chat'} />
      </button>

      {open && (
        <section className="assistant-panel" aria-label="چت دستیار هوشمند">
          <header className="assistant-header">
            <div className="assistant-avatar">
              <Icon name="chat" />
            </div>
            <div className="assistant-title">
              <strong>دستیار هوشمند</strong>
              <span>با یک جمله، کار رو انجام بده</span>
            </div>
            <button
              type="button"
              className="assistant-close"
              aria-label="بستن چت"
              onClick={() => setOpen(false)}
            >
              <Icon name="x" />
            </button>
          </header>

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
              placeholder="بنویس… مثلاً: برای ونتیلاتور ICU دستور کار بزن"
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
        </section>
      )}
    </>
  );
}
