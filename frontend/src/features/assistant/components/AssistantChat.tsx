// چت شناور دستیار — در همه صفحه‌ها هست، به‌جز صفحه اختصاصی «دستیار چتی»
// که خودش تمام‌صفحه است و چت شناور آنجا تکراری می‌شود.
import { useState } from 'react';
import AssistantConversation, {
  type AssistantNavigation,
} from '@/features/assistant/components/AssistantConversation.tsx';
import Icon from '@/shared/components/icons.tsx';

export default function AssistantChat({
  navigation,
}: {
  navigation: AssistantNavigation;
}) {
  const [open, setOpen] = useState(false);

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
          <AssistantConversation
            navigation={navigation}
            onAction={() => setOpen(false)}
          />
        </section>
      )}
    </>
  );
}
