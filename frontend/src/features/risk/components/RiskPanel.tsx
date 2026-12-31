import { useEffect, useState } from 'react';
import {
  applySuggestedPmInterval,
  getEquipmentRisk,
  updateEquipmentRisk,
} from '@/features/risk/api.ts';
import type { DeviceRiskClass, EquipmentRisk, RiskAssessment } from '@/features/risk/types.ts';
import {
  AEM_DECISION_LABELS,
  AEM_FACTORS,
  AEM_RISK_CLASS_LABELS,
  DEVICE_RISK_CLASS_DESCRIPTIONS,
  DEVICE_RISK_CLASS_LABELS,
  previewAem,
  type AemFactorKey,
} from '@/features/risk/labels.ts';
import { showJalaliDate, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import Modal from '@/shared/components/Modal.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { riskLevelTone } from '@/shared/lib/status.ts';

// نشان کلاس خطر و امتیاز AEM روی کارت دستگاه و در فهرست‌ها.
export function RiskBadge({
  deviceRiskClass,
  aemScore,
  riskClass,
}: {
  deviceRiskClass?: string | null;
  aemScore?: number | null;
  riskClass?: string | null;
}) {
  if (!deviceRiskClass && aemScore == null) {
    return <StatusBadge tone="muted" label="بدون ارزیابی خطر" />;
  }
  return (
    <StatusBadge
      tone={riskClass ? riskLevelTone(riskClass) : 'muted'}
      label={
        <>
          {deviceRiskClass
            ? (DEVICE_RISK_CLASS_LABELS[deviceRiskClass] ?? deviceRiskClass)
            : 'کلاس نامشخص'}
          {aemScore != null && <> · AEM {toFaDigits(aemScore)}</>}
        </>
      }
    />
  );
}

const DEVICE_CLASSES: DeviceRiskClass[] = [
  'CLASS_I',
  'CLASS_IIA',
  'CLASS_IIB',
  'CLASS_III',
];

interface RiskEditModalProps {
  risk: EquipmentRisk;
  onClose: () => void;
  onSaved: (saved: EquipmentRisk) => void;
}

// فرم ویرایش کلاس خطر و چهار عامل AEM توسط سرپرست؛ نتیجه زنده دیده می‌شود.
export function RiskEditModal({ risk, onClose, onSaved }: RiskEditModalProps) {
  const current = risk.current.assessment;
  const [deviceRiskClass, setDeviceRiskClass] = useState<DeviceRiskClass>(
    current?.deviceRiskClass ?? 'CLASS_IIA',
  );
  const [factors, setFactors] = useState<Record<AemFactorKey, number>>({
    functionScore: current?.functionScore ?? 10,
    physicalRiskScore: current?.physicalRiskScore ?? 10,
    maintenanceNeedScore: current?.maintenanceNeedScore ?? 10,
    failureHistoryScore:
      current?.failureHistoryScore ?? risk.suggestedFailureHistoryScore,
  });
  const [note, setNote] = useState(current?.note ?? '');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const preview = previewAem(deviceRiskClass, factors);

  async function handleSave() {
    setSaving(true);
    setError(null);
    try {
      const saved = await updateEquipmentRisk(risk.equipmentId, {
        deviceRiskClass,
        ...factors,
        note: note.trim() || null,
      });
      onSaved(saved);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'ثبت ارزیابی کلاس خطر و AEM ناموفق بود.',
      );
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal
      title={`کلاس خطر و AEM — ${risk.equipmentName} (${risk.equipmentCode})`}
      onClose={onClose}
      wide
    >
      <div className="form">
        <p className="form-note">
          امتیاز AEM جمع چهار عامل زیر است (از ۱۰۰). سطح خطر، تصمیم AEM و
          فاصله PM پیشنهادی خودکار از همین عدد و کلاس خطر دستگاه حساب
          می‌شود؛ هر ویرایش سطر تازه‌ای در سابقه ارزیابی‌ها می‌سازد.
        </p>
        <div className="form-grid">
          <label className="field form-span">
            <span>کلاس خطر دستگاه</span>
            <select
              value={deviceRiskClass}
              onChange={(e) =>
                setDeviceRiskClass(e.target.value as DeviceRiskClass)
              }
            >
              {DEVICE_CLASSES.map((key) => (
                <option key={key} value={key}>
                  {DEVICE_RISK_CLASS_LABELS[key]} —{' '}
                  {DEVICE_RISK_CLASS_DESCRIPTIONS[key]}
                </option>
              ))}
            </select>
          </label>
          {AEM_FACTORS.map((factor) => (
            <label key={factor.key} className="field">
              <span>
                {factor.label} (۰ تا {toFaDigits(factor.max)})
              </span>
              <input
                type="number"
                min={0}
                max={factor.max}
                value={factors[factor.key]}
                onChange={(e) => {
                  const value = Math.max(
                    0,
                    Math.min(factor.max, Number(e.target.value) || 0),
                  );
                  setFactors((prev) => ({ ...prev, [factor.key]: value }));
                }}
              />
              <input
                type="range"
                min={0}
                max={factor.max}
                value={factors[factor.key]}
                aria-label={factor.label}
                onChange={(e) =>
                  setFactors((prev) => ({
                    ...prev,
                    [factor.key]: Number(e.target.value),
                  }))
                }
              />
              <small className="field-hint">{factor.hint}</small>
              {factor.key === 'failureHistoryScore' && (
                <small className="field-hint">
                  پیشنهاد خودکار از سابقه: {toFaDigits(risk.suggestedFailureHistoryScore)}{' '}
                  (بر اساس {toFaDigits(risk.repairWorkOrdersLast12Months)} دستور کار
                  تعمیری در ۱۲ ماه گذشته)
                </small>
              )}
            </label>
          ))}
          <label className="field form-span">
            <span>توضیح ارزیابی (اختیاری)</span>
            <textarea
              rows={2}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="مثلاً: پشتیبانی حیات؛ خرابی مستقیم جان بیمار را تهدید می‌کند."
            />
          </label>
        </div>

        <div className="risk-preview" role="status">
          <span>
            امتیاز AEM: <strong>{toFaDigits(preview.aemScore)}</strong> از ۱۰۰
          </span>
          <span>
            سطح خطر: <strong>{AEM_RISK_CLASS_LABELS[preview.riskClass]}</strong>
          </span>
          <span>
            تصمیم AEM: <strong>{AEM_DECISION_LABELS[preview.aemDecision]}</strong>
          </span>
          <span>
            فاصله PM پیشنهادی:{' '}
            <strong>هر {toFaDigits(preview.suggestedPmIntervalDays)} روز</strong>
          </span>
        </div>

        {error && <p className="form-error">{error}</p>}
        <div className="form-actions">
          <button
            type="button"
            className="btn"
            onClick={() => void handleSave()}
            disabled={saving}
          >
            {saving ? 'در حال ثبت…' : 'ثبت ارزیابی'}
          </button>
          <button
            type="button"
            className="btn btn-outline"
            onClick={onClose}
            disabled={saving}
          >
            انصراف
          </button>
        </div>
      </div>
    </Modal>
  );
}

function FactorBars({ assessment }: { assessment: RiskAssessment }) {
  const values: Record<AemFactorKey, number | null | undefined> = {
    functionScore: assessment.functionScore,
    physicalRiskScore: assessment.physicalRiskScore,
    maintenanceNeedScore: assessment.maintenanceNeedScore,
    failureHistoryScore: assessment.failureHistoryScore,
  };
  if (AEM_FACTORS.every((f) => values[f.key] == null)) {
    return (
      <p className="empty-note">
        این ارزیابی قدیمی است و تجزیه عامل‌های AEM را ندارد؛ سرپرست می‌تواند
        ارزیابی کامل تازه ثبت کند.
      </p>
    );
  }
  return (
    <div className="risk-factors">
      {AEM_FACTORS.map((factor) => {
        const value = values[factor.key] ?? 0;
        return (
          <div key={factor.key} className="risk-factor">
            <span className="risk-factor-label">
              {factor.label}: {toFaDigits(value)} از {toFaDigits(factor.max)}
            </span>
            <span className="risk-factor-bar" aria-hidden="true">
              <span
                className="risk-factor-fill"
                style={{ width: `${(value / factor.max) * 100}%` }}
              />
            </span>
          </div>
        );
      })}
    </div>
  );
}

// پنل کلاس خطر و AEM در پرونده دستگاه: جاری، تجزیه امتیاز، پیشنهاد PM،
// اعمال فاصله روی برنامه PM و سابقه ارزیابی‌ها.
export default function RiskPanel({ equipmentId }: { equipmentId: number }) {
  const [risk, setRisk] = useState<EquipmentRisk | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [editing, setEditing] = useState(false);
  const [applying, setApplying] = useState(false);
  const [success, setSuccess] = useState<string | null>(null);

  function load() {
    setLoading(true);
    setError(null);
    getEquipmentRisk(equipmentId)
      .then(setRisk)
      .catch((err: unknown) =>
        setError(
          err instanceof Error ? err.message : 'دریافت کلاس خطر و AEM ناموفق بود.',
        ),
      )
      .finally(() => setLoading(false));
  }

  useEffect(load, [equipmentId]);

  if (loading) return <p className="loading">در حال دریافت کلاس خطر و AEM…</p>;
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
  if (!risk) return <p className="empty-note">ارزیابی خطر پیدا نشد.</p>;

  const current = risk.current.assessment;

  async function handleApply() {
    setApplying(true);
    setSuccess(null);
    setError(null);
    try {
      const result = await applySuggestedPmInterval(equipmentId);
      setSuccess(toFaDigits(result.messageFa));
      load();
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'اعمال فاصله PM پیشنهادی ناموفق بود.',
      );
    } finally {
      setApplying(false);
    }
  }

  return (
    <div>
      {success && (
        <p className="form-success" role="status">
          {success}
        </p>
      )}
      {!current ? (
        <p className="empty-note">
          برای این دستگاه هنوز ارزیابی کلاس خطر و AEM ثبت نشده است.
          {risk.canEdit
            ? ' با دکمه زیر اولین ارزیابی را ثبت کنید.'
            : ' ثبت آن با سرپرست نت است.'}
        </p>
      ) : (
        <>
          <div className="risk-head-row">
            <RiskBadge
              deviceRiskClass={current.deviceRiskClass}
              aemScore={current.aemScore}
              riskClass={current.riskClass}
            />
            <span>
              سطح خطر AEM: {AEM_RISK_CLASS_LABELS[current.riskClass] ?? current.riskClass}
            </span>
            <span>
              تصمیم AEM: {AEM_DECISION_LABELS[current.aemDecision] ?? current.aemDecision}
            </span>
            {risk.current.highRisk && (
              <StatusBadge tone="danger" label="دستگاه پرخطر" />
            )}
          </div>
          <FactorBars assessment={current} />
          <dl className="spec-grid">
            <dt>فاصله PM پیشنهادی</dt>
            <dd>
              {current.suggestedPmIntervalDays != null
                ? `هر ${toFaDigits(current.suggestedPmIntervalDays)} روز`
                : '—'}
            </dd>
            <dt>فاصله PM فعلی برنامه</dt>
            <dd>
              {risk.current.currentPmIntervalDays != null
                ? `هر ${toFaDigits(risk.current.currentPmIntervalDays)} روز`
                : 'برنامه PM فعال ندارد'}
            </dd>
            <dt>سررسید PM بعدی</dt>
            <dd>
              {risk.current.nextPmDueDate
                ? showJalaliDate(risk.current.nextPmDueDate)
                : '—'}
              {risk.current.pmOverdue && (
                <>
                  {' '}
                  <StatusBadge
                    tone="danger"
                    label={`معوق، ${toFaDigits(risk.current.pmOverdueDays ?? 0)} روز تأخیر`}
                  />
                </>
              )}
            </dd>
            <dt>ارزیابی‌کننده</dt>
            <dd>{current.assessedByName ?? '—'}</dd>
            <dt>تاریخ ارزیابی</dt>
            <dd>{showJalaliDateTime(current.assessedAt)}</dd>
          </dl>
          {current.intervalExplanationFa && (
            <p className="field-hint">{toFaDigits(current.intervalExplanationFa)}</p>
          )}
          {current.note && <p className="risk-note">{current.note}</p>}
        </>
      )}

      {risk.canEdit && (
        <div className="card-actions">
          <button type="button" className="btn" onClick={() => setEditing(true)}>
            {current ? 'ویرایش ارزیابی کلاس خطر و AEM' : 'ثبت ارزیابی کلاس خطر و AEM'}
          </button>
          {current && (
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => void handleApply()}
              disabled={applying}
            >
              {applying
                ? 'در حال اعمال…'
                : 'اعمال فاصله PM پیشنهادی روی برنامه سرویس'}
            </button>
          )}
        </div>
      )}

      {risk.history.length > 1 && (
        <>
          <h3 className="risk-history-title">سابقه ارزیابی‌ها</h3>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>تاریخ</th>
                  <th>کلاس خطر</th>
                  <th>امتیاز AEM</th>
                  <th>سطح خطر</th>
                  <th>فاصله PM پیشنهادی</th>
                  <th>ارزیابی‌کننده</th>
                  <th>توضیح</th>
                </tr>
              </thead>
              <tbody>
                {risk.history.map((item) => (
                  <tr key={item.id}>
                    <td>{showJalaliDateTime(item.assessedAt)}</td>
                    <td>
                      {item.deviceRiskClass
                        ? DEVICE_RISK_CLASS_LABELS[item.deviceRiskClass]
                        : '—'}
                    </td>
                    <td>{item.aemScore != null ? toFaDigits(item.aemScore) : '—'}</td>
                    <td>{AEM_RISK_CLASS_LABELS[item.riskClass] ?? item.riskClass}</td>
                    <td>
                      {item.suggestedPmIntervalDays != null
                        ? `هر ${toFaDigits(item.suggestedPmIntervalDays)} روز`
                        : '—'}
                    </td>
                    <td>{item.assessedByName ?? '—'}</td>
                    <td>{item.note ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}

      {editing && (
        <RiskEditModal
          risk={risk}
          onClose={() => setEditing(false)}
          onSaved={(saved) => {
            setEditing(false);
            setRisk(saved);
            setSuccess('ارزیابی کلاس خطر و AEM ثبت شد.');
          }}
        />
      )}
    </div>
  );
}
