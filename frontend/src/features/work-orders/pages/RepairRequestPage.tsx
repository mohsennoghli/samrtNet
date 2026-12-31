import { useEffect, useMemo, useRef, useState } from 'react';
import { listEquipment } from '@/features/equipment/api.ts';
import {
  convertRepairRequest,
  createRepairRequest,
  listFailureCatalog,
  listRepairRequests,
} from '@/features/work-orders/api.ts';
import type { Equipment } from '@/features/equipment/types.ts';
import type { FailureSystem, RepairRequest } from '@/features/work-orders/types.ts';
import { REQUEST_STATUS_LABELS, SEVERITY_LABELS } from '@/features/work-orders/labels.ts';
import { showDate, showJalaliDateTime } from '@/shared/lib/format.ts';
import ComboBox from '@/shared/components/ComboBox.tsx';
import FormWizard, { MoreDetails } from '@/shared/components/FormWizard.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { repairRequestTone, requestSeverityTone } from '@/shared/lib/status.ts';

interface RepairRequestPageProps {
  currentUserId: number;
  currentUserName: string;
  /** درخواست انتخاب‌شده از جست‌وجوی سراسری؛ جزئیاتش یکجا نشان داده می‌شود. */
  focusRequestId?: number | null;
}

const SEVERITIES = [
  { key: 'FULL_STOP', label: 'توقف کامل' },
  { key: 'DEGRADED', label: 'کارکرد ناقص' },
  { key: 'TOLERABLE', label: 'قابل تحمل' },
];

