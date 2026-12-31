import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import {
  adjustPartStock,
  changePartOrderStatus,
  createPart,
  createPartOrder,
  downloadInventoryReportExcel,
  getInventoryOptions,
  getInventoryReport,
  getPartDetail,
  listPartOrders,
  listParts,
  purchasePartIn,
  receivePartOrder,
  sendPartLowStockAlert,
  updatePart,
  updatePartOrder,
} from '@/features/inventory/api.ts';
import type {
  InventoryOptions,
  InventoryReport,
  PartDetail,
  PartOrder,
  PartSummary,
} from '@/features/inventory/types.ts';
import { NOTIFICATION_LOG_STATUS_LABELS } from '@/features/admin/labels.ts';
import { PART_ORDER_STATUS_LABELS } from '@/features/inventory/labels.ts';
import {
  formatMoney,
  formatMoneyShort,
  showJalaliDate,
  showJalaliDateTime,
  toFaDigits,
} from '@/shared/lib/format.ts';
import { errorText } from '@/shared/lib/errors.ts';
import FormWizard, { MoreDetails } from '@/shared/components/FormWizard.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { notificationTone, partOrderTone, stockStateTone } from '@/shared/lib/status.ts';

interface InventoryPageProps {
  canManage: boolean;
  focusPartId?: number | null;
  onOpenEquipment: (id: number) => void;
  onOpenWorkOrder?: (id: number) => void;
}


function num(value: string): number | null {
  if (!value.trim()) return null;
  const parsed = Number(value.replace(/[,\s]/g, ''));
  return Number.isNaN(parsed) ? null : parsed;
}

function isoDaysAgo(days: number): string {
  const date = new Date();
  date.setDate(date.getDate() - days);
  return date.toISOString().slice(0, 10);
}

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

const STOCK_FILTERS = [
  { value: 'ALL', label: 'همه قطعات' },
  { value: 'LOW_OR_OUT', label: 'زیر حداقل و تمام‌شده' },
  { value: 'LOW', label: 'فقط زیر حداقل' },
  { value: 'OUT', label: 'فقط تمام‌شده' },
  { value: 'OK', label: 'موجودی کافی' },
];

const ORDER_FILTERS = [
  { value: 'ALL', label: 'همه سفارش‌ها' },
  { value: 'OPEN', label: 'سفارش‌های باز' },
  { value: 'REGISTERED', label: 'ثبت‌شده' },
  { value: 'ORDERED', label: 'سفارش‌شده' },
  { value: 'PARTIAL', label: 'تحویل جزئی' },
  { value: 'FULFILLED', label: 'تحویل کامل' },
  { value: 'CANCELLED', label: 'لغو شده' },
];

/**
 * انبار قطعات کامل (گام ۱۴): قطعه با حداقل موجودی و میانگین قیمت،
 * گردش موجودی با سابقه هر حرکت، سفارش خرید و تحویل، هشدار حداقل
 * موجودی و گزارش انبار و هزینه قطعات با خروجی اکسل راست‌چین.
 * مصرف و برگشت قطعه از پنل قطعات مصرفی دستور کار انجام می‌شود.
 */
