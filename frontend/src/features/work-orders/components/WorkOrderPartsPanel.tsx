import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import {
  consumePartOnWorkOrder,
  getWorkOrderParts,
  listParts,
  returnWorkOrderPart,
} from '@/features/inventory/api.ts';
import type { PartSummary, WorkOrderParts } from '@/features/inventory/types.ts';
import { formatMoney, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';

/**
 * پنل قطعات مصرفی دستور کار (گام ۱۴): انتخاب قطعه و تعداد، کم شدن
 * موجودی انبار، ثبت هزینه قطعه روی دستور کار و برگشت قطعه
 * مصرف‌نشده. مصرف بیش از موجودی در سرور رد می‌شود و پیام فارسی
 * می‌گیرد.
 */
export default function WorkOrderPartsPanel({
  workOrderId,
  canOperate,
}: {
  workOrderId: number;
  canOperate: boolean;
}) {
  const [data, setData] = useState<WorkOrderParts | null>(null);
  const [parts, setParts] = useState<PartSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [partId, setPartId] = useState('');
  const [qty, setQty] = useState('1');
  const [note, setNote] = useState('');
  const [returnQty, setReturnQty] = useState<Record<number, string>>({});

  const load = useCallback(async () => {
    const [woParts, partList] = await Promise.all([
      getWorkOrderParts(workOrderId),
      listParts(),
    ]);
    setData(woParts);
    setParts(partList);
  }, [workOrderId]);

  useEffect(() => {
    setLoading(true);
    load()
      .catch((err: unknown) =>
        setError(
          err instanceof Error
            ? err.message
            : 'دریافت قطعات مصرفی دستور کار ممکن نشد.',
        ),
      )
      .finally(() => setLoading(false));
  }, [load]);

  const consumable =
    data != null &&
    !['DONE', 'CLOSED'].includes(data.status);
  const selectedPart = parts.find((part) => part.id === Number(partId));

  async function submitConsume(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setSuccess(null);
    try {
      const saved = await consumePartOnWorkOrder(workOrderId, {
        partId: Number(partId),
        qty: Number(qty),
        note: note.trim() || undefined,
      });
      setData(saved);
      setNote('');
      setQty('1');
      await load();
      setSuccess(
        'مصرف قطعه روی دستور کار ثبت و از موجودی انبار کم شد؛ هزینه‌اش روی دستور کار و دستگاه نشست.',
      );
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'ثبت مصرف قطعه ممکن نشد.',
      );
    } finally {
      setBusy(false);
    }
  }

  async function submitReturn(itemId: number) {
    setBusy(true);
    setError(null);
    setSuccess(null);
    try {
      const saved = await returnWorkOrderPart(itemId, {
        qty: Number(returnQty[itemId] ?? '1'),
      });
      setData(saved);
      await load();
      setSuccess('قطعه مصرف‌نشده به انبار برگشت و هزینه خالص دستور کار کم شد.');
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'برگشت قطعه ممکن نشد.',
      );
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <p className="loading">در حال دریافت قطعات مصرفی…</p>;
  if (!data) {
    return (
      <p className="empty-note">
        {error ?? 'قطعات مصرفی دستور کار دریافت نشد.'}
      </p>
    );
  }

  return (
    <div className="inventory-panel">
      {error && <p className="form-error">{error}</p>}
      {success && <p className="form-success">{success}</p>}
      {data.items.length === 0 ? (
        <p className="empty-note">
          هنوز قطعه‌ای روی این دستور کار مصرف نشده است.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>قطعه</th>
                <th>گرفته‌شده / برگشتی / خالص</th>
                <th>قیمت واحد</th>
                <th>هزینه خالص</th>
                <th>ثبت‌کننده و تاریخ</th>
                {canOperate && data.status !== 'CLOSED' && <th>برگشت</th>}
              </tr>
            </thead>
            <tbody>
              {data.items.map((item) => (
                <tr key={item.id}>
                  <td>
                    {item.partName} ({item.partCode})
                    {item.note ? (
                      <div className="field-hint">{item.note}</div>
                    ) : null}
                  </td>
                  <td>
                    {toFaDigits(item.qty)} / {toFaDigits(item.returnedQty)} /{' '}
                    {toFaDigits(item.netQty)} {item.unit}
                  </td>
                  <td>{formatMoney(item.unitPrice)}</td>
                  <td>{formatMoney(item.netCost)}</td>
                  <td>
                    {item.createdByName ?? '—'}
                    {item.createdAt
                      ? ` · ${showJalaliDateTime(item.createdAt)}`
                      : ''}
                  </td>
                  {canOperate && data.status !== 'CLOSED' && (
                    <td>
                      {item.netQty > 0 ? (
                        <span className="inventory-return">
                          <input
                            type="number"
                            dir="ltr"
                            min={1}
                            max={item.netQty}
                            value={returnQty[item.id] ?? '1'}
                            onChange={(e) =>
                              setReturnQty({
                                ...returnQty,
                                [item.id]: e.target.value,
                              })
                            }
                            aria-label={`تعداد برگشت ${item.partName}`}
                          />
                          <button
                            type="button"
                            className="btn btn-outline btn-small"
                            disabled={busy}
                            onClick={() => void submitReturn(item.id)}
                          >
                            برگشت به انبار
                          </button>
                        </span>
                      ) : (
                        'همه برگشته است'
                      )}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="form-note">
        جمع هزینه خالص قطعات این دستور کار: {formatMoney(data.totalCost)}
      </p>

      {canOperate && consumable && (
        <form onSubmit={submitConsume} className="form form-grid">
          <label className="field">
            <span>قطعه مصرفی *</span>
            <select
              required
              value={partId}
              onChange={(e) => setPartId(e.target.value)}
            >
              <option value="">— انتخاب قطعه از انبار —</option>
              {parts.map((part) => (
                <option key={part.id} value={part.id}>
                  {part.code} — {part.name} (موجودی{' '}
                  {toFaDigits(part.currentStock)} {part.unit}
                  {part.stockState !== 'OK'
                    ? `، ${part.stockStateLabel}`
                    : ''}
                  )
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>
              تعداد مصرف{selectedPart ? ` (${selectedPart.unit})` : ''} *
            </span>
            <input
              type="number"
              dir="ltr"
              min={1}
              required
              value={qty}
              onChange={(e) => setQty(e.target.value)}
            />
          </label>
          <label className="field">
            <span>توضیح مصرف</span>
            <input
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="مثلاً تعویض قطعه سوخته"
            />
          </label>
          <div className="form-span">
            <button className="btn" type="submit" disabled={busy || !partId}>
              ثبت مصرف و کم کردن از موجودی
            </button>
            {selectedPart && (
              <span className="field-hint">
                {' '}
                میانگین قیمت {formatMoney(selectedPart.averagePrice)}؛
                هزینه مصرف روی دستور کار و دستگاه {data.equipmentCode} ثبت
                می‌شود.
              </span>
            )}
          </div>
        </form>
      )}
      {canOperate && !consumable && (
        <p className="empty-note">
          دستور کار انجام یا بسته شده است؛ مصرف تازه روی آن ثبت نمی‌شود
          {data.status === 'DONE'
            ? ' ولی برگشت قطعه مصرف‌نشده هنوز ممکن است.'
            : '.'}
        </p>
      )}
    </div>
  );
}
