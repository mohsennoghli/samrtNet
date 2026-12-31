import { useEffect, useState } from 'react';
import { getEquipmentParts } from '@/features/inventory/api.ts';
import type { EquipmentParts } from '@/features/inventory/types.ts';
import { formatMoney, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { stockStateTone } from '@/shared/lib/status.ts';

/**
 * پنل قطعات پرونده دستگاه (گام ۱۴): قطعات مرتبط دستگاه با موجودی و
 * وضعیت حداقل، سابقه مصرف قطعه روی دستور کارهایش و جمع هزینه
 * قطعات دستگاه.
 */
export default function EquipmentPartsPanel({
  equipmentId,
  onOpenInventory,
  onOpenWorkOrder,
}: {
  equipmentId: number;
  onOpenInventory?: (partId: number) => void;
  onOpenWorkOrder?: (id: number) => void;
}) {
  const [data, setData] = useState<EquipmentParts | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getEquipmentParts(equipmentId)
      .then(setData)
      .catch((err: unknown) =>
        setError(
          err instanceof Error
            ? err.message
            : 'دریافت قطعات دستگاه ممکن نشد.',
        ),
      );
  }, [equipmentId]);

  if (error) return <p className="empty-note">{error}</p>;
  if (!data) return <p className="loading">در حال دریافت قطعات دستگاه…</p>;

  return (
    <div className="inventory-panel">
      <p className="form-note">
        جمع هزینه خالص قطعات مصرف‌شده روی این دستگاه:{' '}
        {formatMoney(data.totalCost)}
      </p>
      <h3>قطعات مرتبط دستگاه</h3>
      {data.relatedParts.length === 0 ? (
        <p className="empty-note">
          قطعه مرتبطی برای این دستگاه در انبار ثبت نشده است؛ از صفحه انبار
          قطعات می‌توانید دستگاه‌های مرتبط هر قطعه را مشخص کنید.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>قطعه</th>
                <th>موجودی / حداقل</th>
                <th>وضعیت</th>
                <th>محل انبار</th>
                <th>میانگین قیمت</th>
                <th>سفارش باز</th>
              </tr>
            </thead>
            <tbody>
              {data.relatedParts.map((part) => (
                <tr key={part.id}>
                  <td>
                    {onOpenInventory ? (
                      <button
                        type="button"
                        className="link-button"
                        onClick={() => onOpenInventory(part.id)}
                      >
                        {part.name} ({part.code})
                      </button>
                    ) : (
                      `${part.name} (${part.code})`
                    )}
                  </td>
                  <td>
                    {toFaDigits(part.currentStock)} /{' '}
                    {toFaDigits(part.minStock)} {part.unit}
                  </td>
                  <td>
                    <StatusBadge
                      tone={stockStateTone(part.stockState)}
                      icon="box"
                      label={part.stockStateLabel}
                    />
                  </td>
                  <td>{part.storageLocation ?? '—'}</td>
                  <td>{formatMoney(part.averagePrice)}</td>
                  <td>
                    {part.openOrderQty > 0
                      ? `${toFaDigits(part.openOrderQty)} ${part.unit} در راه`
                      : '—'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h3>سابقه مصرف قطعه روی دستور کارهای دستگاه</h3>
      {data.consumptions.length === 0 ? (
        <p className="empty-note">
          هنوز قطعه‌ای روی دستور کارهای این دستگاه مصرف نشده است.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>دستور کار</th>
                <th>قطعه</th>
                <th>گرفته‌شده / برگشتی / خالص</th>
                <th>هزینه خالص</th>
                <th>تاریخ</th>
              </tr>
            </thead>
            <tbody>
              {data.consumptions.map((item) => (
                <tr key={item.id}>
                  <td>
                    {onOpenWorkOrder ? (
                      <button
                        type="button"
                        className="link-button"
                        onClick={() => onOpenWorkOrder(item.workOrderId)}
                      >
                        {item.workOrderNo}
                      </button>
                    ) : (
                      item.workOrderNo
                    )}
                  </td>
                  <td>
                    {item.partName} ({item.partCode})
                  </td>
                  <td>
                    {toFaDigits(item.qty)} / {toFaDigits(item.returnedQty)} /{' '}
                    {toFaDigits(item.netQty)} {item.unit}
                  </td>
                  <td>{formatMoney(item.netCost)}</td>
                  <td>
                    {item.createdAt
                      ? showJalaliDateTime(item.createdAt)
                      : '—'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
