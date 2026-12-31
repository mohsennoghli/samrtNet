import { useEffect, useState } from 'react';
import { getEquipmentPrediction } from '@/features/prediction/api.ts';
import type { FailureRiskLevel, PredictionDetail } from '@/features/prediction/types.ts';
import {
  formatMoney,
  showJalaliDate,
  showJalaliDateTime,
  toFaDigits,
} from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import {
  dataQualityTone,
  predictionAlertTone,
  riskLevelTone,
} from '@/shared/lib/status.ts';

/** نشان سطح خطر خرابی روی کارت دستگاه و جدول‌ها (گام ۱۹). */
export function FailureRiskBadge({
  score,
  level,
  levelLabel,
}: {
  score?: number | null;
  level?: FailureRiskLevel | string | null;
  levelLabel?: string | null;
}) {
  if (score == null || !level) return null;
  return (
    <StatusBadge
      tone={riskLevelTone(level)}
      title="امتیاز خطر خرابی از پیش‌بینی روی داده واقعی برنامه"
      label={`خطر خرابی ${levelLabel ?? level} · ${toFaDigits(score)}`}
    />
  );
}

function faNum(value?: number | null, suffix = ''): string {
  if (value == null) return '—';
  return `${toFaDigits(String(value).replace('.', '٫'))}${suffix}`;
}

/**
 * پنل خطر خرابی یک دستگاه (گام ۱۹): امتیاز و سطح، نوار عامل‌های
 * محاسبه با دلیل فارسی، پیشنهاد اقدام، هشدارهای دستگاه و خرابی‌های
 * اخیر. روش و محدودیت داده شفاف نوشته می‌شود.
 */
