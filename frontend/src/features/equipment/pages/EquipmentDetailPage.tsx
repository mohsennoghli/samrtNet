import { useEffect, useState } from 'react';
import { getCompleteRecord } from '@/features/equipment/api.ts';
import type { CalibrationResult, Equipment } from '@/features/equipment/types.ts';
import { EQUIPMENT_STATUS_LABELS } from '@/features/equipment/labels.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import {
  acceptanceTone,
  calibrationResultTone,
  equipmentStatusTone,
  priorityTone,
  workOrderStatusTone,
} from '@/shared/lib/status.ts';
import {
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_TYPE_LABELS,
  workOrderStatusLabel,
} from '@/features/work-orders/labels.ts';
import { showJalaliDate, showJalaliDateTime } from '@/shared/lib/format.ts';
import EquipmentForm from '@/features/equipment/components/EquipmentForm.tsx';
import LabelPrintModal from '@/features/equipment/components/LabelPrintModal.tsx';
import { EquipmentBarcode, EquipmentQr } from '@/features/equipment/components/EquipmentQr.tsx';
import { equipmentQrPayload, isLocalOnlyUrl, useQrBaseUrl } from '@/shared/lib/qr.ts';
import AttachmentPanel from '@/shared/components/AttachmentPanel.tsx';
import PmChecklistHistory from '@/features/pm/components/PmChecklistHistory.tsx';
import RiskPanel from '@/features/risk/components/RiskPanel.tsx';
import RecallPanel from '@/features/recall/components/RecallPanel.tsx';
import ContractPanel from '@/features/contracts/components/ContractPanel.tsx';
import LoanerPanel from '@/features/loaner/components/LoanerPanel.tsx';
import MissingPanel from '@/features/missing/components/MissingPanel.tsx';
import SameModelPanel from '@/features/same-model/components/SameModelPanel.tsx';
import EquipmentPartsPanel from '@/features/inventory/components/EquipmentPartsPanel.tsx';
import LifecyclePanel from '@/features/lifecycle/components/LifecyclePanel.tsx';
import PredictionPanel from '@/features/prediction/components/PredictionPanel.tsx';
import type { SameModelGroupKey } from '@/features/same-model/types.ts';

interface EquipmentDetailPageProps {
  equipmentId: number;
  onBack: () => void;
  onOpenRecalls?: () => void;
  onOpenContracts?: () => void;
  onOpenLoaners?: () => void;
  onOpenMissing?: () => void;
  onOpenSameModel?: (key: SameModelGroupKey) => void;
  onOpenInventory?: (partId: number) => void;
  canManageLifecycle?: boolean;
  onOpenWorkOrder?: (id: number) => void;
  onOpenEquipment?: (id: number) => void;
  onNavigate?: (route: string) => void;
}

const CALIBRATION_LABELS: Record<CalibrationResult, string> = {
  GREEN: 'قبول',
  YELLOW: 'مشروط',
  RED: 'رد',
};

// نمایش ساده تاریخ (همان رشته‌ای که سرور می‌فرستد؛ بدون کتابخانه تاریخ)
function showDate(value?: string): string {
  return value ?? '—';
}

function Spec({
  label,
  value,
}: {
  label: string;
  value?: string | number | null;
}) {
  return (
    <>
      <dt>{label}</dt>
      <dd>
        {value === undefined || value === null || value === ''
          ? '—'
          : String(value)}
      </dd>
    </>
  );
}

