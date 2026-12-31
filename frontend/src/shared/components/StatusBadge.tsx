// نشان وضعیت مشترک همه صفحه‌ها (ظاهر کاربرپسند ۴).
// رنگ از لحن می‌آید (shared/lib/status.ts) و کنار متن فارسی همیشه
// آیکون همان لحن هست تا معنا فقط با رنگ منتقل نشود:
// قرمز هشدار، زرد ساعت، سبز تیک، آبی چشم (در حال بررسی/انتظار تأیید)،
// خاکستری خط (خنثی/بسته). آیکون خاص حوزه (سپر قرارداد، جابه‌جایی
// جایگزین و…) با prop icon قابل جایگزینی است، رنگ نه.

import type { ReactNode } from 'react';
import Icon, { type IconName } from '@/shared/components/icons.tsx';
import {
  STATUS_TONE_LABELS,
  type StatusTone,
} from '@/shared/lib/status.ts';

const TONE_ICONS: Record<StatusTone, IconName> = {
  danger: 'alert',
  warning: 'clock',
  success: 'check',
  info: 'eye',
  muted: 'minus',
};

interface StatusBadgeProps {
  tone: StatusTone;
  /** متن فارسی وضعیت؛ اگر نباشد از children استفاده می‌شود. */
  label?: ReactNode;
  children?: ReactNode;
  /** آیکون خاص حوزه؛ پیش‌فرض آیکون لحن است. */
  icon?: IconName;
  className?: string;
  title?: string;
}

export default function StatusBadge({
  tone,
  label,
  children,
  icon,
  className,
  title,
}: StatusBadgeProps) {
  return (
    <span
      className={`status-badge tone-${tone}${className ? ` ${className}` : ''}`}
      title={title ?? STATUS_TONE_LABELS[tone]}
    >
      <Icon name={icon ?? TONE_ICONS[tone]} className="status-badge-icon" />
      <span className="status-badge-text">{label ?? children}</span>
    </span>
  );
}

// راهنمای رنگ‌ها برای صفحه راهنما: هر پنج لحن با معنای ثابت‌شان.
export function StatusLegend() {
  const tones: StatusTone[] = ['danger', 'warning', 'success', 'info', 'muted'];
  return (
    <ul className="status-legend">
      {tones.map((tone) => (
        <li key={tone}>
          <StatusBadge tone={tone} label={STATUS_TONE_LABELS[tone]} />
        </li>
      ))}
    </ul>
  );
}