export default function RepairRequestPage({ currentUserId, currentUserName, focusRequestId }: RepairRequestPageProps) {
  const [equipment, setEquipment] = useState<Equipment[]>([]);
  const [systems, setSystems] = useState<FailureSystem[]>([]);
  const [requests, setRequests] = useState<RepairRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [equipmentId, setEquipmentId] = useState('');
  const [systemId, setSystemId] = useState('');
  const [modeId, setModeId] = useState('');
  const [causeId, setCauseId] = useState('');
  const [severity, setSeverity] = useState('DEGRADED');
  const [description, setDescription] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [formSuccess, setFormSuccess] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [convertingId, setConvertingId] = useState<number | null>(null);
  // بعد از ثبت موفق، فرم مرحله‌ای از مرحله اول شروع شود.
  const [formRound, setFormRound] = useState(0);

  function load() {
    setLoading(true);
    setError(null);
    Promise.all([listEquipment(), listFailureCatalog(), listRepairRequests()])
      .then(([eq, sys, req]) => {
        setEquipment(eq);
        setSystems(sys);
        setRequests(req);
      })
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت اطلاعات رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  const focusedRequest = useMemo(
    () => requests.find((r) => r.id === focusRequestId) ?? null,
    [requests, focusRequestId],
  );
  const focusedRef = useRef<HTMLElement>(null);

  // از جست‌وجوی سراسری آمده‌ایم: سطر همان درخواست دیده شود.
  useEffect(() => {
    if (focusedRequest) {
      focusedRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }, [focusedRequest]);

  const selectedSystem = useMemo(
    () => systems.find((s) => s.id === Number(systemId)),
    [systems, systemId],
  );
  const selectedMode = useMemo(
    () => selectedSystem?.modes.find((m) => m.id === Number(modeId)),
    [selectedSystem, modeId],
  );

  function handleSystemChange(value: string) {
    setSystemId(value);
    setModeId('');
    setCauseId('');
  }

  function handleModeChange(value: string) {
    setModeId(value);
    setCauseId('');
  }

  function validateStep(step: number): string | null {
    if (step === 0 && !equipmentId) return 'تجهیز را انتخاب کنید.';
    return null;
  }

  async function handleSubmit() {
    setFormError(null);
    setFormSuccess(null);
    setSaving(true);
    try {
      const created = await createRepairRequest({
        equipmentId: Number(equipmentId),
        requesterId: currentUserId,
        systemId: systemId ? Number(systemId) : undefined,
        modeId: modeId ? Number(modeId) : undefined,
        causeId: causeId ? Number(causeId) : undefined,
        severity,
        description: description.trim(),
      });
      setRequests((prev) => [created, ...prev]);
      setFormSuccess(`درخواست ${created.requestNo} با موفقیت ثبت شد.`);
      setEquipmentId('');
      setSystemId('');
      setModeId('');
      setCauseId('');
      setDescription('');
      setFormRound((r) => r + 1);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطایی در ثبت درخواست رخ داد.');
    } finally {
      setSaving(false);
    }
  }

  async function handleConvert(request: RepairRequest) {
    setConvertingId(request.id);
    setError(null);
    try {
      const wo = await convertRepairRequest(request.id);
      setRequests((prev) =>
        prev.map((r) => (r.id === request.id ? { ...r, status: 'CONVERTED' } : r)),
      );
      setFormSuccess(`درخواست ${request.requestNo} به دستور کار ${wo.woNo} تبدیل شد.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'خطایی در تبدیل درخواست رخ داد.');
    } finally {
      setConvertingId(null);
    }
  }

  return (
    <div>
      <h1 className="page-title">درخواست‌های تعمیرات</h1>
      <p className="page-subtitle">ثبت درخواست تعمیر جدید و تبدیل درخواست‌ها به دستور کار</p>

      <section className="detail-section form-section">
        <h2>درخواست تعمیر جدید</h2>
        <p className="form-note">درخواست‌کننده: {currentUserName}</p>
        <FormWizard
          key={formRound}
          ariaLabel="فرم ثبت درخواست تعمیر"
          error={formError}
          success={formSuccess}
          saving={saving || loading}
          savingLabel="در حال ثبت…"
          submitLabel="ثبت درخواست"
          validateStep={validateStep}
          onSubmit={handleSubmit}
          summary={[
            { label: 'درخواست‌کننده', value: currentUserName },
            {
              label: 'تجهیز',
              value: equipment.find((e) => String(e.id) === equipmentId)
                ? `${equipment.find((e) => String(e.id) === equipmentId)!.name} (${equipment.find((e) => String(e.id) === equipmentId)!.code})`
                : '',
            },
            {
              label: 'شدت خرابی',
              value: SEVERITIES.find((s) => s.key === severity)?.label ?? severity,
            },
            { label: 'شرح خرابی', value: description },
            { label: 'سیستم خرابی', value: selectedSystem?.name ?? '' },
            { label: 'حالت خرابی', value: selectedMode?.name ?? '' },
            {
              label: 'علت خرابی',
              value: selectedMode?.causes.find((c) => String(c.id) === causeId)?.name ?? '',
            },
          ]}
          steps={[
            {
              title: 'تجهیز و شرح خرابی',
              hint: 'تجهیز را انتخاب کنید و مشکل را کوتاه بنویسید؛ همین برای ثبت کافی است.',
              content: (
                <>
                  <label className="field">
                    <span>تجهیز *</span>
                    <ComboBox
                      value={equipmentId}
                      onChange={setEquipmentId}
                      options={equipment.map((e) => ({
                        value: String(e.id),
                        label: `${e.name} (${e.code})`,
                      }))}
                      placeholder="— انتخاب تجهیز —"
                      ariaLabel="تجهیز"
                    />
                  </label>
                  <label className="field">
                    <span>شدت خرابی</span>
                    <ComboBox
                      value={severity}
                      onChange={setSeverity}
                      options={SEVERITIES.map((s) => ({ value: s.key, label: s.label }))}
                      allowClear={false}
                      ariaLabel="شدت خرابی"
                    />
                  </label>
                  <label className="field form-span">
                    <span>شرح خرابی</span>
                    <textarea
                      rows={3}
                      value={description}
                      onChange={(e) => setDescription(e.target.value)}
                      placeholder="شرح مشکل را بنویسید…"
                    />
                  </label>
                </>
              ),
            },
            {
              title: 'دسته‌بندی خرابی',
              hint: 'اختیاری است، ولی به گزارش‌گیری و پیش‌بینی خرابی کمک می‌کند؛ اگر نمی‌دانید، «بعدی» را بزنید.',
              content: (
                <>
                  <label className="field">
                    <span>سیستم خرابی</span>
                    <ComboBox
                      value={systemId}
                      onChange={handleSystemChange}
                      options={systems.map((s) => ({
                        value: String(s.id),
                        label: `${s.name} (${s.code})`,
                      }))}
                      placeholder="— انتخاب سیستم —"
                      ariaLabel="سیستم خرابی"
                    />
                  </label>
                  <label className="field">
                    <span>حالت خرابی</span>
                    <ComboBox
                      value={modeId}
                      onChange={handleModeChange}
                      options={(selectedSystem?.modes ?? []).map((m) => ({
                        value: String(m.id),
                        label: `${m.name} (${m.code})`,
                      }))}
                      placeholder="— انتخاب حالت —"
                      disabled={!selectedSystem}
                      ariaLabel="حالت خرابی"
                    />
                  </label>
                  <MoreDetails defaultOpen={Boolean(causeId)}>
                    <label className="field">
                      <span>علت خرابی</span>
                      <ComboBox
                        value={causeId}
                        onChange={setCauseId}
                        options={(selectedMode?.causes ?? []).map((c) => ({
                          value: String(c.id),
                          label: c.name,
                        }))}
                        placeholder="— انتخاب علت —"
                        disabled={!selectedMode}
                        ariaLabel="علت خرابی"
                      />
                    </label>
                  </MoreDetails>
                </>
              ),
            },
          ]}
        />
      </section>

      {loading && <p className="loading">در حال دریافت درخواست‌ها…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && focusedRequest && (
        <section ref={focusedRef} className="detail-section focused-request" aria-label="جزئیات درخواست انتخاب‌شده">
          <h2>
            درخواست {focusedRequest.requestNo} — {focusedRequest.equipmentName}
          </h2>
          <p>{focusedRequest.description || 'شرحی ثبت نشده است.'}</p>
          <p className="form-note">
            درخواست‌کننده: {focusedRequest.requesterName} •{' '}
            <StatusBadge
              tone={requestSeverityTone(focusedRequest.severity)}
              label={SEVERITY_LABELS[focusedRequest.severity] ?? focusedRequest.severity}
            />{' '}
            •{' '}
            <StatusBadge
              tone={repairRequestTone(focusedRequest.status)}
              label={REQUEST_STATUS_LABELS[focusedRequest.status] ?? focusedRequest.status}
            />{' '}
            • تاریخ ثبت: {showJalaliDateTime(focusedRequest.createdAt)}
            {focusedRequest.rejectionReason
              ? ` • دلیل رد: ${focusedRequest.rejectionReason}`
              : ''}
          </p>
        </section>
      )}

      {!loading && !error && (
        <section className="detail-section">
          <h2>درخواست‌های ثبت‌شده ({requests.length})</h2>
          {requests.length === 0 ? (
            <p className="empty-note">درخواستی ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>شماره</th>
                    <th>تجهیز</th>
                    <th>درخواست‌کننده</th>
                    <th>شدت</th>
                    <th>وضعیت</th>
                    <th>تاریخ ثبت</th>
                    <th>عملیات</th>
                  </tr>
                </thead>
                <tbody>
                  {requests.map((request) => (
                    <tr
                      key={request.id}
                      className={
                        request.id === focusRequestId ? 'row-focused' : undefined
                      }
                    >
                      <td>{request.requestNo}</td>
                      <td>{request.equipmentName}</td>
                      <td>{request.requesterName}</td>
                      <td>
                        <StatusBadge
                          tone={requestSeverityTone(request.severity)}
                          label={SEVERITY_LABELS[request.severity] ?? request.severity}
                        />
                      </td>
                      <td>
                        <StatusBadge
                          tone={repairRequestTone(request.status)}
                          label={REQUEST_STATUS_LABELS[request.status] ?? request.status}
                        />
                      </td>
                      <td>{showDate(request.createdAt)}</td>
                      <td>
                        {(request.status === 'NEW' || request.status === 'TRIAGE') && (
                          <button
                            type="button"
                            className="btn btn-small"
                            disabled={convertingId === request.id}
                            onClick={() => void handleConvert(request)}
                          >
                            {convertingId === request.id ? 'در حال تبدیل…' : 'تبدیل به دستور کار'}
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </div>
  );
}