export default function EquipmentDetailPage({ equipmentId, onBack, onOpenRecalls, onOpenContracts, onOpenLoaners, onOpenMissing, onOpenSameModel, onOpenInventory, canManageLifecycle, onOpenWorkOrder, onOpenEquipment, onNavigate }: EquipmentDetailPageProps) {
  const [equipment, setEquipment] = useState<Equipment | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [editing, setEditing] = useState(false);
  const [success, setSuccess] = useState<string | null>(null);
  const [labelOpen, setLabelOpen] = useState(false);
  const qrBaseUrl = useQrBaseUrl();

  function load() {
    setLoading(true);
    setError(null);
    getCompleteRecord(equipmentId)
      .then(setEquipment)
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت پرونده تجهیز رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, [equipmentId]);

  if (loading) return <p className="loading">در حال دریافت پرونده تجهیز…</p>;

  if (error) {
    return (
      <div className="error-box">
        <p>{error}</p>
        <button className="btn" onClick={load}>
          تلاش دوباره
        </button>
      </div>
    );
  }

  if (!equipment) return <p className="empty-state">تجهیز پیدا نشد.</p>;

  const statusHistory = equipment.statusHistory ?? [];
  const workOrders = equipment.workOrders ?? [];
  const calibrations = equipment.calibrations ?? [];
  const pmPlans = equipment.pmPlans ?? [];

  return (
    <div>
      <button type="button" className="back-link" onClick={onBack}>
        ← بازگشت
      </button>

      <div className="page-head">
        <div>
          <h1 className="page-title">{equipment.name}</h1>
          <p className="page-subtitle">
            کد: {equipment.code} —{' '}
            <StatusBadge
              tone={equipmentStatusTone(equipment.status)}
              label={EQUIPMENT_STATUS_LABELS[equipment.status]}
            />
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => setLabelOpen(true)}
          >
            چاپ برچسب QR
          </button>
          <button
            type="button"
            className="btn"
            onClick={() => {
              setSuccess(null);
              setEditing(true);
            }}
          >
            ویرایش دستگاه
          </button>
        </div>
      </div>

      {success && (
        <p className="form-success" role="status">
          {success}
        </p>
      )}

      <div className="detail-sections">
        {/* مشخصات و هویت تجهیز */}
        <section className="detail-section">
          <h2>مشخصات تجهیز</h2>
          <dl className="spec-grid">
            <Spec label="کد تجهیز" value={equipment.code} />
            <Spec label="نام" value={equipment.name} />
            <Spec label="دسته" value={equipment.categoryName} />
            <Spec label="سازنده" value={equipment.manufacturerName} />
            <Spec label="مدل" value={equipment.model} />
            <Spec label="شماره سریال" value={equipment.serialNo} />
            <Spec label="UDI" value={equipment.udi} />
            <Spec label="محل استقرار" value={equipment.locationName} />
            <Spec label="مسئول دستگاه" value={equipment.responsibleUserName} />
            <Spec
              label="تاریخ خرید"
              value={
                equipment.purchaseDate
                  ? showJalaliDate(equipment.purchaseDate)
                  : undefined
              }
            />
            <Spec
              label="پایان گارانتی"
              value={
                equipment.warrantyEnd
                  ? showJalaliDate(equipment.warrantyEnd)
                  : undefined
              }
            />
          </dl>
        </section>

        {/* QR و بارکد برچسب دستگاه */}
        <section className="detail-section">
          <h2>برچسب QR و بارکد</h2>
          <div className="detail-qr-row">
            <EquipmentQr code={equipment.code} size={140} />
            <div className="detail-qr-info">
              <div className="equipment-label-code" dir="ltr">
                {equipment.code}
              </div>
              <EquipmentBarcode code={equipment.code} height={44} />
              <p className="field-hint">
                اسکن این QR با دوربین موبایل یا صفحه «اسکن QR» پرونده همین دستگاه
                را باز می‌کند.
              </p>
              <p className="detail-qr-link" dir="ltr">
                {equipmentQrPayload(equipment.code, qrBaseUrl)}
              </p>
              {isLocalOnlyUrl(qrBaseUrl) && (
                <p className="form-error">
                  این QR آدرس localhost دارد و روی گوشی باز نمی‌شود. برنامه را
                  با آی‌پی شبکه محلی کامپیوتر باز کنید یا مدیر سیستم «آدرس
                  عمومی برنامه» را در صفحه یادآوری سررسید تنظیم کند، بعد
                  برچسب را دوباره چاپ کنید.
                </p>
              )}
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setLabelOpen(true)}
              >
                چاپ برچسب این دستگاه
              </button>
            </div>
          </div>
        </section>

        {/* کلاس خطر و AEM دستگاه با تجزیه امتیاز و سابقه ارزیابی‌ها (گام ۸) */}
        <section className="detail-section">
          <h2>کلاس خطر و AEM</h2>
          <RiskPanel equipmentId={equipment.id} />
        </section>

        {/* فراخوان‌های دستگاه با هشدار تا بسته شدن فراخوان (گام ۹) */}
        <section className="detail-section">
          <h2>فراخوان (Recall)</h2>
          <RecallPanel equipmentId={equipment.id} onOpenRecalls={onOpenRecalls} />
        </section>

        {/* قرارداد سرویس و گارانتی دستگاه با هزینه و هشدار انقضا (گام ۱۰) */}
        <section className="detail-section">
          <h2>قرارداد سرویس و گارانتی</h2>
          <ContractPanel
            equipmentId={equipment.id}
            onOpenContracts={onOpenContracts}
          />
        </section>

        {/* دستگاه جایگزین و جابه‌جایی بین بخش‌ها با سابقه کامل (گام ۱۱) */}
        <section className="detail-section">
          <h2>دستگاه جایگزین و جابه‌جایی</h2>
          <LoanerPanel equipmentId={equipment.id} onOpenLoaners={onOpenLoaners} />
        </section>

        {/* پیدا نشد، UTL و اسقاط با سابقه کامل (گام ۱۲) */}
        <section className="detail-section">
          <h2>پیدا نشد، UTL و اسقاط</h2>
          <MissingPanel equipmentId={equipment.id} onOpenMissing={onOpenMissing} />
        </section>

        {/* دستگاه‌های هم‌مدل و اقدام گروهی روی گروه (گام ۱۳) */}
        <section className="detail-section">
          <h2>دستگاه‌های هم‌مدل</h2>
          <SameModelPanel
            equipmentId={equipment.id}
            onOpenSameModel={onOpenSameModel}
            onOpenEquipment={onOpenEquipment}
          />
        </section>

        {/* قطعات مرتبط و هزینه قطعات دستگاه (گام ۱۴) */}
        <section className="detail-section">
          <h2>قطعات انبار و هزینه قطعات دستگاه</h2>
          <EquipmentPartsPanel
            equipmentId={equipment.id}
            onOpenInventory={onOpenInventory}
            onOpenWorkOrder={onOpenWorkOrder}
          />
        </section>

        {/* تعمیر یا تعویض: شاخص، پیشنهاد و سابقه تصمیم مدیر (گام ۱۵) */}
        <section className="detail-section">
          <h2>تعمیر یا تعویض و بازسازی</h2>
          <LifecyclePanel
            equipmentId={equipment.id}
            canManage={canManageLifecycle}
          />
        </section>

        {/* پیش‌بینی خرابی: امتیاز خطر، عامل‌ها، پیشنهاد و هشدار (گام ۱۹) */}
        <PredictionPanel equipmentId={equipment.id} onNavigate={onNavigate} />

        {/* عکس و سند دستگاه: آپلود، پیش‌نمایش، دانلود و حذف */}
        <section className="detail-section">
          <h2>عکس و سند دستگاه</h2>
          <AttachmentPanel ownerType="EQUIPMENT" ownerId={equipment.id} />
        </section>

        {/* تاریخچه وضعیت */}
        <section className="detail-section">
          <h2>تاریخچه وضعیت</h2>
          {statusHistory.length === 0 ? (
            <p className="empty-note">تاریخچه‌ای ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>وضعیت</th>
                    <th>تاریخ تغییر</th>
                    <th>توضیح</th>
                  </tr>
                </thead>
                <tbody>
                  {statusHistory.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <StatusBadge
                          tone={equipmentStatusTone(item.status)}
                          label={EQUIPMENT_STATUS_LABELS[item.status]}
                        />
                      </td>
                      <td>{showDate(item.changedAt)}</td>
                      <td>{item.note ?? '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* دستورهای کار */}
        <section className="detail-section">
          <h2>دستورهای کار</h2>
          {workOrders.length === 0 ? (
            <p className="empty-note">دستور کاری ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>شماره</th>
                    <th>نوع</th>
                    <th>اولویت</th>
                    <th>وضعیت</th>
                    <th>مسئول</th>
                    <th>تاریخ باز شدن</th>
                    <th>تاریخ بسته شدن</th>
                  </tr>
                </thead>
                <tbody>
                  {workOrders.map((wo) => (
                    <tr key={wo.id}>
                      <td>{wo.woNo}</td>
                      <td>{WORK_ORDER_TYPE_LABELS[wo.type] ?? wo.type}</td>
                      <td>
                        <StatusBadge
                          tone={priorityTone(wo.priority)}
                          label={`اولویت ${WORK_ORDER_PRIORITY_LABELS[wo.priority] ?? wo.priority}`}
                        />
                      </td>
                      <td>
                        <StatusBadge
                          tone={workOrderStatusTone(wo.status)}
                          label={workOrderStatusLabel(wo)}
                        />
                      </td>
                      <td>{wo.assignedToName ?? '—'}</td>
                      <td>{showDate(wo.openedAt)}</td>
                      <td>{showDate(wo.closedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* سابقه تأیید/رد تحویل دستور کارهای این دستگاه (گام ۶) */}
        <section className="detail-section">
          <h2>سابقه تأیید/رد تحویل</h2>
          {workOrders.every((wo) => (wo.acceptances ?? []).length === 0) ? (
            <p className="empty-note">
              هنوز تأیید یا رد تحویلی برای دستور کارهای این دستگاه ثبت نشده است.
            </p>
          ) : (
            <ul className="acceptance-history">
              {workOrders.flatMap((wo) =>
                (wo.acceptances ?? []).map((a) => (
                  <li key={`${wo.id}-${a.id}`} className="acceptance-item">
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
                        {wo.woNo} · {a.signerName} ·{' '}
                        {showJalaliDateTime(a.decidedAt)}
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
                )),
              )}
            </ul>
          )}
        </section>

        {/* کالیبراسیون */}
        <section className="detail-section">
          <h2>کالیبراسیون</h2>
          {calibrations.length === 0 ? (
            <p className="empty-note">کالیبراسیونی ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>تاریخ انجام</th>
                    <th>نتیجه</th>
                    <th>مقدار اندازه‌گیری‌شده</th>
                    <th>تلرانس</th>
                    <th>کالیبراسیون بعدی</th>
                  </tr>
                </thead>
                <tbody>
                  {calibrations.map((cal) => (
                    <tr key={cal.id}>
                      <td>{showDate(cal.performedAt)}</td>
                      <td>
                        <StatusBadge
                          tone={calibrationResultTone(cal.result)}
                          label={CALIBRATION_LABELS[cal.result]}
                        />
                      </td>
                      <td>{cal.measuredValue ?? '—'}</td>
                      <td>{cal.tolerance ?? '—'}</td>
                      <td>{showDate(cal.nextDueDate)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* برنامه‌های سرویس دوره‌ای */}
        <section className="detail-section">
          <h2>برنامه‌های سرویس دوره‌ای (PM)</h2>
          {pmPlans.length === 0 ? (
            <p className="empty-note">برنامه سرویس دوره‌ای ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>نوع بازه</th>
                    <th>مقدار بازه</th>
                    <th>سرویس بعدی (تاریخ)</th>
                    <th>سرویس بعدی (کارکرد)</th>
                    <th>فعال؟</th>
                  </tr>
                </thead>
                <tbody>
                  {pmPlans.map((plan) => (
                    <tr key={plan.id}>
                      <td>{plan.intervalType}</td>
                      <td>{plan.intervalValue ?? '—'}</td>
                      <td>{showDate(plan.nextDueDate)}</td>
                      <td>{plan.nextDueMeter ?? '—'}</td>
                      <td>{plan.active ? 'بله' : 'خیر'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* سابقه اجرای چک‌لیست PM تصویری با تاریخ شمسی و انجام‌دهنده (گام ۷) */}
        <section className="detail-section">
          <h2>سابقه چک‌لیست PM تصویری</h2>
          <PmChecklistHistory equipmentId={equipment.id} />
        </section>
      </div>

      {labelOpen && (
        <LabelPrintModal equipment={[equipment]} onClose={() => setLabelOpen(false)} />
      )}

      {editing && (
        <EquipmentForm
          equipment={equipment}
          onClose={() => setEditing(false)}
          onSaved={(saved) => {
            setEditing(false);
            setSuccess(
              `تغییرات دستگاه «${saved.name}» (کد ${saved.code}) ذخیره شد.`,
            );
            load();
          }}
        />
      )}
    </div>
  );
}
