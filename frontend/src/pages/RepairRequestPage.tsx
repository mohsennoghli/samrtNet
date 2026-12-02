import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  convertRepairRequest,
  createRepairRequest,
  listEquipment,
  listFailureCatalog,
  listRepairRequests,
} from '../api.ts';
import type { Equipment, FailureSystem, RepairRequest } from '../types.ts';
import { REQUEST_STATUS_LABELS, SEVERITY_LABELS, showDate } from '../labels.ts';

interface RepairRequestPageProps {
  currentUserId: number;
  currentUserName: string;
}

const SEVERITIES = [
  { key: 'FULL_STOP', label: 'توقف کامل' },
  { key: 'DEGRADED', label: 'کارکرد ناقص' },
  { key: 'TOLERABLE', label: 'قابل تحمل' },
];

export default function RepairRequestPage({ currentUserId, currentUserName }: RepairRequestPageProps) {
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

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setFormSuccess(null);
    if (!equipmentId) {
      setFormError('تجهیز را انتخاب کنید.');
      return;
    }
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
        <form onSubmit={handleSubmit} className="form form-grid">
          <label className="field">
            <span>تجهیز *</span>
            <select value={equipmentId} onChange={(e) => setEquipmentId(e.target.value)} required>
              <option value="">— انتخاب تجهیز —</option>
              {equipment.map((e) => (
                <option key={e.id} value={e.id}>
                  {e.name} ({e.code})
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>سیستم خرابی</span>
            <select value={systemId} onChange={(e) => handleSystemChange(e.target.value)}>
              <option value="">— انتخاب سیستم —</option>
              {systems.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name} ({s.code})
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>حالت خرابی</span>
            <select
              value={modeId}
              onChange={(e) => handleModeChange(e.target.value)}
              disabled={!selectedSystem}
            >
              <option value="">— انتخاب حالت —</option>
              {selectedSystem?.modes.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.name} ({m.code})
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>علت خرابی</span>
            <select value={causeId} onChange={(e) => setCauseId(e.target.value)} disabled={!selectedMode}>
              <option value="">— انتخاب علت —</option>
              {selectedMode?.causes.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>شدت خرابی</span>
            <select value={severity} onChange={(e) => setSeverity(e.target.value)}>
              {SEVERITIES.map((s) => (
                <option key={s.key} value={s.key}>
                  {s.label}
                </option>
              ))}
            </select>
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
          {formError && <p className="form-error form-span">{formError}</p>}
          {formSuccess && <p className="form-success form-span">{formSuccess}</p>}
          <div className="form-span">
            <button className="btn" type="submit" disabled={saving || loading}>
              {saving ? 'در حال ثبت…' : 'ثبت درخواست'}
            </button>
          </div>
        </form>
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
                    <tr key={request.id}>
                      <td>{request.requestNo}</td>
                      <td>{request.equipmentName}</td>
                      <td>{request.requesterName}</td>
                      <td>{SEVERITY_LABELS[request.severity] ?? request.severity}</td>
                      <td>
                        <span
                          className={`status-badge ${
                            request.status === 'CONVERTED'
                              ? 'status-ACTIVE'
                              : request.status === 'REJECTED'
                                ? 'status-STOPPED'
                                : 'status-IN_REPAIR'
                          }`}
                        >
                          {REQUEST_STATUS_LABELS[request.status] ?? request.status}
                        </span>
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
