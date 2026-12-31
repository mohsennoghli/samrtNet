import { useCallback, useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  addSearchAttempt,
  approveDisposal,
  downloadMissingReportExcel,
  extendSearchDeadline,
  getMissingCase,
  getMissingOptions,
  getMissingReport,
  listDisposals,
  listMissingCases,
  markEquipmentFound,
  markEquipmentUtl,
  notifyMissingCase,
  rejectDisposal,
  reopenMissingSearch,
  reportMissingEquipment,
  requestDisposal,
} from '@/features/missing/api.ts';
import type {
  DisposalRecord,
  MissingCase,
  MissingCaseDetail,
  MissingOptions,
  MissingReport,
} from '@/features/missing/types.ts';
import { NOTIFICATION_LOG_STATUS_LABELS } from '@/features/admin/labels.ts';
import { EQUIPMENT_STATUS_LABELS } from '@/features/equipment/labels.ts';
import {
  DISPOSAL_REASON_LABELS,
  FOUND_CONDITION_LABELS,
  SEARCH_METHOD_LABELS,
} from '@/features/missing/labels.ts';
import { showJalaliDate, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import Modal from '@/shared/components/Modal.tsx';
import Icon from '@/shared/components/icons.tsx';
import { errorText } from '@/shared/lib/errors.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { missingStateTone, notificationTone } from '@/shared/lib/status.ts';

interface MissingPageProps {
  canManage: boolean;
  canOperate: boolean;
  canReport: boolean;
  currentUserId: number;
  focusCaseId?: number | null;
  onOpenEquipment: (id: number) => void;
}


function daysText(item: MissingCase): string {
  if (item.state === 'UTL') {
    return `${toFaDigits(item.daysMissing)} روز از گزارش گذشته`;
  }
  if (item.state === 'FOUND' || item.state === 'SCRAPPED') {
    return `${toFaDigits(item.daysMissing)} روز طول کشید`;
  }
  if (item.daysLeft == null) return '';
  if (item.daysLeft < 0) return `${toFaDigits(-item.daysLeft)} روز معوق`;
  if (item.daysLeft === 0) return 'مهلت جستجو امروز';
  if (item.daysLeft === 1) return 'مهلت جستجو فردا';
  return `${toFaDigits(item.daysLeft)} روز تا مهلت جستجو`;
}

type FormKind =
  | 'report'
  | 'attempt'
  | 'extend'
  | 'found'
  | 'utl'
  | 'reopen'
  | 'disposal'
  | 'approve'
  | 'reject'
  | null;

/**
 * صفحه مدیریت «دستگاه پیدا نشد» و UTL (گام ۱۲): ثبت پیدا نشد با
 * آخرین محل و تاریخ و گزارش‌دهنده، گردش جستجو با مسئول و مهلت و
 * تلاش‌ها، پیدا شدن با محل جدید و وضعیت سلامت و برگشت به سرویس،
 * UTL بعد از مهلت با تأیید سرپرست، اسقاط با دلیل و تأیید و سابقه،
 * بخش هشدارها، فیلتر و گزارش اکسل.
 */
export default function MissingPage({
  canManage,
  canOperate,
  canReport,
  currentUserId,
  focusCaseId,
  onOpenEquipment,
}: MissingPageProps) {
  const [report, setReport] = useState<MissingReport | null>(null);
  const [cases, setCases] = useState<MissingCase[]>([]);
  const [disposals, setDisposals] = useState<DisposalRecord[]>([]);
  const [options, setOptions] = useState<MissingOptions | null>(null);
  const [detail, setDetail] = useState<MissingCaseDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [caseState, setCaseState] = useState('');
  const [disposalState, setDisposalState] = useState('');
  const [query, setQuery] = useState('');
  const [formKind, setFormKind] = useState<FormKind>(null);
  const [formCase, setFormCase] = useState<MissingCase | null>(null);
  const [formDisposal, setFormDisposal] = useState<DisposalRecord | null>(
    null,
  );

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [reportData, caseData, disposalData, optionsData] =
        await Promise.all([
          getMissingReport(),
          listMissingCases(),
          listDisposals(),
          getMissingOptions(),
        ]);
      setReport(reportData);
      setCases(caseData);
      setDisposals(disposalData);
      setOptions(optionsData);
    } catch (err) {
      setError(
        errorText(err, 'دریافت پرونده‌های پیدا نشد و اسقاط ممکن نشد.'),
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const openDetail = useCallback(async (caseId: number) => {
    setError(null);
    try {
      setDetail(await getMissingCase(caseId));
    } catch (err) {
      setError(errorText(err, 'دریافت جزئیات پرونده پیدا نشد ممکن نشد.'));
    }
  }, []);

  // کلیک روی اعلان هشدار پیدا نشد/UTL در زنگوله، همان پرونده را باز می‌کند.
  useEffect(() => {
    if (focusCaseId) void openDetail(focusCaseId);
  }, [focusCaseId, openDetail]);

  const filteredCases = useMemo(() => {
    const q = query.trim().toLowerCase();
    return cases.filter(
      (item) =>
        (!caseState ||
          item.state === caseState ||
          (caseState === 'OPEN' &&
            (item.state === 'SEARCHING' || item.state === 'UTL')) ||
          (caseState === 'OVERDUE' && item.overdue)) &&
        (!q ||
          item.equipmentCode.toLowerCase().includes(q) ||
          item.equipmentName.includes(query.trim()) ||
          (item.serialNo ?? '').toLowerCase().includes(q) ||
          (item.lastKnownLocationName ?? '').includes(query.trim()) ||
          (item.searchResponsibleName ?? '').includes(query.trim())),
    );
  }, [cases, caseState, query]);

  const filteredDisposals = useMemo(() => {
    const q = query.trim().toLowerCase();
    return disposals.filter(
      (item) =>
        (!disposalState || item.state === disposalState) &&
        (!q ||
          item.equipmentCode.toLowerCase().includes(q) ||
          item.equipmentName.includes(query.trim()) ||
          (item.requestedByName ?? '').includes(query.trim())),
    );
  }, [disposals, disposalState, query]);

  async function run(action: () => Promise<string>) {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      setMessage(await action());
      setFormKind(null);
      await load();
      if (detail) await openDetail(detail.missingCase.id);
    } catch (err) {
      setError(errorText(err, 'انجام عملیات ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  function openForm(
    kind: FormKind,
    missingCase?: MissingCase,
    disposal?: DisposalRecord,
  ) {
    setFormCase(missingCase ?? null);
    setFormDisposal(disposal ?? null);
    setFormKind(kind);
  }

  function caseActions(item: MissingCase) {
    const open = item.state === 'SEARCHING' || item.state === 'UTL';
    if (!open) return null;
    return (
      <span className="page-head-actions">
        {canOperate && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => openForm('attempt', item)}
          >
            ثبت تلاش جستجو
          </button>
        )}
        {canOperate && (
          <button
            type="button"
            className="btn"
            onClick={() => openForm('found', item)}
          >
            پیدا شد
          </button>
        )}
        {canOperate && item.state === 'SEARCHING' && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => openForm('extend', item)}
          >
            تمدید مهلت
          </button>
        )}
        {canManage && item.state === 'SEARCHING' && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => openForm('utl', item)}
          >
            تأیید UTL
          </button>
        )}
        {canManage && item.state === 'UTL' && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => openForm('reopen', item)}
          >
            بازگشایی جستجو
          </button>
        )}
        {canManage && (
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              void run(async () => {
                const result = await notifyMissingCase(item.id);
                return `هشدار ${item.equipmentCode} فرستاده شد: ${toFaDigits(result.notice.inAppCreated)} اعلان داخل برنامه و ${toFaDigits(result.notice.logsCreated)} لاگ ایمیل/پیامک (حالت تست یادآوری).`;
              })
            }
          >
            ارسال هشدار
          </button>
        )}
      </span>
    );
  }

  return (
    <div className="missing-page">
      <div className="page-head">
        <div>
          <h1>دستگاه پیدا نشد و UTL</h1>
          <p className="page-subtitle">
            گزارش پیدا نشدن با آخرین محل و تاریخ، جستجو با مسئول و مهلت و
            ثبت تلاش‌ها، پیدا شدن و برگشت به سرویس، UTL بعد از مهلت با
            تأیید سرپرست و اسقاط با دلیل و تأیید — سابقه دستگاه پاک
            نمی‌شود.
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              void run(async () => {
                await downloadMissingReportExcel();
                return 'گزارش اکسل پیدا نشد، UTL و اسقاط دانلود شد.';
              })
            }
          >
            دانلود گزارش اکسل
          </button>
          {canOperate && (
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => openForm('disposal')}
            >
              درخواست اسقاط دستگاه
            </button>
          )}
          {canReport && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => openForm('report')}
            >
              ثبت «دستگاه پیدا نشد»
            </button>
          )}
        </div>
      </div>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
          <button type="button" className="btn" onClick={() => void load()}>
            تلاش دوباره
          </button>
        </div>
      )}
      {message && (
        <div className="success-box" role="status">
          {message}
        </div>
      )}

      {loading && <p className="loading">در حال دریافت پرونده‌های پیدا نشد…</p>}

      {report && (
        <section className="stats-strip" aria-label="خلاصه پیدا نشد و UTL">
          <div
            className={`stat-card${report.searching > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">{toFaDigits(report.searching)}</span>
            <span className="stat-label">در حال جستجو</span>
          </div>
          <div
            className={`stat-card${report.overdueSearches > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.overdueSearches)}
            </span>
            <span className="stat-label">جستجوی معوق</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.dueInOneDay)}
            </span>
            <span className="stat-label">مهلت جستجو امروز یا فردا</span>
          </div>
          <div className={`stat-card${report.utl > 0 ? ' stat-alert' : ''}`}>
            <span className="stat-value">{toFaDigits(report.utl)}</span>
            <span className="stat-label">UTL — پیدا نشد</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.found)}</span>
            <span className="stat-label">پیدا‌شده</span>
          </div>
          <div
            className={`stat-card${report.pendingDisposals > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.pendingDisposals)}
            </span>
            <span className="stat-label">اسقاط در انتظار تأیید</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.approvedDisposals)}
            </span>
            <span className="stat-label">اسقاط تأییدشده</span>
          </div>
        </section>
      )}

      {report && report.alertList.length > 0 && (
        <section className="detail-section">
          <h2>
            <Icon name="alert" className="status-badge-icon" /> هشدار
            دستگاه‌های پیدا‌نشده و UTL
          </h2>
          <ul className="contract-expiring-list">
            {report.alertList.map((item) => (
              <li
                key={item.id}
                className="contract-expiring-item contract-expiring-overdue"
              >
                <span>
                  <strong>
                    {item.equipmentName} ({item.equipmentCode})
                  </strong>{' '}
                  —{' '}
                  <StatusBadge
                    tone={missingStateTone(
                      item.state === 'SEARCHING' && item.overdue
                        ? 'OVERDUE'
                        : item.state,
                    )}
                    label={item.stateLabel}
                  />
                  ؛ آخرین محل{' '}
                  {item.lastKnownLocationName ?? '—'}؛ مسئول جستجو{' '}
                  {item.searchResponsibleName ?? '—'}؛ مهلت جستجو{' '}
                  {showJalaliDate(item.searchDeadline)} ({daysText(item)})؛{' '}
                  {toFaDigits(item.attemptCount)} تلاش جستجو
                </span>
                <span className="page-head-actions">
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => void openDetail(item.id)}
                  >
                    جزئیات و پیگیری
                  </button>
                  {caseActions(item)}
                </span>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="detail-section">
        <div className="page-head">
          <h2>پرونده‌های پیدا نشد</h2>
        </div>
        <div className="loaner-filters">
          <label className="field">
            <span>وضعیت پرونده</span>
            <select
              value={caseState}
              onChange={(e) => setCaseState(e.target.value)}
            >
              <option value="">همه وضعیت‌ها</option>
              <option value="OPEN">باز (جستجو و UTL)</option>
              <option value="SEARCHING">در حال جستجو</option>
              <option value="OVERDUE">جستجوی معوق</option>
              <option value="UTL">UTL — پیدا نشد</option>
              <option value="FOUND">پیدا شد</option>
              <option value="SCRAPPED">اسقاط‌شده از دارایی</option>
            </select>
          </label>
          <label className="field loaner-search">
            <span>جست‌وجو</span>
            <input
              type="search"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="کد، نام، سریال، آخرین محل یا مسئول جستجو…"
            />
          </label>
        </div>
        {filteredCases.length === 0 ? (
          <p className="empty-note">پرونده پیدا نشدی با این فیلتر نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دستگاه</th>
                  <th>وضعیت پرونده</th>
                  <th>آخرین محل و مشاهده</th>
                  <th>گزارش‌دهنده</th>
                  <th>مسئول و مهلت جستجو</th>
                  <th>تلاش</th>
                  <th>عملیات</th>
                </tr>
              </thead>
              <tbody>
                {filteredCases.map((item) => (
                  <tr
                    key={item.id}
                    className={
                      item.overdue || item.state === 'UTL'
                        ? 'contract-row-expired'
                        : undefined
                    }
                  >
                    <td>
                      <button
                        type="button"
                        className="back-link"
                        onClick={() => onOpenEquipment(item.equipmentId)}
                      >
                        {item.equipmentName}
                      </button>
                      <div className="contract-previous">
                        {item.equipmentCode}
                        {item.model ? ` · ${item.model}` : ''}
                        {item.serialNo ? ` · سریال ${item.serialNo}` : ''}
                      </div>
                    </td>
                    <td>
                      <StatusBadge
                        tone={missingStateTone(
                          item.state === 'SEARCHING' && item.overdue
                            ? 'OVERDUE'
                            : item.state,
                        )}
                        label={item.stateLabel}
                      />
                      <div className="contract-previous">{daysText(item)}</div>
                    </td>
                    <td>
                      {item.lastKnownLocationName ?? '—'}
                      <div className="contract-previous">
                        {item.lastSeenDate
                          ? showJalaliDate(item.lastSeenDate)
                          : '—'}
                      </div>
                    </td>
                    <td>
                      {item.reportedByName ?? '—'}
                      <div className="contract-previous">
                        {showJalaliDateTime(item.reportedAt)}
                      </div>
                    </td>
                    <td>
                      {item.searchResponsibleName ?? '—'}
                      <div className="contract-previous">
                        مهلت: {showJalaliDate(item.searchDeadline)}
                      </div>
                    </td>
                    <td>{toFaDigits(item.attemptCount)}</td>
                    <td>
                      <span className="page-head-actions">
                        <button
                          type="button"
                          className="btn btn-outline"
                          onClick={() => void openDetail(item.id)}
                        >
                          جزئیات
                        </button>
                        {caseActions(item)}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="detail-section">
        <div className="page-head">
          <h2>اسقاط و حذف از دارایی</h2>
          {canOperate && (
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => openForm('disposal')}
            >
              درخواست اسقاط تازه
            </button>
          )}
        </div>
        <div className="loaner-filters">
          <label className="field">
            <span>وضعیت درخواست اسقاط</span>
            <select
              value={disposalState}
              onChange={(e) => setDisposalState(e.target.value)}
            >
              <option value="">همه وضعیت‌ها</option>
              <option value="PENDING">در انتظار تأیید</option>
              <option value="APPROVED">تأییدشده</option>
              <option value="REJECTED">ردشده</option>
            </select>
          </label>
        </div>
        {filteredDisposals.length === 0 ? (
          <p className="empty-note">درخواست اسقاطی با این فیلتر نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دستگاه</th>
                  <th>وضعیت درخواست</th>
                  <th>دلیل اسقاط</th>
                  <th>درخواست‌دهنده</th>
                  <th>تصمیم‌گیرنده</th>
                  <th>عملیات</th>
                </tr>
              </thead>
              <tbody>
                {filteredDisposals.map((item) => (
                  <tr
                    key={item.id}
                    className={
                      item.state === 'PENDING'
                        ? 'contract-row-expired'
                        : undefined
                    }
                  >
                    <td>
                      <button
                        type="button"
                        className="back-link"
                        onClick={() => onOpenEquipment(item.equipmentId)}
                      >
                        {item.equipmentName}
                      </button>
                      <div className="contract-previous">
                        {item.equipmentCode}
                        {item.missingCaseId ? ' · از مسیر UTL' : ''}
                      </div>
                    </td>
                    <td>
                      <StatusBadge
                        tone={missingStateTone(item.state)}
                        label={item.stateLabel}
                      />
                    </td>
                    <td>
                      {item.reasonLabel}
                      <div className="contract-previous">{item.reasonNote}</div>
                    </td>
                    <td>
                      {item.requestedByName ?? '—'}
                      <div className="contract-previous">
                        {showJalaliDateTime(item.requestedAt)}
                      </div>
                    </td>
                    <td>
                      {item.decidedByName ?? 'در انتظار تأیید سرپرست'}
                      <div className="contract-previous">
                        {item.decidedAt
                          ? showJalaliDateTime(item.decidedAt)
                          : ''}
                        {item.decisionNote ? ` · ${item.decisionNote}` : ''}
                      </div>
                    </td>
                    <td>
                      {item.state === 'PENDING' && canManage && (
                        <span className="page-head-actions">
                          <button
                            type="button"
                            className="btn"
                            disabled={
                              item.requestedById === currentUserId
                            }
                            title={
                              item.requestedById === currentUserId
                                ? 'درخواست اسقاط خودتان را نمی‌توانید تأیید کنید'
                                : undefined
                            }
                            onClick={() => openForm('approve', undefined, item)}
                          >
                            تأیید اسقاط
                          </button>
                          <button
                            type="button"
                            className="btn btn-outline"
                            disabled={
                              item.requestedById === currentUserId
                            }
                            onClick={() => openForm('reject', undefined, item)}
                          >
                            رد درخواست
                          </button>
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {detail && (
        <Modal
          title={`پرونده پیدا نشد: ${detail.missingCase.equipmentName} (${detail.missingCase.equipmentCode})`}
          onClose={() => setDetail(null)}
        >
          <div className="missing-detail">
            <p>
              <StatusBadge
                tone={missingStateTone(
                  detail.missingCase.state === 'SEARCHING' &&
                    detail.missingCase.overdue
                    ? 'OVERDUE'
                    : detail.missingCase.state,
                )}
                label={detail.missingCase.stateLabel}
              />{' '}
              {daysText(detail.missingCase)}
            </p>
            <dl className="spec-grid">
              <dt>آخرین محل مشاهده</dt>
              <dd>{detail.missingCase.lastKnownLocationName ?? '—'}</dd>
              <dt>تاریخ آخرین مشاهده</dt>
              <dd>
                {detail.missingCase.lastSeenDate
                  ? showJalaliDate(detail.missingCase.lastSeenDate)
                  : '—'}
              </dd>
              <dt>گزارش‌دهنده</dt>
              <dd>
                {detail.missingCase.reportedByName ?? '—'} —{' '}
                {showJalaliDateTime(detail.missingCase.reportedAt)}
              </dd>
              <dt>مسئول جستجو</dt>
              <dd>{detail.missingCase.searchResponsibleName ?? '—'}</dd>
              <dt>مهلت جستجو</dt>
              <dd>{showJalaliDate(detail.missingCase.searchDeadline)}</dd>
              {detail.missingCase.foundAt && (
                <>
                  <dt>پیدا شدن</dt>
                  <dd>
                    {detail.missingCase.foundLocationName ?? '—'} —{' '}
                    {detail.missingCase.foundConditionLabel ?? ''} —{' '}
                    {showJalaliDateTime(detail.missingCase.foundAt)}
                  </dd>
                </>
              )}
              {detail.missingCase.utlAt && (
                <>
                  <dt>تأیید UTL</dt>
                  <dd>
                    {detail.missingCase.utlApprovedByName ?? '—'} —{' '}
                    {showJalaliDateTime(detail.missingCase.utlAt)}
                  </dd>
                </>
              )}
            </dl>
            {detail.missingCase.description && (
              <p>{detail.missingCase.description}</p>
            )}
            {detail.missingCase.utlNote && (
              <p>دلیل تأیید UTL: {detail.missingCase.utlNote}</p>
            )}
            {detail.missingCase.foundNote && (
              <p>توضیح پیدا شدن: {detail.missingCase.foundNote}</p>
            )}
            {caseActions(detail.missingCase)}

            <h3>تلاش‌های جستجو</h3>
            {detail.attempts.length === 0 ? (
              <p className="empty-note">هنوز تلاش جستجویی ثبت نشده است.</p>
            ) : (
              <ul className="contract-expiring-list">
                {detail.attempts.map((attempt) => (
                  <li key={attempt.id} className="contract-expiring-item">
                    <span>
                      <strong>{attempt.methodLabel}</strong> در{' '}
                      {attempt.searchedLocationName ??
                        attempt.searchedPlace ??
                        '—'}{' '}
                      — {attempt.attemptedByName ?? '—'}،{' '}
                      {showJalaliDateTime(attempt.attemptedAt)}
                      <div className="contract-previous">
                        {attempt.resultNote}
                      </div>
                    </span>
                  </li>
                ))}
              </ul>
            )}

            <h3>سابقه پرونده</h3>
            <ul className="contract-expiring-list">
              {detail.history.map((item) => (
                <li key={item.id} className="contract-expiring-item">
                  <span>
                    <strong>{item.eventLabel}</strong> —{' '}
                    {item.actorName ?? '—'}،{' '}
                    {showJalaliDateTime(item.createdAt)}
                    <div className="contract-previous">{item.note}</div>
                  </span>
                </li>
              ))}
            </ul>

            <h3>لاگ هشدار ایمیل/پیامک</h3>
            {detail.noticeLogs.length === 0 ? (
              <p className="empty-note">هشداری برای این پرونده ثبت نشده است.</p>
            ) : (
              <ul className="contract-expiring-list">
                {detail.noticeLogs.map((log) => (
                  <li key={log.id} className="contract-expiring-item">
                    <span>
                      {log.recipientName ?? '—'} —{' '}
                      {log.channel === 'SMS' ? 'پیامک' : 'ایمیل'} —{' '}
                      <StatusBadge
                        tone={notificationTone(log.status)}
                        label={
                          NOTIFICATION_LOG_STATUS_LABELS[log.status] ??
                          log.status
                        }
                      />
                      <div className="contract-previous">{log.message}</div>
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </Modal>
      )}

      {formKind && options && (
        <MissingForm
          kind={formKind}
          options={options}
          missingCase={formCase}
          disposal={formDisposal}
          busy={busy}
          onClose={() => setFormKind(null)}
          onSubmit={(action) => void run(action)}
        />
      )}
    </div>
  );
}

function MissingForm({
  kind,
  options,
  missingCase,
  disposal,
  busy,
  onClose,
  onSubmit,
}: {
  kind: Exclude<FormKind, null>;
  options: MissingOptions;
  missingCase: MissingCase | null;
  disposal: DisposalRecord | null;
  busy: boolean;
  onClose: () => void;
  onSubmit: (action: () => Promise<string>) => void;
}) {
  const today = new Date().toISOString().slice(0, 10);
  const [equipmentId, setEquipmentId] = useState('');
  const [locationId, setLocationId] = useState('');
  const [date, setDate] = useState(today);
  const [deadline, setDeadline] = useState(
    new Date(Date.now() + 7 * 24 * 60 * 60 * 1000)
      .toISOString()
      .slice(0, 10),
  );
  const [userId, setUserId] = useState('');
  const [choice, setChoice] = useState(
    kind === 'attempt'
      ? 'WARD_CHECK'
      : kind === 'found'
        ? 'HEALTHY'
        : kind === 'disposal'
          ? 'END_OF_LIFE'
          : '',
  );
  const [place, setPlace] = useState('');
  const [note, setNote] = useState('');

  const reportable = options.equipment.filter(
    (e) =>
      e.status !== 'SCRAPPED' &&
      e.status !== 'MISSING' &&
      e.status !== 'UNABLE_TO_LOCATE',
  );
  const disposable = options.equipment.filter(
    (e) => e.status !== 'SCRAPPED' && e.status !== 'MISSING',
  );

  const titles: Record<string, string> = {
    report: 'ثبت «دستگاه پیدا نشد»',
    attempt: 'ثبت تلاش جستجو',
    extend: 'تمدید مهلت جستجو',
    found: 'ثبت پیدا شدن دستگاه',
    utl: 'تأیید UTL (Unable To Locate)',
    reopen: 'بازگشایی جستجو از UTL',
    disposal: 'درخواست اسقاط و حذف از دارایی',
    approve: 'تأیید اسقاط و حذف از دارایی',
    reject: 'رد درخواست اسقاط',
  };

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (kind === 'report') {
      onSubmit(async () => {
        const created = await reportMissingEquipment({
          equipmentId: Number(equipmentId),
          lastKnownLocationId: locationId ? Number(locationId) : null,
          lastSeenDate: date || null,
          description: note,
          searchResponsibleUserId: userId ? Number(userId) : null,
          searchDeadline: deadline || null,
        });
        return `پیدا نشدن ${created.equipmentName} (${created.equipmentCode}) ثبت شد؛ مهلت جستجو ${showJalaliDate(created.searchDeadline)} و مسئول جستجو ${created.searchResponsibleName ?? '—'} است.`;
      });
    } else if (kind === 'attempt' && missingCase) {
      onSubmit(async () => {
        await addSearchAttempt(missingCase.id, {
          method: choice,
          searchedLocationId: locationId ? Number(locationId) : null,
          searchedPlace: place || null,
          resultNote: note,
        });
        return `تلاش جستجوی ${missingCase.equipmentCode} ثبت شد.`;
      });
    } else if (kind === 'extend' && missingCase) {
      onSubmit(async () => {
        const updated = await extendSearchDeadline(missingCase.id, {
          searchDeadline: deadline,
          note: note || null,
        });
        return `مهلت جستجوی ${updated.equipmentCode} تا ${showJalaliDate(updated.searchDeadline)} تمدید شد.`;
      });
    } else if (kind === 'found' && missingCase) {
      onSubmit(async () => {
        const updated = await markEquipmentFound(missingCase.id, {
          foundLocationId: Number(locationId),
          foundCondition: choice,
          foundNote: note || null,
        });
        return `${updated.equipmentName} (${updated.equipmentCode}) در ${updated.foundLocationName} پیدا شد؛ وضعیت سلامت «${updated.foundConditionLabel}».`;
      });
    } else if (kind === 'utl' && missingCase) {
      onSubmit(async () => {
        const updated = await markEquipmentUtl(missingCase.id, { note });
        return `${updated.equipmentName} (${updated.equipmentCode}) با تأیید سرپرست UTL شد.`;
      });
    } else if (kind === 'reopen' && missingCase) {
      onSubmit(async () => {
        const updated = await reopenMissingSearch(missingCase.id, {
          searchDeadline: deadline,
          note: note || null,
        });
        return `جستجوی ${updated.equipmentCode} بازگشایی شد؛ مهلت تازه ${showJalaliDate(updated.searchDeadline)} است.`;
      });
    } else if (kind === 'disposal') {
      onSubmit(async () => {
        const created = await requestDisposal({
          equipmentId: Number(equipmentId),
          reason: choice,
          reasonNote: note,
        });
        return `درخواست اسقاط ${created.equipmentName} (${created.equipmentCode}) ثبت شد و در انتظار تأیید سرپرست است.`;
      });
    } else if (kind === 'approve' && disposal) {
      onSubmit(async () => {
        const updated = await approveDisposal(disposal.id, {
          note: note || null,
        });
        return `${updated.equipmentName} (${updated.equipmentCode}) اسقاط و از دارایی حذف شد؛ سابقه‌اش در پرونده دستگاه ماند.`;
      });
    } else if (kind === 'reject' && disposal) {
      onSubmit(async () => {
        const updated = await rejectDisposal(disposal.id, { note });
        return `درخواست اسقاط ${updated.equipmentCode} رد شد.`;
      });
    }
  }

  return (
    <Modal title={titles[kind]} onClose={onClose}>
      <form className="missing-form" onSubmit={handleSubmit}>
        {(kind === 'report' || kind === 'disposal') && (
          <label className="field">
            <span>دستگاه</span>
            <select
              required
              value={equipmentId}
              onChange={(e) => setEquipmentId(e.target.value)}
            >
              <option value="">دستگاه را انتخاب کنید…</option>
              {(kind === 'report' ? reportable : disposable).map((e) => (
                <option key={e.id} value={e.id}>
                  {e.code} — {e.name}
                  {e.locationName ? ` (${e.locationName})` : ''} —{' '}
                  {EQUIPMENT_STATUS_LABELS[
                    e.status as keyof typeof EQUIPMENT_STATUS_LABELS
                  ] ?? e.status}
                </option>
              ))}
            </select>
          </label>
        )}

        {kind === 'report' && (
          <>
            <label className="field">
              <span>آخرین محل مشاهده</span>
              <select
                value={locationId}
                onChange={(e) => setLocationId(e.target.value)}
              >
                <option value="">محل جاری دستگاه</option>
                {options.locations.map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.name}
                  </option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>تاریخ آخرین مشاهده</span>
              <input
                type="date"
                value={date}
                max={today}
                onChange={(e) => setDate(e.target.value)}
              />
            </label>
            <label className="field">
              <span>مسئول جستجو</span>
              <select
                value={userId}
                onChange={(e) => setUserId(e.target.value)}
              >
                <option value="">مسئول دستگاه</option>
                {options.users.map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.fullName}
                    {u.roleName ? ` — ${u.roleName}` : ''}
                  </option>
                ))}
              </select>
            </label>
          </>
        )}

        {(kind === 'report' || kind === 'extend' || kind === 'reopen') && (
          <label className="field">
            <span>مهلت جستجو</span>
            <input
              type="date"
              required
              value={deadline}
              min={today}
              onChange={(e) => setDeadline(e.target.value)}
            />
          </label>
        )}

        {kind === 'attempt' && (
          <>
            <label className="field">
              <span>روش جستجو</span>
              <select
                value={choice}
                onChange={(e) => setChoice(e.target.value)}
              >
                {Object.entries(SEARCH_METHOD_LABELS).map(([key, label]) => (
                  <option key={key} value={key}>
                    {label}
                  </option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>محل جستجو</span>
              <select
                value={locationId}
                onChange={(e) => setLocationId(e.target.value)}
              >
                <option value="">محل را در توضیح بنویسید…</option>
                {options.locations.map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.name}
                  </option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>محل جستجو (اگر در فهرست نیست)</span>
              <input
                type="text"
                value={place}
                onChange={(e) => setPlace(e.target.value)}
                placeholder="مثلاً انبار اسقاط و پارکینگ اورژانس"
              />
            </label>
          </>
        )}

        {kind === 'found' && (
          <>
            <label className="field">
              <span>محل پیدا شدن</span>
              <select
                required
                value={locationId}
                onChange={(e) => setLocationId(e.target.value)}
              >
                <option value="">محل پیدا شدن را انتخاب کنید…</option>
                {options.locations.map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.name}
                  </option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>وضعیت سلامت هنگام پیدا شدن</span>
              <select
                value={choice}
                onChange={(e) => setChoice(e.target.value)}
              >
                {Object.entries(FOUND_CONDITION_LABELS).map(
                  ([key, label]) => (
                    <option key={key} value={key}>
                      {label}
                    </option>
                  ),
                )}
              </select>
            </label>
            <p className="field-hint">
              فقط دستگاه سالم به سرویس برمی‌گردد؛ بقیه خارج از سرویس و در
              تعمیر می‌مانند.
            </p>
          </>
        )}

        {kind === 'disposal' && (
          <label className="field">
            <span>دلیل اسقاط</span>
            <select
              value={choice}
              onChange={(e) => setChoice(e.target.value)}
            >
              {Object.entries(DISPOSAL_REASON_LABELS).map(([key, label]) => (
                <option key={key} value={key}>
                  {label}
                </option>
              ))}
            </select>
          </label>
        )}

        {kind === 'utl' && missingCase && (
          <p className="field-hint">
            مهلت جستجو {showJalaliDate(missingCase.searchDeadline)} تمام
            شده و {toFaDigits(missingCase.attemptCount)} تلاش جستجو ثبت
            شده است. با تأیید شما دستگاه UTL می‌شود و هشدارش در داشبورد
            می‌ماند تا پیدا شود یا اسقاط شود.
          </p>
        )}
        {kind === 'approve' && disposal && (
          <p className="field-hint">
            {disposal.equipmentName} ({disposal.equipmentCode}) با دلیل «
            {disposal.reasonLabel}» از دارایی حذف می‌شود؛ سابقه دستگاه و
            پرونده پیدا نشدش پاک نمی‌شود و برنامه‌های PM آن غیرفعال
            می‌شوند.
          </p>
        )}

        <label className="field">
          <span>
            {kind === 'report'
              ? 'شرح پیدا نشدن (آخرین بار کجا و چه زمانی دیده شد؟)'
              : kind === 'attempt'
                ? 'نتیجه این تلاش جستجو'
                : kind === 'utl'
                  ? 'دلیل تأیید UTL'
                  : kind === 'disposal'
                    ? 'شرح دلیل اسقاط'
                    : kind === 'reject'
                      ? 'دلیل رد درخواست اسقاط'
                      : 'توضیح'}
          </span>
          <textarea
            required={
              kind === 'report' ||
              kind === 'attempt' ||
              kind === 'utl' ||
              kind === 'disposal' ||
              kind === 'reject'
            }
            value={note}
            onChange={(e) => setNote(e.target.value)}
            rows={4}
          />
        </label>

        <div className="page-head-actions">
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {titles[kind]}
          </button>
          <button
            type="button"
            className="btn btn-outline"
            onClick={onClose}
            disabled={busy}
          >
            انصراف
          </button>
        </div>
      </form>
    </Modal>
  );
}