export default function InventoryPage({
  canManage,
  focusPartId,
  onOpenEquipment,
  onOpenWorkOrder,
}: InventoryPageProps) {
  const [options, setOptions] = useState<InventoryOptions | null>(null);
  const [parts, setParts] = useState<PartSummary[]>([]);
  const [orders, setOrders] = useState<PartOrder[]>([]);
  const [report, setReport] = useState<InventoryReport | null>(null);
  const [detail, setDetail] = useState<PartDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [query, setQuery] = useState('');
  const [category, setCategory] = useState('');
  const [stockFilter, setStockFilter] = useState('ALL');
  const [orderFilter, setOrderFilter] = useState('OPEN');
  const [periodDays, setPeriodDays] = useState(90);

  const selectedIdRef = useRef<number | null>(focusPartId ?? null);

  // فرم قطعه (ثبت تازه یا ویرایش)
  const [partFormOpen, setPartFormOpen] = useState(false);
  const [editingPartId, setEditingPartId] = useState<number | null>(null);
  const [pf, setPf] = useState({
    code: '',
    name: '',
    category: '',
    compatibleManufacturer: '',
    compatibleModel: '',
    unit: 'عدد',
    storageLocation: '',
    purchasePrice: '',
    minStock: '0',
    initialStock: '0',
    supplierName: '',
    warehouseResponsibleId: '',
    description: '',
  });
  const [pfEquipment, setPfEquipment] = useState<Record<number, boolean>>({});
  const [partFormError, setPartFormError] = useState<string | null>(null);

  // فرم‌های گردش روی قطعه انتخاب‌شده
  const [purchaseQty, setPurchaseQty] = useState('');
  const [purchasePrice, setPurchasePrice] = useState('');
  const [purchaseReason, setPurchaseReason] = useState('');
  const [adjustTarget, setAdjustTarget] = useState('');
  const [adjustReason, setAdjustReason] = useState('');

  // فرم سفارش خرید
  const [orderFormOpen, setOrderFormOpen] = useState(false);
  const [editingOrderId, setEditingOrderId] = useState<number | null>(null);
  const [of, setOf] = useState({
    partId: '',
    supplierName: '',
    supplierContact: '',
    qty: '',
    unitPrice: '',
    expectedDate: '',
    note: '',
    status: 'REGISTERED',
  });
  const [receivingOrderId, setReceivingOrderId] = useState<number | null>(
    null,
  );
  const [receiveQty, setReceiveQty] = useState('');
  const [receivePrice, setReceivePrice] = useState('');

  const loadDetail = useCallback(async (partId: number) => {
    const data = await getPartDetail(partId);
    selectedIdRef.current = partId;
    setDetail(data);
    setAdjustTarget(String(data.part.currentStock));
  }, []);

  const load = useCallback(
    async (keepSelection = true) => {
      const from = isoDaysAgo(periodDays - 1);
      const to = todayIso();
      const [opts, partList, orderList, rep] = await Promise.all([
        getInventoryOptions(),
        listParts(),
        listPartOrders(),
        getInventoryReport(from, to),
      ]);
      setOptions(opts);
      setParts(partList);
      setOrders(orderList);
      setReport(rep);
      const wanted =
        keepSelection && selectedIdRef.current != null
          ? selectedIdRef.current
          : (partList.find((p) => p.stockState !== 'OK')?.id ??
            partList[0]?.id ??
            null);
      if (wanted != null && partList.some((p) => p.id === wanted)) {
        await loadDetail(wanted);
      } else {
        setDetail(null);
      }
    },
    [loadDetail, periodDays],
  );

  useEffect(() => {
    setLoading(true);
    load(false)
      .catch((err: unknown) =>
        setError(errorText(err, 'دریافت اطلاعات انبار قطعات ممکن نشد.')),
      )
      .finally(() => setLoading(false));
    // فقط بار اول؛ تغییر دوره گزارش جداگانه بارگذاری می‌شود.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // انتخاب قطعه از جست‌وجوی سراسری/اعلان وقتی همین صفحه باز است:
  // جزئیات همان قطعه بارگذاری شود (نه فقط بار اول صفحه).
  useEffect(() => {
    if (focusPartId == null || loading) return;
    if (selectedIdRef.current === focusPartId && detail?.part.id === focusPartId) {
      return;
    }
    loadDetail(focusPartId).catch((err: unknown) =>
      setError(errorText(err, 'دریافت جزئیات قطعه ممکن نشد.')),
    );
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [focusPartId, loading]);

  useEffect(() => {
    if (loading) return;
    const from = isoDaysAgo(periodDays - 1);
    getInventoryReport(from, todayIso())
      .then(setReport)
      .catch((err: unknown) =>
        setError(errorText(err, 'دریافت گزارش انبار ممکن نشد.')),
      );
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [periodDays]);

  const visibleParts = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return parts.filter((part) => {
      if (category && part.category !== category) return false;
      if (stockFilter === 'LOW' && part.stockState !== 'LOW') return false;
      if (stockFilter === 'OUT' && part.stockState !== 'OUT') return false;
      if (stockFilter === 'LOW_OR_OUT' && part.stockState === 'OK')
        return false;
      if (stockFilter === 'OK' && part.stockState !== 'OK') return false;
      if (!needle) return true;
      return [
        part.code,
        part.name,
        part.category ?? '',
        part.compatibleManufacturer ?? '',
        part.compatibleModel ?? '',
        part.storageLocation ?? '',
        part.supplierName ?? '',
        ...part.equipmentCodes,
      ].some((value) => value.toLowerCase().includes(needle));
    });
  }, [parts, query, category, stockFilter]);

  const lowParts = useMemo(
    () => parts.filter((part) => part.stockState !== 'OK'),
    [parts],
  );

  const visibleOrders = useMemo(
    () =>
      orders.filter((order) => {
        if (orderFilter === 'ALL') return true;
        if (orderFilter === 'OPEN')
          return ['REGISTERED', 'ORDERED', 'PARTIAL'].includes(order.status);
        return order.status === orderFilter;
      }),
    [orders, orderFilter],
  );

  async function run(action: () => Promise<string>) {
    setBusy(true);
    setError(null);
    setSuccess(null);
    try {
      const message = await action();
      await load(true);
      setSuccess(message);
    } catch (err) {
      setError(errorText(err, 'انجام عملیات ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  function openNewPart() {
    setEditingPartId(null);
    setPf({
      code: '',
      name: '',
      category: '',
      compatibleManufacturer: '',
      compatibleModel: '',
      unit: 'عدد',
      storageLocation: '',
      purchasePrice: '',
      minStock: '0',
      initialStock: '0',
      supplierName: '',
      warehouseResponsibleId: '',
      description: '',
    });
    setPfEquipment({});
    setPartFormError(null);
    setPartFormOpen(true);
  }

  function openEditPart() {
    if (!detail) return;
    const part = detail.part;
    setEditingPartId(part.id);
    setPf({
      code: part.code,
      name: part.name,
      category: part.category ?? '',
      compatibleManufacturer: part.compatibleManufacturer ?? '',
      compatibleModel: part.compatibleModel ?? '',
      unit: part.unit,
      storageLocation: part.storageLocation ?? '',
      purchasePrice:
        part.purchasePrice != null ? String(part.purchasePrice) : '',
      minStock: String(part.minStock),
      initialStock: '0',
      supplierName: part.supplierName ?? '',
      warehouseResponsibleId:
        part.warehouseResponsibleId != null
          ? String(part.warehouseResponsibleId)
          : '',
      description: part.description ?? '',
    });
    setPfEquipment(
      Object.fromEntries(
        detail.equipment.map((link) => [link.equipmentId, true]),
      ),
    );
    setPartFormError(null);
    setPartFormOpen(true);
  }

  function validatePartStep(step: number): string | null {
    if (step === 0 && !pf.name.trim()) return 'نام قطعه را وارد کنید.';
    if (step === 1) {
      const fields: [string, string][] = [
        ['حداقل موجودی', pf.minStock],
        ['موجودی آغازین', pf.initialStock],
        ['قیمت خرید', pf.purchasePrice],
      ];
      for (const [label, value] of fields) {
        if (value.trim() && (num(value) == null || (num(value) ?? 0) < 0))
          return `${label} باید عددی صفر یا بیشتر باشد.`;
      }
    }
    return null;
  }

  async function submitPart() {
    const data = {
      code: pf.code.trim() || undefined,
      name: pf.name.trim(),
      category: pf.category.trim() || undefined,
      compatibleManufacturer: pf.compatibleManufacturer.trim() || undefined,
      compatibleModel: pf.compatibleModel.trim() || undefined,
      unit: pf.unit.trim() || 'عدد',
      storageLocation: pf.storageLocation.trim() || undefined,
      purchasePrice: num(pf.purchasePrice),
      minStock: num(pf.minStock) ?? 0,
      initialStock: num(pf.initialStock) ?? 0,
      supplierName: pf.supplierName.trim() || undefined,
      warehouseResponsibleId: pf.warehouseResponsibleId
        ? Number(pf.warehouseResponsibleId)
        : null,
      description: pf.description.trim() || undefined,
      equipmentIds: Object.entries(pfEquipment)
        .filter(([, checked]) => checked)
        .map(([id]) => Number(id)),
    };
    setBusy(true);
    setPartFormError(null);
    setError(null);
    setSuccess(null);
    try {
      let message: string;
      if (editingPartId != null) {
        const saved = await updatePart(editingPartId, data);
        selectedIdRef.current = saved.part.id;
        message = `قطعه «${saved.part.name}» (${saved.part.code}) ویرایش شد.`;
      } else {
        const saved = await createPart(data);
        selectedIdRef.current = saved.part.id;
        message = `قطعه «${saved.part.name}» با کد ${saved.part.code} ثبت شد.`;
      }
      setPartFormOpen(false);
      await load(true);
      setSuccess(message);
    } catch (err) {
      // خطای سرور کنار همان فرم مرحله‌ای دیده شود، نه فقط بالای صفحه
      setPartFormError(errorText(err, 'ذخیره قطعه ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  function openNewOrder(part?: PartSummary) {
    setEditingOrderId(null);
    setOf({
      partId: part ? String(part.id) : detail ? String(detail.part.id) : '',
      supplierName: part?.supplierName ?? detail?.part.supplierName ?? '',
      supplierContact: '',
      qty: part
        ? String(Math.max(part.minStock - part.currentStock, 1))
        : '',
      unitPrice:
        part?.purchasePrice != null ? String(part.purchasePrice) : '',
      expectedDate: '',
      note: '',
      status: 'REGISTERED',
    });
    setOrderFormOpen(true);
  }

  function openEditOrder(order: PartOrder) {
    setEditingOrderId(order.id);
    setOf({
      partId: String(order.partId),
      supplierName: order.supplierName,
      supplierContact: order.supplierContact ?? '',
      qty: String(order.orderedQty),
      unitPrice: order.unitPrice != null ? String(order.unitPrice) : '',
      expectedDate: order.expectedDate ?? '',
      note: order.note ?? '',
      status: order.status,
    });
    setOrderFormOpen(true);
  }

  async function submitOrder(event: FormEvent) {
    event.preventDefault();
    const data = {
      partId: Number(of.partId),
      supplierName: of.supplierName.trim(),
      supplierContact: of.supplierContact.trim() || undefined,
      qty: num(of.qty) ?? 0,
      unitPrice: num(of.unitPrice),
      expectedDate: of.expectedDate || null,
      note: of.note.trim() || undefined,
      status: of.status,
    };
    await run(async () => {
      if (editingOrderId != null) {
        const saved = await updatePartOrder(editingOrderId, data);
        setOrderFormOpen(false);
        return `سفارش ${saved.orderNo} ویرایش شد.`;
      }
      const saved = await createPartOrder(data);
      setOrderFormOpen(false);
      return `سفارش خرید ${saved.orderNo} برای «${saved.partName}» ثبت شد.`;
    });
  }

  if (loading) return <p className="loading">در حال دریافت انبار قطعات…</p>;

  return (
    <div className="inventory-page">
      <div className="page-head">
        <div>
          <h1 className="page-title">انبار قطعات</h1>
          <p className="page-subtitle">
            قطعات یدکی با حداقل موجودی و میانگین قیمت، گردش موجودی، سفارش
            خرید و تحویل، هشدار اتمام و هزینه قطعات هر دستگاه و بخش.
          </p>
        </div>
        <div className="page-head-actions">
          {canManage && (
            <button type="button" className="btn" onClick={openNewPart}>
              ثبت قطعه تازه
            </button>
          )}
          {canManage && (
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => openNewOrder()}
            >
              سفارش خرید قطعه
            </button>
          )}
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              void run(async () => {
                await downloadInventoryReportExcel(
                  isoDaysAgo(periodDays - 1),
                  todayIso(),
                );
                return 'گزارش اکسل انبار قطعات دانلود شد.';
              })
            }
          >
            دانلود گزارش اکسل
          </button>
        </div>
      </div>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
          <button className="btn" onClick={() => setError(null)}>
            بستن
          </button>
        </div>
      )}
      {success && <p className="form-success">{success}</p>}

      {report && (
        <div className="stats-strip">
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.partCount)}</span>
            <span className="stat-label">قطعه در انبار</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {formatMoneyShort(report.stockValue)}
            </span>
            <span className="stat-label">ارزش موجودی انبار</span>
          </div>
          <div
            className={`stat-card${report.lowCount > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">{toFaDigits(report.lowCount)}</span>
            <span className="stat-label">
              زیر حداقل موجودی ({toFaDigits(report.outCount)} تمام‌شده)
            </span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.openOrderCount)}
            </span>
            <span className="stat-label">
              سفارش باز ({toFaDigits(report.openOrderQty)} در راه)
            </span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {formatMoneyShort(report.periodNetCost)}
            </span>
            <span className="stat-label">
              هزینه خالص قطعات {toFaDigits(periodDays)} روز اخیر
            </span>
          </div>
        </div>
      )}

      {lowParts.length > 0 && (
        <section className="detail-section inventory-low">
          <h2>قطعات زیر حداقل موجودی و تمام‌شده</h2>
          <p className="form-note">
            هشدار این قطعات به مسئول انبار و سرپرست نت می‌رود (اعلان داخل
            برنامه و ایمیل/پیامک از مسیر یادآوری) و اجرای روزانه یادآوری
            هم پیگیری‌شان می‌کند.
          </p>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>قطعه</th>
                  <th>موجودی / حداقل</th>
                  <th>وضعیت</th>
                  <th>محل انبار</th>
                  <th>مسئول انبار</th>
                  <th>سفارش باز</th>
                  <th>اقدام</th>
                </tr>
              </thead>
              <tbody>
                {lowParts.map((part) => (
                  <tr key={part.id}>
                    <td>
                      <button
                        type="button"
                        className="link-button"
                        onClick={() =>
                          void loadDetail(part.id).catch((err: unknown) =>
                            setError(errorText(err, 'دریافت قطعه ممکن نشد.')),
                          )
                        }
                      >
                        {part.name} ({part.code})
                      </button>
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
                    <td>{part.warehouseResponsibleName ?? '—'}</td>
                    <td>
                      {part.openOrderQty > 0
                        ? `${toFaDigits(part.openOrderQty)} ${part.unit} در راه`
                        : 'ندارد'}
                    </td>
                    <td>
                      {canManage && (
                        <>
                          <button
                            type="button"
                            className="btn btn-outline btn-small"
                            disabled={busy}
                            onClick={() =>
                              void run(async () => {
                                const result =
                                  await sendPartLowStockAlert(part.id);
                                return result.message;
                              })
                            }
                          >
                            ارسال هشدار
                          </button>{' '}
                          <button
                            type="button"
                            className="btn btn-small"
                            onClick={() => openNewOrder(part)}
                          >
                            سفارش خرید
                          </button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {partFormOpen && canManage && (
        <section className="detail-section form-section">
          <h2>{editingPartId != null ? 'ویرایش قطعه' : 'ثبت قطعه تازه'}</h2>
          <FormWizard
            ariaLabel={editingPartId != null ? 'فرم ویرایش قطعه' : 'فرم ثبت قطعه تازه'}
            error={partFormError}
            saving={busy}
            savingLabel="در حال ذخیره…"
            submitLabel={editingPartId != null ? 'ذخیره ویرایش قطعه' : 'ثبت قطعه'}
            onCancel={() => setPartFormOpen(false)}
            validateStep={validatePartStep}
            onSubmit={submitPart}
            summary={[
              { label: 'نام قطعه', value: pf.name },
              {
                label: 'کد قطعه',
                value: pf.code.trim() || 'کد خودکار ساخته می‌شود',
              },
              { label: 'دسته قطعه', value: pf.category },
              { label: 'واحد', value: pf.unit },
              { label: 'سازنده سازگار', value: pf.compatibleManufacturer },
              { label: 'مدل سازگار', value: pf.compatibleModel },
              { label: 'محل انبار', value: pf.storageLocation },
              {
                label: 'حداقل موجودی',
                value: pf.minStock ? `${toFaDigits(pf.minStock)} ${pf.unit}` : '',
              },
              ...(editingPartId == null
                ? [
                    {
                      label: 'موجودی آغازین',
                      value: pf.initialStock
                        ? `${toFaDigits(pf.initialStock)} ${pf.unit}`
                        : '',
                    },
                  ]
                : []),
              {
                label: 'قیمت خرید هر واحد',
                value: pf.purchasePrice
                  ? formatMoney(num(pf.purchasePrice))
                  : '',
              },
              { label: 'تأمین‌کننده پیش‌فرض', value: pf.supplierName },
              {
                label: 'مسئول انبار',
                value:
                  (options?.users ?? []).find(
                    (u) => String(u.id) === pf.warehouseResponsibleId,
                  )?.fullName ?? '',
              },
              {
                label: 'دستگاه‌های مرتبط',
                value: (options?.equipment ?? [])
                  .filter((e) => pfEquipment[e.id])
                  .map((e) => `${e.code} — ${e.name}`)
                  .join('، '),
              },
              { label: 'توضیحات', value: pf.description },
            ]}
            steps={[
              {
                title: 'مشخصات قطعه',
                hint: 'فقط نام قطعه الزامی است؛ کد و سازگاری در «جزئیات بیشتر» است.',
                content: (
                  <>
                    <label className="field">
                      <span>نام قطعه *</span>
                      <input
                        value={pf.name}
                        onChange={(e) => setPf({ ...pf, name: e.target.value })}
                      />
                    </label>
                    <label className="field">
                      <span>دسته قطعه</span>
                      <input
                        value={pf.category}
                        onChange={(e) => setPf({ ...pf, category: e.target.value })}
                        list="part-categories"
                      />
                      <datalist id="part-categories">
                        {(options?.categories ?? []).map((item) => (
                          <option key={item} value={item} />
                        ))}
                      </datalist>
                    </label>
                    <label className="field">
                      <span>واحد</span>
                      <input
                        value={pf.unit}
                        onChange={(e) => setPf({ ...pf, unit: e.target.value })}
                        list="part-units"
                      />
                      <datalist id="part-units">
                        {(options?.units ?? []).map((item) => (
                          <option key={item} value={item} />
                        ))}
                      </datalist>
                    </label>
                    <MoreDetails
                      defaultOpen={Boolean(
                        pf.code || pf.compatibleManufacturer || pf.compatibleModel,
                      )}
                    >
                      <label className="field">
                        <span>کد قطعه (خالی = کد خودکار)</span>
                        <input
                          value={pf.code}
                          onChange={(e) => setPf({ ...pf, code: e.target.value })}
                          placeholder="مثلاً PRT-0011"
                          dir="ltr"
                        />
                      </label>
                      <label className="field">
                        <span>سازنده سازگار</span>
                        <input
                          value={pf.compatibleManufacturer}
                          onChange={(e) =>
                            setPf({ ...pf, compatibleManufacturer: e.target.value })
                          }
                          placeholder="مثلاً Philips"
                        />
                      </label>
                      <label className="field">
                        <span>مدل سازگار</span>
                        <input
                          value={pf.compatibleModel}
                          onChange={(e) =>
                            setPf({ ...pf, compatibleModel: e.target.value })
                          }
                          placeholder="مثلاً IntelliVue MX750"
                        />
                      </label>
                    </MoreDetails>
                  </>
                ),
              },
              {
                title: 'موجودی و محل انبار',
                hint: 'محل نگهداری و حداقل موجودی برای هشدار کمبود؛ قیمت و تأمین‌کننده در «جزئیات بیشتر» است.',
                content: (
                  <>
                    <label className="field">
                      <span>محل انبار</span>
                      <input
                        value={pf.storageLocation}
                        onChange={(e) =>
                          setPf({ ...pf, storageLocation: e.target.value })
                        }
                        placeholder="انبار مهندسی پزشکی، قفسه ۳"
                      />
                    </label>
                    <label className="field">
                      <span>حداقل موجودی</span>
                      <input
                        type="number"
                        dir="ltr"
                        min={0}
                        value={pf.minStock}
                        onChange={(e) => setPf({ ...pf, minStock: e.target.value })}
                      />
                    </label>
                    {editingPartId == null && (
                      <label className="field">
                        <span>موجودی آغازین</span>
                        <input
                          type="number"
                          dir="ltr"
                          min={0}
                          value={pf.initialStock}
                          onChange={(e) =>
                            setPf({ ...pf, initialStock: e.target.value })
                          }
                        />
                      </label>
                    )}
                    <MoreDetails
                      defaultOpen={Boolean(
                        pf.purchasePrice || pf.supplierName || pf.warehouseResponsibleId,
                      )}
                    >
                      <label className="field">
                        <span>قیمت خرید هر واحد (تومان)</span>
                        <input
                          type="number"
                          dir="ltr"
                          min={0}
                          value={pf.purchasePrice}
                          onChange={(e) =>
                            setPf({ ...pf, purchasePrice: e.target.value })
                          }
                        />
                      </label>
                      <label className="field">
                        <span>تأمین‌کننده پیش‌فرض</span>
                        <input
                          value={pf.supplierName}
                          onChange={(e) =>
                            setPf({ ...pf, supplierName: e.target.value })
                          }
                        />
                      </label>
                      <label className="field">
                        <span>مسئول انبار</span>
                        <select
                          value={pf.warehouseResponsibleId}
                          onChange={(e) =>
                            setPf({ ...pf, warehouseResponsibleId: e.target.value })
                          }
                        >
                          <option value="">— مشخص نشده —</option>
                          {(options?.users ?? []).map((user) => (
                            <option key={user.id} value={user.id}>
                              {user.fullName}
                              {user.roleName ? ` (${user.roleName})` : ''}
                            </option>
                          ))}
                        </select>
                      </label>
                    </MoreDetails>
                  </>
                ),
              },
              {
                title: 'دستگاه‌های مرتبط',
                hint: 'اختیاری است؛ دستگاه‌هایی را که این قطعه برایشان مصرف می‌شود علامت بزنید.',
                content: (
                  <>
                    <div className="field form-span">
                      <span>دستگاه‌های مرتبط</span>
                      <div className="inventory-equipment-checks">
                        {(options?.equipment ?? []).map((equipment) => (
                          <label key={equipment.id} className="inventory-check">
                            <input
                              type="checkbox"
                              checked={!!pfEquipment[equipment.id]}
                              onChange={(e) =>
                                setPfEquipment({
                                  ...pfEquipment,
                                  [equipment.id]: e.target.checked,
                                })
                              }
                            />
                            {equipment.code} — {equipment.name}
                            {equipment.locationName
                              ? ` (${equipment.locationName})`
                              : ''}
                          </label>
                        ))}
                      </div>
                    </div>
                    <MoreDetails defaultOpen={Boolean(pf.description)}>
                      <label className="field form-span">
                        <span>توضیحات</span>
                        <textarea
                          rows={2}
                          value={pf.description}
                          onChange={(e) =>
                            setPf({ ...pf, description: e.target.value })
                          }
                        />
                      </label>
                    </MoreDetails>
                  </>
                ),
              },
            ]}
          />
        </section>
      )}

      <section className="detail-section">
        <h2>قطعات انبار</h2>
        <div className="loaner-filters">
          <label className="field loaner-search">
            <span>جستجو (نام، کد، مدل سازگار، محل، دستگاه)</span>
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="مثلاً باتری یا PRT-0006"
            />
          </label>
          <label className="field">
            <span>دسته</span>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value)}
            >
              <option value="">همه دسته‌ها</option>
              {(options?.categories ?? []).map((item) => (
                <option key={item} value={item}>
                  {item}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>وضعیت موجودی</span>
            <select
              value={stockFilter}
              onChange={(e) => setStockFilter(e.target.value)}
            >
              {STOCK_FILTERS.map((item) => (
                <option key={item.value} value={item.value}>
                  {item.label}
                </option>
              ))}
            </select>
          </label>
        </div>
        {visibleParts.length === 0 ? (
          <p className="empty-note">قطعه‌ای با این فیلترها پیدا نشد.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>کد</th>
                  <th>نام قطعه</th>
                  <th>دسته / سازگار با</th>
                  <th>محل انبار</th>
                  <th>موجودی / حداقل</th>
                  <th>وضعیت</th>
                  <th>میانگین قیمت</th>
                  <th>ارزش موجودی</th>
                  <th>دستگاه‌های مرتبط</th>
                  <th>سفارش باز</th>
                </tr>
              </thead>
              <tbody>
                {visibleParts.map((part) => (
                  <tr
                    key={part.id}
                    className={
                      detail?.part.id === part.id
                        ? 'inventory-selected'
                        : undefined
                    }
                  >
                    <td dir="ltr">{part.code}</td>
                    <td>
                      <button
                        type="button"
                        className="link-button"
                        onClick={() =>
                          void loadDetail(part.id).catch((err: unknown) =>
                            setError(errorText(err, 'دریافت قطعه ممکن نشد.')),
                          )
                        }
                      >
                        {part.name}
                      </button>
                    </td>
                    <td>
                      {part.category ?? '—'}
                      {part.compatibleManufacturer || part.compatibleModel
                        ? ` · ${[part.compatibleManufacturer, part.compatibleModel].filter(Boolean).join(' ')}`
                        : ''}
                    </td>
                    <td>{part.storageLocation ?? '—'}</td>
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
                    <td>{formatMoney(part.averagePrice)}</td>
                    <td>{formatMoney(part.stockValue)}</td>
                    <td>
                      {part.equipmentCodes.length > 0
                        ? part.equipmentCodes.join('، ')
                        : '—'}
                    </td>
                    <td>
                      {part.openOrderQty > 0
                        ? `${toFaDigits(part.openOrderQty)} ${part.unit}`
                        : '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {detail && (
        <section className="detail-section">
          <h2>
            جزئیات قطعه: {detail.part.name} ({detail.part.code})
          </h2>
          <dl className="spec-grid">
            <div>
              <dt>موجودی فعلی / حداقل</dt>
              <dd>
                {toFaDigits(detail.part.currentStock)} /{' '}
                {toFaDigits(detail.part.minStock)} {detail.part.unit}{' '}
                <StatusBadge
                  tone={stockStateTone(detail.part.stockState)}
                  icon="box"
                  label={detail.part.stockStateLabel}
                />
              </dd>
            </div>
            <div>
              <dt>قیمت خرید / میانگین قیمت</dt>
              <dd>
                {formatMoney(detail.part.purchasePrice)} /{' '}
                {formatMoney(detail.part.averagePrice)}
              </dd>
            </div>
            <div>
              <dt>ارزش موجودی</dt>
              <dd>{formatMoney(detail.part.stockValue)}</dd>
            </div>
            <div>
              <dt>دسته و سازگاری</dt>
              <dd>
                {[detail.part.category, detail.part.compatibleManufacturer, detail.part.compatibleModel]
                  .filter(Boolean)
                  .join(' · ') || '—'}
              </dd>
            </div>
            <div>
              <dt>محل انبار</dt>
              <dd>{detail.part.storageLocation ?? '—'}</dd>
            </div>
            <div>
              <dt>تأمین‌کننده / مسئول انبار</dt>
              <dd>
                {detail.part.supplierName ?? '—'} /{' '}
                {detail.part.warehouseResponsibleName ?? '—'}
              </dd>
            </div>
            <div>
              <dt>دستگاه‌های مرتبط</dt>
              <dd>
                {detail.equipment.length === 0
                  ? '—'
                  : detail.equipment.map((link, index) => (
                      <span key={link.equipmentId}>
                        {index > 0 ? '، ' : ''}
                        <button
                          type="button"
                          className="link-button"
                          onClick={() => onOpenEquipment(link.equipmentId)}
                        >
                          {link.code} {link.name}
                        </button>
                      </span>
                    ))}
              </dd>
            </div>
            <div>
              <dt>توضیحات</dt>
              <dd>{detail.part.description ?? '—'}</dd>
            </div>
          </dl>

          {canManage && (
            <div className="inventory-actions">
              <button
                type="button"
                className="btn btn-outline"
                onClick={openEditPart}
              >
                ویرایش قطعه
              </button>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => openNewOrder(detail.part)}
              >
                سفارش خرید این قطعه
              </button>
              {detail.part.stockState !== 'OK' && (
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={() =>
                    void run(async () => {
                      const result = await sendPartLowStockAlert(
                        detail.part.id,
                      );
                      return result.message;
                    })
                  }
                >
                  ارسال هشدار حداقل موجودی
                </button>
              )}
            </div>
          )}

          {canManage && (
            <div className="form-grid inventory-movement-forms">
              <form
                className="form"
                onSubmit={(event) => {
                  event.preventDefault();
                  void run(async () => {
                    const saved = await purchasePartIn(detail.part.id, {
                      qty: num(purchaseQty) ?? 0,
                      unitPrice: num(purchasePrice),
                      reason: purchaseReason.trim() || undefined,
                    });
                    setPurchaseQty('');
                    setPurchasePrice('');
                    setPurchaseReason('');
                    return `ورود خرید «${saved.part.name}» ثبت شد؛ موجودی ${toFaDigits(saved.part.currentStock)} ${saved.part.unit} و میانگین قیمت ${formatMoney(saved.part.averagePrice)} شد.`;
                  });
                }}
              >
                <h3>ورود خرید مستقیم</h3>
                <label className="field">
                  <span>تعداد ورود ({detail.part.unit}) *</span>
                  <input
                    type="number"
                    dir="ltr"
                    min={1}
                    required
                    value={purchaseQty}
                    onChange={(e) => setPurchaseQty(e.target.value)}
                  />
                </label>
                <label className="field">
                  <span>قیمت خرید هر واحد (تومان)</span>
                  <input
                    type="number"
                    dir="ltr"
                    min={0}
                    value={purchasePrice}
                    onChange={(e) => setPurchasePrice(e.target.value)}
                    placeholder={
                      detail.part.purchasePrice != null
                        ? String(detail.part.purchasePrice)
                        : ''
                    }
                  />
                </label>
                <label className="field">
                  <span>توضیح ورود</span>
                  <input
                    value={purchaseReason}
                    onChange={(e) => setPurchaseReason(e.target.value)}
                    placeholder="مثلاً خرید از تأمین‌کننده با فاکتور ۱۲۳"
                  />
                </label>
                <button className="btn" type="submit" disabled={busy}>
                  ثبت ورود خرید
                </button>
              </form>

              <form
                className="form"
                onSubmit={(event) => {
                  event.preventDefault();
                  void run(async () => {
                    const saved = await adjustPartStock(detail.part.id, {
                      targetStock: num(adjustTarget) ?? -1,
                      reason: adjustReason.trim(),
                    });
                    setAdjustReason('');
                    return `تعدیل موجودی «${saved.part.name}» ثبت شد؛ موجودی ${toFaDigits(saved.part.currentStock)} ${saved.part.unit} شد.`;
                  });
                }}
              >
                <h3>تعدیل موجودی (انبارگردانی)</h3>
                <label className="field">
                  <span>موجودی شمارش‌شده ({detail.part.unit}) *</span>
                  <input
                    type="number"
                    dir="ltr"
                    min={0}
                    required
                    value={adjustTarget}
                    onChange={(e) => setAdjustTarget(e.target.value)}
                  />
                </label>
                <label className="field">
                  <span>دلیل تعدیل *</span>
                  <input
                    required
                    value={adjustReason}
                    onChange={(e) => setAdjustReason(e.target.value)}
                    placeholder="مثلاً کسری انبارگردانی یا قطعه آسیب‌دیده"
                  />
                </label>
                <button className="btn btn-outline" type="submit" disabled={busy}>
                  ثبت تعدیل موجودی
                </button>
              </form>
            </div>
          )}

          <h3>گردش موجودی (سابقه هر حرکت)</h3>
          {detail.movements.length === 0 ? (
            <p className="empty-note">هنوز حرکتی برای این قطعه ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>تاریخ</th>
                    <th>نوع حرکت</th>
                    <th>تعداد</th>
                    <th>موجودی پس از حرکت</th>
                    <th>قیمت واحد</th>
                    <th>دلیل / مرجع</th>
                    <th>ثبت‌کننده</th>
                  </tr>
                </thead>
                <tbody>
                  {detail.movements.map((movement) => (
                    <tr key={movement.id}>
                      <td>{showJalaliDateTime(movement.createdAt)}</td>
                      <td>{movement.typeLabel}</td>
                      <td>
                        {movement.qty > 0 ? '+' : ''}
                        {toFaDigits(movement.qty)} {detail.part.unit}
                      </td>
                      <td>
                        {movement.balanceAfter != null
                          ? `${toFaDigits(movement.balanceAfter)} ${detail.part.unit}`
                          : '—'}
                      </td>
                      <td>{formatMoney(movement.unitPrice)}</td>
                      <td>
                        {movement.reason ?? '—'}
                        {movement.workOrderNo && movement.workOrderId
                          ? onOpenWorkOrder ? (
                              <>
                                {' '}
                                <button
                                  type="button"
                                  className="link-button"
                                  onClick={() =>
                                    onOpenWorkOrder(movement.workOrderId!)
                                  }
                                >
                                  {movement.workOrderNo}
                                </button>
                              </>
                            ) : (
                              ` (${movement.workOrderNo})`
                            )
                          : ''}
                        {movement.orderNo ? ` (${movement.orderNo})` : ''}
                      </td>
                      <td>{movement.createdByName ?? '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <h3>مصرف روی دستور کارها</h3>
          {detail.consumptions.length === 0 ? (
            <p className="empty-note">
              این قطعه هنوز روی دستور کاری مصرف نشده است.
            </p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>دستور کار</th>
                    <th>دستگاه / بخش</th>
                    <th>گرفته‌شده / برگشتی / خالص</th>
                    <th>هزینه خالص</th>
                    <th>تاریخ</th>
                  </tr>
                </thead>
                <tbody>
                  {detail.consumptions.map((item) => (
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
                        {item.equipmentCode} {item.equipmentName}
                        {item.locationName ? ` (${item.locationName})` : ''}
                      </td>
                      <td>
                        {toFaDigits(item.qty)} / {toFaDigits(item.returnedQty)}{' '}
                        / {toFaDigits(item.netQty)} {item.unit}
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

          {detail.noticeLogs.length > 0 && (
            <>
              <h3>لاگ هشدار حداقل موجودی (ایمیل/پیامک)</h3>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>تاریخ</th>
                      <th>گیرنده</th>
                      <th>کانال</th>
                      <th>وضعیت</th>
                      <th>پیام</th>
                    </tr>
                  </thead>
                  <tbody>
                    {detail.noticeLogs.map((log) => (
                      <tr key={log.id}>
                        <td>{showJalaliDateTime(log.createdAt)}</td>
                        <td>
                          {log.recipientName ?? '—'}
                          {log.destination ? ` (${log.destination})` : ''}
                        </td>
                        <td>{log.channel === 'SMS' ? 'پیامک' : 'ایمیل'}</td>
                        <td>
                          <StatusBadge
                            tone={notificationTone(log.status)}
                            label={
                              NOTIFICATION_LOG_STATUS_LABELS[log.status] ??
                              log.status
                            }
                          />
                        </td>
                        <td>{log.message ?? '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </section>
      )}

      {orderFormOpen && canManage && (
        <section className="detail-section form-section">
          <h2>
            {editingOrderId != null
              ? 'ویرایش سفارش خرید قطعه'
              : 'سفارش خرید قطعه'}
          </h2>
          <form onSubmit={submitOrder} className="form form-grid">
            <label className="field">
              <span>قطعه *</span>
              <select
                required
                value={of.partId}
                onChange={(e) => {
                  const part = parts.find(
                    (item) => item.id === Number(e.target.value),
                  );
                  setOf({
                    ...of,
                    partId: e.target.value,
                    supplierName: part?.supplierName ?? of.supplierName,
                    unitPrice:
                      part?.purchasePrice != null
                        ? String(part.purchasePrice)
                        : of.unitPrice,
                  });
                }}
              >
                <option value="">— انتخاب قطعه —</option>
                {parts.map((part) => (
                  <option key={part.id} value={part.id}>
                    {part.code} — {part.name} (موجودی{' '}
                    {toFaDigits(part.currentStock)} {part.unit})
                  </option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>تأمین‌کننده *</span>
              <input
                required
                value={of.supplierName}
                onChange={(e) =>
                  setOf({ ...of, supplierName: e.target.value })
                }
              />
            </label>
            <label className="field">
              <span>تماس تأمین‌کننده</span>
              <input
                value={of.supplierContact}
                onChange={(e) =>
                  setOf({ ...of, supplierContact: e.target.value })
                }
              />
            </label>
            <label className="field">
              <span>تعداد سفارش *</span>
              <input
                type="number"
                dir="ltr"
                min={1}
                required
                value={of.qty}
                onChange={(e) => setOf({ ...of, qty: e.target.value })}
              />
            </label>
            <label className="field">
              <span>قیمت واحد (تومان)</span>
              <input
                type="number"
                dir="ltr"
                min={0}
                value={of.unitPrice}
                onChange={(e) => setOf({ ...of, unitPrice: e.target.value })}
              />
            </label>
            <label className="field">
              <span>
                تاریخ مورد انتظار تحویل
                {of.expectedDate
                  ? ` (${showJalaliDate(of.expectedDate)})`
                  : ''}
              </span>
              <input
                type="date"
                dir="ltr"
                value={of.expectedDate}
                onChange={(e) =>
                  setOf({ ...of, expectedDate: e.target.value })
                }
              />
            </label>
            {editingOrderId == null && (
              <label className="field">
                <span>وضعیت آغازین</span>
                <select
                  value={of.status}
                  onChange={(e) => setOf({ ...of, status: e.target.value })}
                >
                  <option value="REGISTERED">ثبت‌شده</option>
                  <option value="ORDERED">سفارش‌شده به تأمین‌کننده</option>
                </select>
              </label>
            )}
            <label className="field">
              <span>توضیح سفارش</span>
              <input
                value={of.note}
                onChange={(e) => setOf({ ...of, note: e.target.value })}
              />
            </label>
            <div className="form-span">
              <button className="btn" type="submit" disabled={busy}>
                {editingOrderId != null ? 'ذخیره سفارش' : 'ثبت سفارش خرید'}
              </button>{' '}
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setOrderFormOpen(false)}
              >
                انصراف
              </button>
            </div>
          </form>
        </section>
      )}

      <section className="detail-section">
        <h2>سفارش‌های خرید قطعه</h2>
        <div className="chip-row">
          {ORDER_FILTERS.map((item) => (
            <button
              key={item.value}
              type="button"
              className={`chip${orderFilter === item.value ? ' active' : ''}`}
              onClick={() => setOrderFilter(item.value)}
            >
              {item.label}
            </button>
          ))}
        </div>
        {visibleOrders.length === 0 ? (
          <p className="empty-note">سفارشی با این وضعیت نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>شماره سفارش</th>
                  <th>قطعه</th>
                  <th>تأمین‌کننده</th>
                  <th>سفارش / تحویل / باقی‌مانده</th>
                  <th>قیمت واحد / مبلغ کل</th>
                  <th>تاریخ مورد انتظار</th>
                  <th>وضعیت</th>
                  <th>اقدام</th>
                </tr>
              </thead>
              <tbody>
                {visibleOrders.map((order) => (
                  <tr key={order.id}>
                    <td dir="ltr">{order.orderNo}</td>
                    <td>
                      <button
                        type="button"
                        className="link-button"
                        onClick={() =>
                          void loadDetail(order.partId).catch(
                            (err: unknown) =>
                              setError(
                                errorText(err, 'دریافت قطعه ممکن نشد.'),
                              ),
                          )
                        }
                      >
                        {order.partName} ({order.partCode})
                      </button>
                    </td>
                    <td>
                      {order.supplierName}
                      {order.supplierContact
                        ? ` (${order.supplierContact})`
                        : ''}
                    </td>
                    <td>
                      {toFaDigits(order.orderedQty)} /{' '}
                      {toFaDigits(order.receivedQty)} /{' '}
                      {toFaDigits(order.remainingQty)} {order.unit}
                    </td>
                    <td>
                      {formatMoney(order.unitPrice)} /{' '}
                      {formatMoney(order.totalAmount)}
                    </td>
                    <td>
                      {order.expectedDate
                        ? showJalaliDate(order.expectedDate)
                        : '—'}
                      {order.overdue && (
                        <>
                          {' '}
                          <StatusBadge tone="danger" label="معوق" />
                        </>
                      )}
                    </td>
                    <td>
                      <StatusBadge
                        tone={partOrderTone(order.status)}
                        icon="box"
                        label={order.statusLabel}
                      />
                      {order.note ? (
                        <div className="field-hint">{order.note}</div>
                      ) : null}
                    </td>
                    <td>
                      {canManage &&
                        ['REGISTERED', 'ORDERED', 'PARTIAL'].includes(
                          order.status,
                        ) && (
                          <div className="inventory-order-actions">
                            <button
                              type="button"
                              className="btn btn-small"
                              disabled={busy}
                              onClick={() => {
                                setReceivingOrderId(order.id);
                                setReceiveQty(String(order.remainingQty));
                                setReceivePrice(
                                  order.unitPrice != null
                                    ? String(order.unitPrice)
                                    : '',
                                );
                              }}
                            >
                              تحویل گرفتن
                            </button>
                            {order.status === 'REGISTERED' && (
                              <button
                                type="button"
                                className="btn btn-outline btn-small"
                                disabled={busy}
                                onClick={() =>
                                  void run(async () => {
                                    const saved =
                                      await changePartOrderStatus(
                                        order.id,
                                        'ORDERED',
                                      );
                                    return `سفارش ${saved.orderNo} به تأمین‌کننده سفارش داده شد.`;
                                  })
                                }
                              >
                                سفارش به تأمین‌کننده
                              </button>
                            )}
                            <button
                              type="button"
                              className="btn btn-outline btn-small"
                              disabled={busy}
                              onClick={() => openEditOrder(order)}
                            >
                              ویرایش
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline btn-small"
                              disabled={busy}
                              onClick={() =>
                                void run(async () => {
                                  const saved = await changePartOrderStatus(
                                    order.id,
                                    'CANCELLED',
                                  );
                                  return `سفارش ${saved.orderNo} لغو شد.`;
                                })
                              }
                            >
                              لغو سفارش
                            </button>
                          </div>
                        )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {receivingOrderId != null && canManage && (
          <form
            className="form form-grid inventory-receive"
            onSubmit={(event) => {
              event.preventDefault();
              const orderId = receivingOrderId;
              void run(async () => {
                const saved = await receivePartOrder(orderId, {
                  qty: num(receiveQty) ?? 0,
                  unitPrice: num(receivePrice),
                });
                setReceivingOrderId(null);
                selectedIdRef.current = saved.partId;
                return `تحویل سفارش ${saved.orderNo} ثبت شد؛ وضعیت «${saved.statusLabel}» و موجودی انبار زیاد شد.`;
              });
            }}
          >
            <h3 className="form-span">
              تحویل گرفتن سفارش{' '}
              {orders.find((order) => order.id === receivingOrderId)
                ?.orderNo ?? ''}
            </h3>
            <label className="field">
              <span>تعداد تحویل *</span>
              <input
                type="number"
                dir="ltr"
                min={1}
                required
                value={receiveQty}
                onChange={(e) => setReceiveQty(e.target.value)}
              />
            </label>
            <label className="field">
              <span>قیمت واحد تحویل (تومان)</span>
              <input
                type="number"
                dir="ltr"
                min={0}
                value={receivePrice}
                onChange={(e) => setReceivePrice(e.target.value)}
              />
            </label>
            <div className="form-span">
              <button className="btn" type="submit" disabled={busy}>
                ثبت تحویل و افزایش موجودی
              </button>{' '}
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setReceivingOrderId(null)}
              >
                انصراف
              </button>
            </div>
          </form>
        )}
      </section>

      {report && (
        <section className="detail-section">
          <h2>گزارش انبار و هزینه قطعات</h2>
          <div className="loaner-filters">
            <label className="field">
              <span>دوره گزارش</span>
              <select
                value={periodDays}
                onChange={(e) => setPeriodDays(Number(e.target.value))}
              >
                <option value={30}>۳۰ روز اخیر</option>
                <option value={90}>۹۰ روز اخیر</option>
                <option value={180}>۱۸۰ روز اخیر</option>
                <option value={365}>یک سال اخیر</option>
              </select>
            </label>
            <p className="form-note">
              از {showJalaliDate(report.from)} تا {showJalaliDate(report.to)}
              {' · '}مصرف خالص دوره {toFaDigits(report.periodNetQty)} (
              {toFaDigits(report.periodConsumedQty)} مصرف و{' '}
              {toFaDigits(report.periodReturnedQty)} برگشت) با هزینه{' '}
              {formatMoney(report.periodNetCost)} و خرید دوره{' '}
              {formatMoney(report.periodPurchaseAmount)}.
            </p>
          </div>

          <h3>قطعات پرمصرف دوره</h3>
          {report.topConsumed.length === 0 ? (
            <p className="empty-note">در این دوره مصرفی ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>قطعه</th>
                    <th>مصرف / برگشت / خالص</th>
                    <th>هزینه خالص</th>
                  </tr>
                </thead>
                <tbody>
                  {report.topConsumed.map((item) => (
                    <tr key={item.partId}>
                      <td>
                        {item.partName} ({item.partCode})
                      </td>
                      <td>
                        {toFaDigits(item.consumedQty)} /{' '}
                        {toFaDigits(item.returnedQty)} /{' '}
                        {toFaDigits(item.netQty)} {item.unit}
                      </td>
                      <td>{formatMoney(item.netCost)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <h3>هزینه قطعات هر دستگاه در دوره</h3>
          {report.costByEquipment.length === 0 ? (
            <p className="empty-note">در این دوره هزینه قطعه‌ای ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>دستگاه</th>
                    <th>بخش</th>
                    <th>تعداد مصرف</th>
                    <th>مصرف خالص</th>
                    <th>هزینه قطعات</th>
                  </tr>
                </thead>
                <tbody>
                  {report.costByEquipment.map((item) => (
                    <tr key={item.equipmentId}>
                      <td>
                        <button
                          type="button"
                          className="link-button"
                          onClick={() => onOpenEquipment(item.equipmentId)}
                        >
                          {item.equipmentCode} {item.equipmentName}
                        </button>
                      </td>
                      <td>{item.locationName ?? '—'}</td>
                      <td>{toFaDigits(item.consumptionCount)}</td>
                      <td>{toFaDigits(item.netQty)}</td>
                      <td>{formatMoney(item.netCost)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <h3>هزینه قطعات هر بخش در دوره</h3>
          {report.costByLocation.length === 0 ? (
            <p className="empty-note">در این دوره هزینه قطعه‌ای ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>بخش</th>
                    <th>تعداد مصرف</th>
                    <th>مصرف خالص</th>
                    <th>هزینه قطعات</th>
                  </tr>
                </thead>
                <tbody>
                  {report.costByLocation.map((item) => (
                    <tr key={item.locationName}>
                      <td>{item.locationName}</td>
                      <td>{toFaDigits(item.consumptionCount)}</td>
                      <td>{toFaDigits(item.netQty)}</td>
                      <td>{formatMoney(item.netCost)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <h3>ارزش موجودی به تفکیک دسته</h3>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دسته</th>
                  <th>تعداد قطعه</th>
                  <th>ارزش موجودی</th>
                </tr>
              </thead>
              <tbody>
                {report.valueByCategory.map((item) => (
                  <tr key={item.category}>
                    <td>{item.category}</td>
                    <td>{toFaDigits(item.partCount)}</td>
                    <td>{formatMoney(item.stockValue)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="form-note">
            وضعیت‌های سفارش: {Object.values(PART_ORDER_STATUS_LABELS).join('، ')}
            . خروجی اکسل راست‌چین گزارش از دکمه بالای صفحه دانلود می‌شود.
          </p>
        </section>
      )}
    </div>
  );
}
