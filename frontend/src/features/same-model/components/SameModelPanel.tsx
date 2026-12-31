import { useEffect, useState } from 'react';
import { getEquipmentSameModelGroup } from '@/features/same-model/api.ts';
import type { EquipmentSameModelGroup, SameModelGroupKey } from '@/features/same-model/types.ts';
import { formatMoney, showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { equipmentStatusTone, pmDueStateTone } from '@/shared/lib/status.ts';

/**
 * پنل دستگاه‌های هم‌مدل در پرونده دستگاه (گام ۱۳): هم‌مدل‌های این
 * دستگاه با بخش و وضعیت PM و خرابی، و لینک به صفحه اقدام گروهی
 * همان گروه.
 */
export default function SameModelPanel({
  equipmentId,
  onOpenSameModel,
  onOpenEquipment,
}: {
  equipmentId: number;
  onOpenSameModel?: (key: SameModelGroupKey) => void;
  onOpenEquipment?: (id: number) => void;
}) {
  const [data, setData] = useState<EquipmentSameModelGroup | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    getEquipmentSameModelGroup(equipmentId)
      .then((result) => {
        if (alive) setData(result);
      })
      .catch((err: unknown) => {
        if (alive) {
          setError(
            err instanceof Error
              ? err.message
              : 'دریافت دستگاه‌های هم‌مدل ممکن نشد.',
          );
        }
      });
    return () => {
      alive = false;
    };
  }, [equipmentId]);

  if (error) return <p className="empty-note">{error}</p>;
  if (!data) return <p className="loading">در حال دریافت هم‌مدل‌ها…</p>;
  if (!data.hasGroup || !data.summary) {
    return (
      <p className="empty-note">
        دستگاه هم‌مدل دیگری (سازنده و مدل و دسته یکسان) در سامانه نیست.
      </p>
    );
  }

  const summary = data.summary;
  return (
    <div className="samemodel-panel">
      <p>
        این دستگاه عضو گروه هم‌مدل{' '}
        <strong>
          {summary.manufacturerName ? `${summary.manufacturerName} ` : ''}
          {summary.model}
        </strong>{' '}
        است: {toFaDigits(summary.equipmentCount)} دستگاه در بخش‌های{' '}
        {summary.locationNames.join('، ')}، PM معوق{' '}
        {toFaDigits(summary.pmOverdue)}، خرابی ۹۰ روز اخیر{' '}
        {toFaDigits(summary.recentFailures90d)} و هزینه قطعات گروه{' '}
        {formatMoney(summary.partsCostTotal)}.
      </p>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>کد</th>
              <th>دستگاه هم‌مدل</th>
              <th>بخش</th>
              <th>وضعیت</th>
              <th>وضعیت PM</th>
              <th>سررسید PM</th>
              <th>خرابی ۱۲ ماه</th>
            </tr>
          </thead>
          <tbody>
            {data.peers.map((peer) => (
              <tr key={peer.equipmentId}>
                <td>
                  {onOpenEquipment ? (
                    <button
                      type="button"
                      className="back-link"
                      onClick={() => onOpenEquipment(peer.equipmentId)}
                    >
                      {peer.code}
                    </button>
                  ) : (
                    peer.code
                  )}
                </td>
                <td>{peer.name}</td>
                <td>{peer.locationName ?? '—'}</td>
                <td>
                  <StatusBadge
                    tone={equipmentStatusTone(peer.status)}
                    label={peer.statusLabel}
                  />
                </td>
                <td>
                  <StatusBadge
                    tone={pmDueStateTone(peer.pmState)}
                    label={peer.pmStateLabel}
                  />
                </td>
                <td>
                  {peer.pmNextDueDate
                    ? showJalaliDate(peer.pmNextDueDate)
                    : '—'}
                </td>
                <td>{toFaDigits(peer.failures12m)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {onOpenSameModel && (
        <button
          type="button"
          className="btn btn-outline"
          onClick={() =>
            onOpenSameModel({
              manufacturerId: summary.manufacturerId ?? null,
              model: summary.model,
              categoryId: summary.categoryId ?? null,
            })
          }
        >
          اقدام گروهی روی این گروه هم‌مدل
        </button>
      )}
    </div>
  );
}
