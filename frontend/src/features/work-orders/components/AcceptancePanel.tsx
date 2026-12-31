import { useState } from 'react';
import type { FormEvent } from 'react';
import { decideWorkOrderAcceptance } from '@/features/work-orders/api.ts';
import { showJalaliDateTime } from '@/shared/lib/format.ts';
import type { AuthUser } from '@/features/admin/types.ts';
import type { WorkOrder } from '@/features/work-orders/types.ts';
import SignaturePad from '@/shared/components/SignaturePad.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { acceptanceTone } from '@/shared/lib/status.ts';

/**
 * تأیید تحویل و امضای دیجیتال بخش درخواست‌کننده (گام ۶):
 * وقتی دستور کار انجام شده و در انتظار تأیید بخش است، درخواست‌کننده
 * (یا سرپرست نت/مدیر سیستم) با امضای دستی تأیید می‌کند و دستور کار
 * بسته می‌شود، یا با دلیل رد می‌کند و کار برای اصلاح برمی‌گردد.
 * تکنسین انجام‌دهنده کار خودش را تأیید نمی‌کند (سرور هم جلویش را می‌گیرد).
 * سابقه همه تأیید/ردها با نام، تاریخ شمسی و تصویر امضا همین‌جا دیده می‌شود.
 */
export default function AcceptancePanel({
  order,
  currentUser,
  onDecided,
}: {
  order: WorkOrder;
  currentUser: AuthUser;
  onDecided: (updated: WorkOrder) => void;
}) {
  const [decision, setDecision] = useState<'APPROVED' | 'REJECTED'>('APPROVED');
  const [signerName, setSignerName] = useState(currentUser.fullName);
  const [reason, setReason] = useState('');
  const [signature, setSignature] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const acceptances = order.acceptances ?? [];
  const isAdmin = currentUser.roleName === 'مدیر سیستم';
  const isSupervisor = currentUser.roleName === 'سرپرست نت';
  const isRequesterRole = currentUser.roleName === 'درخواست‌کننده';
  const isAssignee = order.assignedToId === currentUser.id;
  const isOwnRequest =
    order.requesterId == null || order.requesterId === currentUser.id;
  const canDecide =
    order.status === 'DONE' &&
    (!isAssignee || isAdmin) &&
    (isAdmin || isSupervisor || (isRequesterRole && isOwnRequest));

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    if (!signerName.trim()) {
      setFormError('نام تأییدکننده را وارد کنید.');
      return;
    }
    if (decision === 'APPROVED' && !signature) {
      setFormError('امضای دستی تأییدکننده الزامی است؛ روی کادر امضا با انگشت یا ماوس امضا کنید.');
      return;
    }
    if (decision === 'REJECTED' && !reason.trim()) {
      setFormError('دلیل رد تحویل را بنویسید تا تکنسین بداند چه چیزی را اصلاح کند.');
      return;
    }
    setSaving(true);
    try {
      const updated = await decideWorkOrderAcceptance(order.id, {
        decision,
        signerName: signerName.trim(),
        reason: reason.trim() || undefined,
        signatureImage: signature ?? undefined,
      });
      onDecided(updated);
    } catch (err) {
      setFormError(
        err instanceof Error ? err.message : 'خطایی در ثبت تأیید/رد تحویل رخ داد.',
      );
    } finally {
      setSaving(false);
    }
  }

  if (order.status !== 'DONE' && acceptances.length === 0) {
    return null;
  }

  return (
    <section className="detail-section">
      <h2>تأیید تحویل بخش درخواست‌کننده</h2>

      {order.status === 'DONE' && (
        <p className="modal-note">
          این دستور کار انجام شده و در انتظار تأیید تحویل بخش است.
          {order.requesterName
            ? ` درخواست‌کننده: ${order.requesterName}.`
            : ''}
          {isAssignee && !isAdmin
            ? ' شما انجام‌دهنده این کار هستید و نمی‌توانید کار خودتان را تأیید کنید؛ بخش درخواست‌کننده یا سرپرست نت باید تحویل را تأیید کند.'
            : !canDecide
              ? ' تأیید تحویل با درخواست‌کننده همین دستور کار، سرپرست نت یا مدیر سیستم است.'
              : ''}
        </p>
      )}
      {order.status === 'RETURNED' && (
        <p className="modal-note">
          تحویل این دستور کار رد شده و برای اصلاح برگشته است؛ بعد از اصلاح و
          ثبت دوباره نتیجه، دوباره برای تأیید بخش می‌رود.
        </p>
      )}

      {canDecide && (
        <form onSubmit={handleSubmit} className="form form-grid">
          <fieldset className="field form-span acceptance-decision">
            <legend>تصمیم بخش</legend>
            <label className="acceptance-option">
              <input
                type="radio"
                name="acceptance-decision"
                checked={decision === 'APPROVED'}
                onChange={() => setDecision('APPROVED')}
              />
              تأیید تحویل و بستن دستور کار
            </label>
            <label className="acceptance-option">
              <input
                type="radio"
                name="acceptance-decision"
                checked={decision === 'REJECTED'}
                onChange={() => setDecision('REJECTED')}
              />
              رد تحویل و برگشت برای اصلاح
            </label>
          </fieldset>
          <label className="field">
            <span>نام تأییدکننده</span>
            <input
              type="text"
              value={signerName}
              onChange={(e) => setSignerName(e.target.value)}
              required
            />
          </label>
          <label className="field">
            <span>
              {decision === 'REJECTED'
                ? 'دلیل رد تحویل (الزامی)'
                : 'توضیح تحویل (اختیاری)'}
            </span>
            <textarea
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              rows={3}
              placeholder={
                decision === 'REJECTED'
                  ? 'چه چیزی هنوز درست نشده است؟'
                  : 'مثلاً دستگاه تحویل گرفته شد و سالم است'
              }
            />
          </label>
          <div className="field form-span">
            <span>
              امضای دستی{decision === 'APPROVED' ? ' (الزامی)' : ' (اختیاری)'}
            </span>
            <SignaturePad onChange={setSignature} />
          </div>
          {formError && <p className="form-error form-span">{formError}</p>}
          <div className="form-span">
            <button className="btn" type="submit" disabled={saving}>
              {saving
                ? 'در حال ثبت…'
                : decision === 'APPROVED'
                  ? 'ثبت تأیید تحویل و بستن دستور کار'
                  : 'ثبت رد تحویل و برگشت برای اصلاح'}
            </button>
          </div>
        </form>
      )}

      {acceptances.length > 0 && (
        <>
          <h3>سابقه تأیید/رد تحویل</h3>
          <ul className="acceptance-history">
            {acceptances.map((a) => (
              <li key={a.id} className="acceptance-item">
                <div className="acceptance-item-head">
                  <StatusBadge
                    tone={acceptanceTone(a.decision)}
                    label={
                      a.decision === 'APPROVED'
                        ? 'تأیید تحویل'
                        : 'رد تحویل — برگشت برای اصلاح'
                    }
                  />
                  <span>
                    {a.signerName} · {showJalaliDateTime(a.decidedAt)}
                  </span>
                </div>
                {a.reason && <p className="acceptance-reason">{a.reason}</p>}
                {a.signatureImage && (
                  <img
                    className="acceptance-signature"
                    src={a.signatureImage}
                    alt={`امضای ${a.signerName}`}
                  />
                )}
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
