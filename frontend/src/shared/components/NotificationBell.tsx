import { useCallback, useEffect, useRef, useState } from 'react';
import { listMyNotifications, markNotificationRead } from '@/shared/api/notifications.ts';
import { showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import type { UserNotification } from '@/shared/types/notifications.ts';
import Icon from '@/shared/components/icons.tsx';

/**
 * زنگوله اعلان‌های داخل برنامه (گام ۶): «در انتظار تأیید بخش» برای
 * درخواست‌کننده/سرپرست و «تحویل تأیید شد/برگشت برای اصلاح» برای تکنسین.
 * با کلیک روی اعلان، خوانده می‌شود و دستور کارش باز می‌شود.
 */
export default function NotificationBell({
  onOpenWorkOrder,
  onOpenRecall,
  onOpenContract,
  onOpenLoaner,
  onOpenMissing,
  onOpenSameModel,
  onOpenInventory,
  onOpenEquipment,
}: {
  onOpenWorkOrder: (id: number) => void;
  onOpenRecall?: (id: number) => void;
  onOpenContract?: (id: number) => void;
  onOpenLoaner?: (id: number) => void;
  onOpenMissing?: (id: number) => void;
  onOpenSameModel?: (id: number) => void;
  onOpenInventory?: (id: number) => void;
  onOpenEquipment?: (id: number) => void;
}) {
  const [items, setItems] = useState<UserNotification[]>([]);
  const [unread, setUnread] = useState(0);
  const [open, setOpen] = useState(false);
  const rootRef = useRef<HTMLDivElement | null>(null);

  const load = useCallback(() => {
    listMyNotifications()
      .then((data) => {
        setItems(data.items);
        setUnread(data.unreadCount);
      })
      .catch(() => {
        // اعلان نیاید، بقیه برنامه نباید خراب شود.
      });
  }, []);

  useEffect(() => {
    load();
    const timer = window.setInterval(load, 60000);
    return () => window.clearInterval(timer);
  }, [load]);

  useEffect(() => {
    if (!open) return;
    function onClickOutside(event: MouseEvent) {
      if (rootRef.current && !rootRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    }
    document.addEventListener('mousedown', onClickOutside);
    return () => document.removeEventListener('mousedown', onClickOutside);
  }, [open]);

  async function handleClick(item: UserNotification) {
    if (!item.read) {
      try {
        await markNotificationRead(item.id);
      } catch {
        // خوانده‌نشدن اعلان جلوی باز شدن دستور کار را نمی‌گیرد.
      }
      setItems((prev) =>
        prev.map((n) => (n.id === item.id ? { ...n, read: true } : n)),
      );
      setUnread((prev) => Math.max(0, prev - 1));
    }
    setOpen(false);
    if (item.partId && onOpenInventory) {
      onOpenInventory(item.partId);
    } else if (item.groupActionId && onOpenSameModel) {
      onOpenSameModel(item.groupActionId);
    } else if (item.missingCaseId && onOpenMissing) {
      onOpenMissing(item.missingCaseId);
    } else if (item.loanerAssignmentId && onOpenLoaner) {
      onOpenLoaner(item.loanerAssignmentId);
    } else if (item.serviceContractId && onOpenContract) {
      onOpenContract(item.serviceContractId);
    } else if (item.equipmentId && onOpenEquipment) {
      onOpenEquipment(item.equipmentId);
    } else if (item.recallId && onOpenRecall) {
      onOpenRecall(item.recallId);
    } else if (item.workOrderId) {
      onOpenWorkOrder(item.workOrderId);
    }
  }

  return (
    <div className="notification-bell" ref={rootRef}>
      <button
        type="button"
        className="logout-btn notification-bell-btn"
        aria-label={`اعلان‌ها${unread > 0 ? ` (${toFaDigits(unread)} خوانده‌نشده)` : ''}`}
        onClick={() => {
          setOpen((v) => !v);
          if (!open) load();
        }}
      >
        <Icon name="bell" />
        {unread > 0 && (
          <span className="notification-badge">{toFaDigits(unread)}</span>
        )}
      </button>
      {open && (
        <div className="notification-dropdown" role="menu">
          <p className="notification-dropdown-title">اعلان‌ها</p>
          {items.length === 0 ? (
            <p className="empty-note">اعلانی ندارید.</p>
          ) : (
            <ul className="notification-list">
              {items.map((item) => (
                <li key={item.id}>
                  <button
                    type="button"
                    className={`notification-item${item.read ? '' : ' unread'}`}
                    onClick={() => void handleClick(item)}
                  >
                    <span className="notification-item-title">{item.title}</span>
                    {item.message && (
                      <span className="notification-item-message">
                        {item.message}
                      </span>
                    )}
                    <span className="notification-item-date">
                      {showJalaliDateTime(item.createdAt)}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