export default function PredictionPanel({
  equipmentId,
  onNavigate,
}: {
  equipmentId: number;
  onNavigate?: (route: string) => void;
}) {
  const [detail, setDetail] = useState<PredictionDetail | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    getEquipmentPrediction(equipmentId)
      .then((result) => {
        if (alive) setDetail(result);
      })
      .catch((err: unknown) => {
        if (alive) {
          setError(
            err instanceof Error
              ? err.message
              : 'دریافت پیش‌بینی خرابی ممکن نشد.',
          );
        }
      });
    return () => {
      alive = false;
    };
  }, [equipmentId]);

  if (error) {
    return (
      <section className="detail-section prediction-panel">
        <h2>پیش‌بینی خرابی</h2>
        <p className="error-box">{error}</p>
      </section>
    );
  }
  if (!detail) {
    return (
      <section className="detail-section prediction-panel">
        <h2>پیش‌بینی خرابی</h2>
        <p className="loading">در حال محاسبه خطر خرابی…</p>
      </section>
    );
  }

  const row = detail.row;
  return (
    <section className="detail-section prediction-panel">
      <h2>پیش‌بینی خرابی</h2>
      <div className="prediction-head">
        <FailureRiskBadge
          score={row.score}
          level={row.level}
          levelLabel={row.levelLabel}
        />
        <StatusBadge
          tone={dataQualityTone(row.dataQuality)}
          label={`کیفیت داده: ${row.dataQualityLabel}`}
        />
        <span className="pill">
          خرابی ۱۲ ماه اخیر: {toFaDigits(row.failures12)} ({row.trendLabel})
        </span>
        <span className="pill">
          MTBF: {row.mtbfDays == null ? 'داده کافی نیست' : `${faNum(row.mtbfDays)} روز`}
        </span>
        <span className="pill">
          عمر باقی‌مانده: {faNum(row.remainingLifeYears, ' سال')}
        </span>
      </div>
      <p className="prediction-method">
        {detail.engineLabel}. {detail.methodNote}
      </p>

      <div className="prediction-factors">
        {row.factors.map((factor) => (
          <div key={factor.key} className="prediction-factor">
            <div className="prediction-factor-head">
              <strong>{factor.label}</strong>
              <span>
                {toFaDigits(factor.points)} از {toFaDigits(factor.max)}
              </span>
            </div>
            <div className="prediction-factor-bar" aria-hidden="true">
              <span
                style={{
                  width: `${factor.max ? (factor.points / factor.max) * 100 : 0}%`,
                }}
              />
            </div>
            <p>{factor.detail}</p>
          </div>
        ))}
      </div>

      <dl className="prediction-facts">
        <div>
          <dt>آخرین خرابی</dt>
          <dd>
            {row.lastFailureDate
              ? `${showJalaliDate(row.lastFailureDate)} (${toFaDigits(row.daysSinceLastFailure ?? 0)} روز پیش)`
              : 'ثبت نشده'}
          </dd>
        </div>
        <div>
          <dt>آخرین PM</dt>
          <dd>
            {row.lastPmDate
              ? `${showJalaliDate(row.lastPmDate)} (${toFaDigits(row.daysSinceLastPm ?? 0)} روز پیش)`
              : 'ثبت نشده'}
          </dd>
        </div>
        <div>
          <dt>سررسید PM بعدی</dt>
          <dd>
            {row.hasActivePmPlan && row.nextPmDue ? (
              <>
                {showJalaliDate(row.nextPmDue)}
                {row.pmOverdueDays && row.pmOverdueDays > 0 ? (
                  <>
                    {' '}
                    <StatusBadge
                      tone="danger"
                      label={`${toFaDigits(row.pmOverdueDays)} روز معوق`}
                    />
                  </>
                ) : null}
              </>
            ) : (
              <StatusBadge tone="muted" label="برنامه فعال ندارد" />
            )}
          </dd>
        </div>
        <div>
          <dt>کلاس خطر و AEM</dt>
          <dd>
            {row.deviceRiskClassLabel ?? 'ارزیابی نشده'}
            {row.aemScore != null ? ` · AEM ${toFaDigits(row.aemScore)}` : ''}
          </dd>
        </div>
        <div>
          <dt>هزینه تعمیر ۱۲ ماه اخیر</dt>
          <dd>
            {formatMoney(row.cost12)} تومان
            {row.costRatio12Pct != null
              ? ` (${faNum(row.costRatio12Pct, '٪')} قیمت جایگزینی)`
              : ''}
          </dd>
        </div>
        <div>
          <dt>هم‌مدل‌ها</dt>
          <dd>
            {toFaDigits(row.sameModelCount)} دستگاه، خرابی هم‌مدل‌ها در ۹۰ روز
            اخیر: {toFaDigits(row.sameModelFailures90)}
          </dd>
        </div>
      </dl>

      <h3>پیشنهاد اقدام</h3>
      <ul className="prediction-actions">
        {row.actions.map((action) => (
          <li key={action.code}>
            <strong>{action.label}</strong> — {action.detail}{' '}
            {onNavigate && (
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => onNavigate(action.route)}
              >
                رفتن به صفحه مرتبط
              </button>
            )}
          </li>
        ))}
      </ul>

      {detail.recentFailures.length > 0 && (
        <>
          <h3>خرابی‌های اخیر</h3>
          <ul className="prediction-recent">
            {detail.recentFailures.map((failure) => (
              <li key={failure.woNo}>
                {failure.woNo} — {showJalaliDateTime(failure.openedAt)}
                {failure.causeName ? ` — ${failure.causeName}` : ''}
              </li>
            ))}
          </ul>
        </>
      )}

      {detail.alerts.length > 0 && (
        <>
          <h3>هشدارهای این دستگاه</h3>
          <ul className="prediction-alerts">
            {detail.alerts.map((alert) => (
              <li key={alert.id}>
                <strong>{alert.title}</strong> ({alert.alertTypeLabel}،{' '}
                <StatusBadge
                  tone={predictionAlertTone(alert.status)}
                  label={alert.statusLabel}
                />
                ، {showJalaliDateTime(alert.createdAt)})
                <br />
                {alert.message}
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
