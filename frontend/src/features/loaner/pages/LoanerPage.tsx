import { useCallback, useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  createEquipmentTransfer,
  deliverLoaner,
  downloadLoanerReportExcel,
  extendLoanerReturn,
  getLoanerAssignment,
  getLoanerOptions,
  getLoanerReport,
  listEquipmentTransfers,
  listLoanerAssignments,
  listLoanerPool,
  notifyLoanerReturn,
  registerLoaner,
  removeLoanerFromPool,
  returnLoaner,
} from '@/features/loaner/api.ts';
import type {
  EquipmentTransfer,
  LoanerAssignment,
  LoanerAssignmentDetail,
  LoanerOptions,
  LoanerPoolItem,
  LoanerReport,
} from '@/features/loaner/types.ts';
import { NOTIFICATION_LOG_STATUS_LABELS } from '@/features/admin/labels.ts';
import {
  LOANER_ASSIGNMENT_STATE_LABELS,
  LOANER_RETURN_CONDITION_LABELS,
  LOANER_STATE_LABELS,
  TRANSFER_REASON_LABELS,
} from '@/features/loaner/labels.ts';
import { showJalaliDate, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import Modal from '@/shared/components/Modal.tsx';
import SignaturePad from '@/shared/components/SignaturePad.tsx';
import Icon from '@/shared/components/icons.tsx';
import { errorText } from '@/shared/lib/errors.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { loanerStateTone, notificationTone } from '@/shared/lib/status.ts';

interface LoanerPageProps {
  canManage: boolean;
  canOperate: boolean;
  focusAssignmentId?: number | null;
  onOpenEquipment: (id: number) => void;
}


function daysText(assignment: LoanerAssignment): string {
  if (assignment.state === 'RETURNED') {
    return assignment.durationDays == null
      ? ''
      : `${toFaDigits(assignment.durationDays)} روز در بخش بود`;
  }
  if (assignment.daysLeft == null) return '';
  if (assignment.daysLeft < 0) {
    return `${toFaDigits(-assignment.daysLeft)} روز معوق`;
  }
  if (assignment.daysLeft === 0) return 'برگشت امروز';
  if (assignment.daysLeft === 1) return 'برگشت فردا';
  return `${toFaDigits(assignment.daysLeft)} روز تا برگشت`;
}

type FormKind =
  | 'register'
  | 'deliver'
  | 'return'
  | 'extend'
  | 'transfer'
  | null;

/**
 * صفحه مدیریت دستگاه جایگزین و جابه‌جایی بین بخش‌ها (گام ۱۱):
 * استخر جایگزین با وضعیت موجود/در استفاده، تحویل به بخش هنگام تعمیر
 * با تحویل‌گیرنده و امضا و برگشت با وضعیت سلامت، بخش معوق‌ها و
 * هشدار برگشت، جابه‌جایی با دلیل و مبدأ/مقصد و مسئول، فیلتر و
 * گزارش اکسل.
 */
export default function LoanerPage({
  canManage,
  canOperate,
  focusAssignmentId,
  onOpenEquipment,
}: LoanerPageProps) {
  const [report, setReport] = useState<LoanerReport | null>(null);
  const [pool, setPool] = useState<LoanerPoolItem[]>([]);
  const [assignments, setAssignments] = useState<LoanerAssignment[]>([]);
  const [transfers, setTransfers] = useState<EquipmentTransfer[]>([]);
  const [options, setOptions] = useState<LoanerOptions | null>(null);
  const [detail, setDetail] = useState<LoanerAssignmentDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [poolState, setPoolState] = useState('');
  const [assignmentState, setAssignmentState] = useState('');
  const [transferReason, setTransferReason] = useState('');
  const [query, setQuery] = useState('');
  const [formKind, setFormKind] = useState<FormKind>(null);
  const [formAssignment, setFormAssignment] =
    useState<LoanerAssignment | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [reportData, poolData, assignmentData, transferData, optionsData] =
        await Promise.all([
          getLoanerReport(),
          listLoanerPool(),
          listLoanerAssignments(),
          listEquipmentTransfers(),
          getLoanerOptions(),
        ]);
      setReport(reportData);
      setPool(poolData);
      setAssignments(assignmentData);
      setTransfers(transferData);
      setOptions(optionsData);
    } catch (err) {
      setError(errorText(err, 'دریافت جایگزین‌ها و جابه‌جایی‌ها ممکن نشد.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const openDetail = useCallback(async (assignmentId: number) => {
    setError(null);
    try {
      setDetail(await getLoanerAssignment(assignmentId));
    } catch (err) {
      setError(errorText(err, 'دریافت جزئیات تحویل جایگزین ممکن نشد.'));
    }
  }, []);

  // کلیک روی اعلان هشدار برگشت در زنگوله، همان تحویل را باز می‌کند.
  useEffect(() => {
    if (focusAssignmentId) void openDetail(focusAssignmentId);
  }, [focusAssignmentId, openDetail]);

  const filteredPool = useMemo(() => {
    const q = query.trim().toLowerCase();
    return pool.filter(
      (item) =>
        (!poolState || item.state === poolState) &&
        (!q ||
          item.equipmentCode.toLowerCase().includes(q) ||
          item.equipmentName.includes(query.trim()) ||
          (item.departmentName ?? '').includes(query.trim())),
    );
  }, [pool, poolState, query]);

  const filteredAssignments = useMemo(() => {
    const q = query.trim().toLowerCase();
    return assignments.filter(
      (item) =>
        (!assignmentState ||
          item.state === assignmentState ||
          (assignmentState === 'OPEN' && item.state !== 'RETURNED')) &&
        (!q ||
          item.loanerEquipmentCode.toLowerCase().includes(q) ||
          item.brokenEquipmentCode.toLowerCase().includes(q) ||
          item.loanerEquipmentName.includes(query.trim()) ||
          item.brokenEquipmentName.includes(query.trim()) ||
          (item.departmentName ?? '').includes(query.trim()) ||
          (item.receiverName ?? '').includes(query.trim())),
    );
  }, [assignments, assignmentState, query]);

  const filteredTransfers = useMemo(() => {
    const q = query.trim().toLowerCase();
    return transfers.filter(
      (item) =>
        (!transferReason || item.reason === transferReason) &&
        (!q ||
          item.equipmentCode.toLowerCase().includes(q) ||
          item.equipmentName.includes(query.trim()) ||
          (item.fromLocationName ?? '').includes(query.trim()) ||
          item.toLocationName.includes(query.trim()) ||
          (item.responsibleUserName ?? '').includes(query.trim())),
    );
  }, [transfers, transferReason, query]);

  async function run(action: () => Promise<string>) {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      setMessage(await action());
      await load();
      if (detail) await openDetail(detail.assignment.id);
    } catch (err) {
      setError(errorText(err, 'انجام عملیات ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  function openForm(kind: FormKind, assignment?: LoanerAssignment) {
    setFormAssignment(assignment ?? null);
    setFormKind(kind);
  }

  return (
    <div className="loaner-page">
      <div className="page-head">
        <div>
          <h1>دستگاه جایگزین و جابه‌جایی بین بخش‌ها</h1>
          <p className="page-subtitle">
            استخر دستگاه جایگزین با وضعیت موجود و در استفاده؛ تحویل جایگزین
            به بخش هنگام تعمیر دستگاه اصلی با تاریخ، تحویل‌گیرنده و امضا و
            برگشت با وضعیت سلامت؛ هشدار جایگزین برگشت‌نشده و معوق؛ و
            جابه‌جایی دستگاه بین بخش‌ها با دلیل، مبدأ و مقصد، مسئول و سابقه
            کامل در پرونده دستگاه.
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              void run(async () => {
                await downloadLoanerReportExcel();
                return 'گزارش اکسل جایگزین و جابه‌جایی دانلود شد.';
              })
            }
          >
            دانلود گزارش اکسل
          </button>
          {canOperate && (
            <button
              type="button"
              className="btn btn-primary"
              disabled={busy}
              onClick={() => openForm('deliver')}
            >
              تحویل دستگاه جایگزین به بخش
            </button>
          )}
        </div>
      </div>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
        </div>
      )}
      {message && (
        <div className="success-box" role="status">
          <p>{message}</p>
        </div>
      )}

      {report && (
        <section className="stats-strip" aria-label="خلاصه جایگزین و جابه‌جایی">
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.poolTotal)}</span>
            <span className="stat-label">دستگاه استخر جایگزین</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.available)}</span>
            <span className="stat-label">جایگزین موجود</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.inUse)}</span>
            <span className="stat-label">جایگزین در استفاده</span>
          </div>
          <div
            className={`stat-card${report.outOfService > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.outOfService)}
            </span>
            <span className="stat-label">جایگزین خارج از سرویس</span>
          </div>
          <div
            className={`stat-card${report.overdueAssignments > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.overdueAssignments)}
            </span>
            <span className="stat-label">برگشت معوق (برگشت‌نشده)</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.dueInOneDay)}
            </span>
            <span className="stat-label">برگشت امروز یا فردا</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.transfersTotal)}
            </span>
            <span className="stat-label">جابه‌جایی ثبت‌شده</span>
          </div>
        </section>
      )}

      {report && report.overdueList.length > 0 && (
        <section className="detail-section">
          <h2>
            <Icon name="alert" className="status-badge-icon" /> جایگزین‌های
            معوق — برگشت‌نشده
          </h2>
          <ul className="contract-expiring-list">
            {report.overdueList.map((item) => (
              <li
                key={item.id}
                className="contract-expiring-item contract-expiring-overdue"
              >
                <span>
                  <strong>
                    {item.loanerEquipmentName} ({item.loanerEquipmentCode})
                  </strong>{' '}
                  جایگزین {item.brokenEquipmentName} (
                  {item.brokenEquipmentCode}) در {item.departmentName} است؛
                  برگشت مورد انتظار{' '}
                  {item.expectedReturnDate
                    ? showJalaliDate(item.expectedReturnDate)
                    : '—'}{' '}
                  بوده و {daysText(item)} است. تحویل‌گیرنده:{' '}
                  {item.receiverName ?? '—'}
                </span>
                <span className="page-head-actions">
                  {canManage && (
                    <button
                      type="button"
                      className="btn btn-outline"
                      disabled={busy}
                      onClick={() =>
                        void run(async () => {
                          const result = await notifyLoanerReturn(item.id);
                          return `هشدار برگشت ${item.loanerEquipmentCode} فرستاده شد: ${toFaDigits(result.notice.inAppCreated)} اعلان داخل برنامه و ${toFaDigits(result.notice.logsCreated)} لاگ ایمیل/پیامک.`;
                        })
                      }
                    >
                      ارسال هشدار برگشت
                    </button>
                  )}
                  {canOperate && (
                    <button
                      type="button"
                      className="btn"
                      disabled={busy}
                      onClick={() => openForm('return', item)}
                    >
                      ثبت برگشت
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-outline"
                    disabled={busy}
                    onClick={() => void openDetail(item.id)}
                  >
                    جزئیات
                  </button>
                </span>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="detail-section">
        <div className="page-head">
          <h2>استخر دستگاه جایگزین</h2>
          {canManage && (
            <button
              type="button"
              className="btn btn-outline"
              disabled={busy}
              onClick={() => openForm('register')}
            >
              ثبت دستگاه در استخر جایگزین
            </button>
          )}
        </div>
        <div className="loaner-filters">
          <label className="field">
            وضعیت استخر
            <select
              value={poolState}
              onChange={(e) => setPoolState(e.target.value)}
            >
              <option value="">همه وضعیت‌ها</option>
              {Object.entries(LOANER_STATE_LABELS).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <label className="field loaner-search">
            جست‌وجو در جایگزین، تحویل و جابه‌جایی
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="کد یا نام دستگاه، بخش، تحویل‌گیرنده…"
            />
          </label>
        </div>
        {loading ? (
          <p className="empty-note">در حال دریافت استخر جایگزین…</p>
        ) : filteredPool.length === 0 ? (
          <p className="empty-note">دستگاه جایگزینی با این فیلتر نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دستگاه جایگزین</th>
                  <th>وضعیت</th>
                  <th>محل جاری / استقرار اصلی</th>
                  <th>جایگزین دستگاه اصلی</th>
                  <th>بخش و تحویل‌گیرنده</th>
                  <th>برگشت مورد انتظار</th>
                  <th>کل تحویل‌ها</th>
                  <th>عملیات</th>
                </tr>
              </thead>
              <tbody>
                {filteredPool.map((item) => (
                  <tr
                    key={item.equipmentId}
                    className={item.overdue ? 'contract-row-expired' : undefined}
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
                        {item.categoryName ? ` · ${item.categoryName}` : ''}
                      </div>
                    </td>
                    <td>
                      <StatusBadge
                        tone={loanerStateTone(item.overdue ? 'OVERDUE' : item.state)}
                        icon="swap"
                        label={item.overdue ? 'معوق — برگشت‌نشده' : item.stateLabel}
                      />
                    </td>
                    <td>
                      {item.currentLocationName ?? '—'}
                      <div className="contract-previous">
                        استقرار اصلی: {item.homeLocationName ?? '—'}
                      </div>
                    </td>
                    <td>
                      {item.loanerForEquipmentCode
                        ? `${item.loanerForEquipmentName} (${item.loanerForEquipmentCode})`
                        : '—'}
                    </td>
                    <td>
                      {item.departmentName ?? '—'}
                      {item.receiverName && (
                        <div className="contract-previous">
                          {item.receiverName}
                        </div>
                      )}
                    </td>
                    <td>
                      {item.expectedReturnDate
                        ? showJalaliDate(item.expectedReturnDate)
                        : '—'}
                      {item.daysLeft != null && (
                        <div
                          className={
                            item.overdue
                              ? 'overdue-tag'
                              : 'contract-previous'
                          }
                        >
                          {item.daysLeft < 0
                            ? `${toFaDigits(-item.daysLeft)} روز معوق`
                            : item.daysLeft === 0
                              ? 'برگشت امروز'
                              : `${toFaDigits(item.daysLeft)} روز مانده`}
                        </div>
                      )}
                    </td>
                    <td>{toFaDigits(item.totalAssignments)}</td>
                    <td>
                      {canManage && item.state !== 'IN_USE' && (
                        <button
                          type="button"
                          className="btn btn-outline"
                          disabled={busy}
                          onClick={() =>
                            void run(async () => {
                              await removeLoanerFromPool(item.equipmentId);
                              return `دستگاه ${item.equipmentCode} از استخر جایگزین خارج شد.`;
                            })
                          }
                        >
                          خروج از استخر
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

      <section className="detail-section">
        <div className="page-head">
          <h2>تحویل‌های دستگاه جایگزین</h2>
          {canOperate && (
            <button
              type="button"
              className="btn btn-outline"
              disabled={busy}
              onClick={() => openForm('deliver')}
            >
              تحویل تازه
            </button>
          )}
        </div>
        <div className="loaner-filters">
          <label className="field">
            وضعیت تحویل
            <select
              value={assignmentState}
              onChange={(e) => setAssignmentState(e.target.value)}
            >
              <option value="">همه تحویل‌ها</option>
              <option value="OPEN">باز (برگشت‌نشده)</option>
              {Object.entries(LOANER_ASSIGNMENT_STATE_LABELS).map(
                ([value, label]) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ),
              )}
            </select>
          </label>
        </div>
        {loading ? (
          <p className="empty-note">در حال دریافت تحویل‌ها…</p>
        ) : filteredAssignments.length === 0 ? (
          <p className="empty-note">تحویلی با این فیلتر نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دستگاه جایگزین</th>
                  <th>دستگاه اصلی</th>
                  <th>بخش</th>
                  <th>تحویل</th>
                  <th>برگشت مورد انتظار</th>
                  <th>وضعیت</th>
                  <th>تحویل‌گیرنده</th>
                  <th>برگشت و سلامت</th>
                  <th>عملیات</th>
                </tr>
              </thead>
              <tbody>
                {filteredAssignments.map((item) => (
                  <tr
                    key={item.id}
                    className={item.overdue ? 'contract-row-expired' : undefined}
                  >
                    <td>
                      <button
                        type="button"
                        className="back-link"
                        onClick={() => onOpenEquipment(item.loanerEquipmentId)}
                      >
                        {item.loanerEquipmentName}
                      </button>
                      <div className="contract-previous">
                        {item.loanerEquipmentCode}
                      </div>
                    </td>
                    <td>
                      <button
                        type="button"
                        className="back-link"
                        onClick={() => onOpenEquipment(item.brokenEquipmentId)}
                      >
                        {item.brokenEquipmentName}
                      </button>
                      <div className="contract-previous">
                        {item.brokenEquipmentCode}
                        {item.workOrderNo ? ` · ${item.workOrderNo}` : ''}
                      </div>
                    </td>
                    <td>{item.departmentName ?? '—'}</td>
                    <td>{showJalaliDateTime(item.assignedAt)}</td>
                    <td>
                      {item.expectedReturnDate
                        ? showJalaliDate(item.expectedReturnDate)
                        : '—'}
                      <div
                        className={
                          item.overdue
                            ? 'overdue-tag'
                            : 'contract-previous'
                        }
                      >
                        {daysText(item)}
                      </div>
                    </td>
                    <td>
                      <StatusBadge
                        tone={loanerStateTone(item.state)}
                        icon="swap"
                        label={item.stateLabel}
                      />
                    </td>
                    <td>{item.receiverName ?? '—'}</td>
                    <td>
                      {item.returnedAt ? (
                        <>
                          {showJalaliDateTime(item.returnedAt)}
                          <div className="contract-previous">
                            {item.returnConditionLabel ?? ''}
                          </div>
                        </>
                      ) : (
                        'برگشت‌نشده'
                      )}
                    </td>
                    <td>
                      <span className="page-head-actions">
                        <button
                          type="button"
                          className="btn btn-outline"
                          disabled={busy}
                          onClick={() => void openDetail(item.id)}
                        >
                          جزئیات
                        </button>
                        {item.state !== 'RETURNED' && canOperate && (
                          <>
                            <button
                              type="button"
                              className="btn"
                              disabled={busy}
                              onClick={() => openForm('return', item)}
                            >
                              ثبت برگشت
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline"
                              disabled={busy}
                              onClick={() => openForm('extend', item)}
                            >
                              تمدید برگشت
                            </button>
                          </>
                        )}
                        {item.state !== 'RETURNED' && canManage && (
                          <button
                            type="button"
                            className="btn btn-outline"
                            disabled={busy}
                            onClick={() =>
                              void run(async () => {
                                const result = await notifyLoanerReturn(
                                  item.id,
                                );
                                return `هشدار برگشت ${item.loanerEquipmentCode} فرستاده شد: ${toFaDigits(result.notice.inAppCreated)} اعلان داخل برنامه و ${toFaDigits(result.notice.logsCreated)} لاگ ایمیل/پیامک.`;
                              })
                            }
                          >
                            ارسال هشدار
                          </button>
                        )}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {detail && (
        <LoanerDetailSection
          detail={detail}
          onOpenEquipment={onOpenEquipment}
          onClose={() => setDetail(null)}
        />
      )}

      <section className="detail-section">
        <div className="page-head">
          <h2>جابه‌جایی دستگاه بین بخش‌ها</h2>
          {canOperate && (
            <button
              type="button"
              className="btn btn-outline"
              disabled={busy}
              onClick={() => openForm('transfer')}
            >
              ثبت جابه‌جایی تازه
            </button>
          )}
        </div>
        <div className="loaner-filters">
          <label className="field">
            دلیل جابه‌جایی
            <select
              value={transferReason}
              onChange={(e) => setTransferReason(e.target.value)}
            >
              <option value="">همه دلیل‌ها</option>
              {Object.entries(TRANSFER_REASON_LABELS).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </label>
        </div>
        {loading ? (
          <p className="empty-note">در حال دریافت جابه‌جایی‌ها…</p>
        ) : filteredTransfers.length === 0 ? (
          <p className="empty-note">جابه‌جایی‌ای با این فیلتر نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>تاریخ</th>
                  <th>دستگاه</th>
                  <th>مبدأ</th>
                  <th>مقصد</th>
                  <th>دلیل</th>
                  <th>مسئول جابه‌جایی</th>
                  <th>تحویل‌گیرنده</th>
                  <th>توضیح</th>
                </tr>
              </thead>
              <tbody>
                {filteredTransfers.map((item) => (
                  <tr key={item.id}>
                    <td>{showJalaliDateTime(item.transferredAt)}</td>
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
                      </div>
                    </td>
                    <td>{item.fromLocationName ?? '—'}</td>
                    <td>{item.toLocationName}</td>
                    <td>{item.reasonLabel}</td>
                    <td>{item.responsibleUserName ?? '—'}</td>
                    <td>{item.receiverName ?? '—'}</td>
                    <td>{item.reasonNote ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {formKind && options && (
        <LoanerFormModal
          kind={formKind}
          options={options}
          assignment={formAssignment}
          onClose={() => setFormKind(null)}
          onSaved={(msg) => {
            setFormKind(null);
            setMessage(msg);
            setError(null);
            void load();
            if (detail) void openDetail(detail.assignment.id);
          }}
        />
      )}
    </div>
  );
}

// ---------- جزئیات یک تحویل جایگزین ----------

function LoanerDetailSection({
  detail,
  onOpenEquipment,
  onClose,
}: {
  detail: LoanerAssignmentDetail;
  onOpenEquipment: (id: number) => void;
  onClose: () => void;
}) {
  const a = detail.assignment;
  return (
    <section className="detail-section" id="loaner-detail">
      <div className="page-head">
        <div>
          <h2>
            تحویل {a.loanerEquipmentName} ({a.loanerEquipmentCode}) به{' '}
            {a.departmentName ?? 'بخش'}
          </h2>
          <p className="page-subtitle">
            جایگزین {a.brokenEquipmentName} ({a.brokenEquipmentCode})
            {a.workOrderNo ? ` · دستور کار ${a.workOrderNo}` : ''} ·{' '}
            <StatusBadge
              tone={loanerStateTone(a.state)}
              icon="swap"
              label={a.stateLabel}
            />
            {daysText(a)}
          </p>
        </div>
        <button type="button" className="btn btn-outline" onClick={onClose}>
          بستن جزئیات
        </button>
      </div>
      <dl className="spec-grid">
        <dt>تاریخ تحویل</dt>
        <dd>{showJalaliDateTime(a.assignedAt)}</dd>
        <dt>تحویل‌دهنده</dt>
        <dd>{a.deliveredByName ?? '—'}</dd>
        <dt>تحویل‌گیرنده بخش</dt>
        <dd>{a.receiverName ?? '—'}</dd>
        <dt>برگشت مورد انتظار</dt>
        <dd>
          {a.expectedReturnDate
            ? showJalaliDate(a.expectedReturnDate)
            : '—'}
        </dd>
        <dt>توضیح تحویل</dt>
        <dd>{a.handoverNote ?? '—'}</dd>
        <dt>تاریخ برگشت</dt>
        <dd>{a.returnedAt ? showJalaliDateTime(a.returnedAt) : 'برگشت‌نشده'}</dd>
        <dt>وضعیت سلامت برگشت</dt>
        <dd>{a.returnConditionLabel ?? '—'}</dd>
        <dt>تحویل‌گیرنده برگشت</dt>
        <dd>{a.returnReceiverName ?? '—'}</dd>
        <dt>توضیح برگشت</dt>
        <dd>{a.returnNote ?? '—'}</dd>
      </dl>
      <div className="loaner-filters">
        {a.receiverSignature && (
          <div>
            <p className="field-hint">امضای تحویل‌گیرنده بخش</p>
            <img
              className="loaner-signature loaner-detail-signature"
              src={a.receiverSignature}
              alt={`امضای ${a.receiverName ?? 'تحویل‌گیرنده بخش'}`}
            />
          </div>
        )}
        {a.returnSignature && (
          <div>
            <p className="field-hint">امضای تحویل‌گیرنده برگشت</p>
            <img
              className="loaner-signature loaner-detail-signature"
              src={a.returnSignature}
              alt="امضای تحویل‌گیرنده برگشت"
            />
          </div>
        )}
      </div>
      <div className="page-head-actions">
        <button
          type="button"
          className="btn btn-outline"
          onClick={() => onOpenEquipment(a.loanerEquipmentId)}
        >
          پرونده دستگاه جایگزین
        </button>
        <button
          type="button"
          className="btn btn-outline"
          onClick={() => onOpenEquipment(a.brokenEquipmentId)}
        >
          پرونده دستگاه اصلی
        </button>
      </div>
      <h3>لاگ هشدار برگشت</h3>
      {detail.noticeLogs.length === 0 ? (
        <p className="empty-note">هنوز هشداری برای این تحویل فرستاده نشده است.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>تاریخ</th>
                <th>گیرنده</th>
                <th>کانال</th>
                <th>وضعیت</th>
                <th>متن هشدار</th>
              </tr>
            </thead>
            <tbody>
              {detail.noticeLogs.map((log) => (
                <tr key={log.id}>
                  <td>
                    {log.createdAt ? showJalaliDateTime(log.createdAt) : '—'}
                  </td>
                  <td>
                    {log.recipientName ?? '—'}
                    <div className="contract-previous">
                      {log.destination ?? ''}
                    </div>
                  </td>
                  <td>{log.channel === 'SMS' ? 'پیامک' : 'ایمیل'}</td>
                  <td>
                    <StatusBadge
                      tone={notificationTone(log.status)}
                      label={NOTIFICATION_LOG_STATUS_LABELS[log.status] ?? log.status}
                    />
                  </td>
                  <td>{log.message ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

// ---------- فرم‌های استخر، تحویل، برگشت، تمدید و جابه‌جایی ----------

function LoanerFormModal({
  kind,
  options,
  assignment,
  onClose,
  onSaved,
}: {
  kind: Exclude<FormKind, null>;
  options: LoanerOptions;
  assignment: LoanerAssignment | null;
  onClose: () => void;
  onSaved: (message: string) => void;
}) {
  const [busy, setBusy] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [equipmentId, setEquipmentId] = useState('');
  const [brokenId, setBrokenId] = useState('');
  const [loanerId, setLoanerId] = useState('');
  const [workOrderId, setWorkOrderId] = useState('');
  const [locationId, setLocationId] = useState('');
  const [expectedReturn, setExpectedReturn] = useState('');
  const [receiverUserId, setReceiverUserId] = useState('');
  const [receiverName, setReceiverName] = useState('');
  const [signature, setSignature] = useState<string | null>(null);
  const [note, setNote] = useState('');
  const [returnCondition, setReturnCondition] = useState('HEALTHY');
  const [reason, setReason] = useState('NEED_IN_WARD');
  const [responsibleUserId, setResponsibleUserId] = useState('');

  const titles: Record<Exclude<FormKind, null>, string> = {
    register: 'ثبت دستگاه در استخر جایگزین',
    deliver: 'تحویل دستگاه جایگزین به بخش',
    return: 'ثبت برگشت دستگاه جایگزین',
    extend: 'تمدید برگشت دستگاه جایگزین',
    transfer: 'ثبت جابه‌جایی دستگاه بین بخش‌ها',
  };

  const availableLoaners = options.equipment.filter(
    (e) => e.loaner && e.loanerState === 'AVAILABLE',
  );
  const brokenCandidates = options.equipment.filter(
    (e) => e.status !== 'SCRAPPED',
  );
  const registerCandidates = options.equipment.filter(
    (e) => !e.loaner && e.status !== 'SCRAPPED',
  );
  const workOrdersForBroken = options.workOrders.filter(
    (w) => !brokenId || w.equipmentId === Number(brokenId),
  );

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setFormError(null);
    try {
      if (kind === 'register') {
        if (!equipmentId || !locationId) {
          throw new Error('دستگاه و محل استقرار اصلی را انتخاب کنید.');
        }
        const item = await registerLoaner({
          equipmentId: Number(equipmentId),
          homeLocationId: Number(locationId),
        });
        onSaved(
          `دستگاه ${item.equipmentName} (${item.equipmentCode}) در استخر جایگزین ثبت شد.`,
        );
      } else if (kind === 'deliver') {
        if (!brokenId || !loanerId || !locationId || !expectedReturn) {
          throw new Error(
            'دستگاه اصلی، دستگاه جایگزین، بخش و تاریخ برگشت را مشخص کنید.',
          );
        }
        if (!receiverName.trim()) {
          throw new Error('نام تحویل‌گیرنده بخش الزامی است.');
        }
        if (!signature) {
          throw new Error(
            'امضای دستی تحویل‌گیرنده بخش الزامی است؛ روی کادر امضا امضا کنید.',
          );
        }
        const item = await deliverLoaner({
          brokenEquipmentId: Number(brokenId),
          loanerEquipmentId: Number(loanerId),
          workOrderId: workOrderId ? Number(workOrderId) : null,
          departmentLocationId: Number(locationId),
          expectedReturnDate: expectedReturn,
          receiverUserId: receiverUserId ? Number(receiverUserId) : null,
          receiverName: receiverName.trim(),
          receiverSignature: signature,
          handoverNote: note.trim() || null,
        });
        onSaved(
          `دستگاه جایگزین ${item.loanerEquipmentCode} به ${item.departmentName} تحویل شد؛ برگشت مورد انتظار ${showJalaliDate(item.expectedReturnDate)}.`,
        );
      } else if (kind === 'return') {
        if (!assignment) throw new Error('تحویل جایگزین مشخص نیست.');
        if (!receiverName.trim()) {
          throw new Error('نام تحویل‌گیرنده برگشت الزامی است.');
        }
        if (!signature) {
          throw new Error(
            'امضای دستی تحویل‌گیرنده برگشت الزامی است؛ روی کادر امضا امضا کنید.',
          );
        }
        const item = await returnLoaner(assignment.id, {
          returnCondition,
          returnReceiverName: receiverName.trim(),
          returnSignature: signature,
          returnNote: note.trim() || null,
        });
        onSaved(
          `برگشت دستگاه جایگزین ${item.loanerEquipmentCode} با وضعیت «${item.returnConditionLabel}» ثبت شد.`,
        );
      } else if (kind === 'extend') {
        if (!assignment) throw new Error('تحویل جایگزین مشخص نیست.');
        if (!expectedReturn) {
          throw new Error('تاریخ برگشت تازه را مشخص کنید.');
        }
        const item = await extendLoanerReturn(assignment.id, {
          expectedReturnDate: expectedReturn,
          note: note.trim() || null,
        });
        onSaved(
          `برگشت دستگاه جایگزین ${item.loanerEquipmentCode} تا ${showJalaliDate(item.expectedReturnDate)} تمدید شد.`,
        );
      } else {
        if (!equipmentId || !locationId) {
          throw new Error('دستگاه و بخش مقصد را انتخاب کنید.');
        }
        const item = await createEquipmentTransfer({
          equipmentId: Number(equipmentId),
          toLocationId: Number(locationId),
          reason,
          reasonNote: note.trim() || null,
          responsibleUserId: responsibleUserId
            ? Number(responsibleUserId)
            : null,
          receiverName: receiverName.trim() || null,
        });
        onSaved(
          `جابه‌جایی ${item.equipmentName} (${item.equipmentCode}) از ${item.fromLocationName ?? '—'} به ${item.toLocationName} ثبت شد.`,
        );
      }
    } catch (err) {
      setFormError(errorText(err, 'ثبت ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title={titles[kind]} onClose={onClose} wide={kind === 'deliver'}>
      <form onSubmit={(e) => void submit(e)}>
        {formError && (
          <div className="error-box" role="alert">
            <p>{formError}</p>
          </div>
        )}
        {(kind === 'return' || kind === 'extend') && assignment && (
          <p className="field-hint">
            {assignment.loanerEquipmentName} (
            {assignment.loanerEquipmentCode}) جایگزین{' '}
            {assignment.brokenEquipmentName} ({assignment.brokenEquipmentCode}
            ) در {assignment.departmentName} است؛ برگشت مورد انتظار فعلی{' '}
            {assignment.expectedReturnDate
              ? showJalaliDate(assignment.expectedReturnDate)
              : '—'}{' '}
            ({daysText(assignment)}).
          </p>
        )}
        <div className="loaner-form-grid">
          {kind === 'register' && (
            <>
              <label className="field">
                دستگاه
                <select
                  value={equipmentId}
                  onChange={(e) => setEquipmentId(e.target.value)}
                  required
                >
                  <option value="">انتخاب کنید…</option>
                  {registerCandidates.map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.name} ({e.code}){e.locationName ? ` — ${e.locationName}` : ''}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                محل استقرار اصلی استخر
                <select
                  value={locationId}
                  onChange={(e) => setLocationId(e.target.value)}
                  required
                >
                  <option value="">انتخاب کنید…</option>
                  {options.locations.map((l) => (
                    <option key={l.id} value={l.id}>
                      {l.name}
                    </option>
                  ))}
                </select>
              </label>
              <p className="field-hint">
                با ثبت در استخر، دستگاه به محل استقرار اصلی می‌رود و وضعیتش
                «جایگزین موجود» می‌شود؛ جابه‌جایی آن هم در سابقه دستگاه
                می‌ماند.
              </p>
            </>
          )}

          {kind === 'deliver' && (
            <>
              <label className="field">
                دستگاه اصلی در حال تعمیر
                <select
                  value={brokenId}
                  onChange={(e) => {
                    setBrokenId(e.target.value);
                    setWorkOrderId('');
                  }}
                  required
                >
                  <option value="">انتخاب کنید…</option>
                  {brokenCandidates.map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.name} ({e.code}){e.locationName ? ` — ${e.locationName}` : ''}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                دستگاه جایگزین موجود
                <select
                  value={loanerId}
                  onChange={(e) => setLoanerId(e.target.value)}
                  required
                >
                  <option value="">انتخاب کنید…</option>
                  {availableLoaners.map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.name} ({e.code}){e.model ? ` — ${e.model}` : ''}
                    </option>
                  ))}
                </select>
              </label>
              {availableLoaners.length === 0 && (
                <p className="field-hint">
                  الان هیچ دستگاه جایگزین موجودی در استخر نیست؛ اول برگشت
                  جایگزین‌های در استفاده را ثبت کنید یا دستگاه تازه‌ای در
                  استخر بگذارید.
                </p>
              )}
              <label className="field">
                دستور کار تعمیر (اختیاری)
                <select
                  value={workOrderId}
                  onChange={(e) => setWorkOrderId(e.target.value)}
                >
                  <option value="">بدون دستور کار</option>
                  {workOrdersForBroken.map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.woNo} — {w.equipmentName} ({w.equipmentCode})
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                بخش تحویل‌گیرنده
                <select
                  value={locationId}
                  onChange={(e) => setLocationId(e.target.value)}
                  required
                >
                  <option value="">انتخاب کنید…</option>
                  {options.locations.map((l) => (
                    <option key={l.id} value={l.id}>
                      {l.name}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                تاریخ برگشت مورد انتظار
                <input
                  type="date"
                  value={expectedReturn}
                  onChange={(e) => setExpectedReturn(e.target.value)}
                  required
                />
                <span className="field-hint">
                  {expectedReturn
                    ? `برابر ${showJalaliDate(expectedReturn)}؛ هشدار برگشت یک روز قبل، روز برگشت و در معوقی فرستاده می‌شود.`
                    : 'هشدار برگشت یک روز قبل، روز برگشت و در معوقی فرستاده می‌شود.'}
                </span>
              </label>
              <label className="field">
                کاربر تحویل‌گیرنده بخش (برای اعلان، اختیاری)
                <select
                  value={receiverUserId}
                  onChange={(e) => {
                    setReceiverUserId(e.target.value);
                    const user = options.users.find(
                      (u) => u.id === Number(e.target.value),
                    );
                    if (user && !receiverName) setReceiverName(user.fullName);
                  }}
                >
                  <option value="">کاربر سامانه نیست</option>
                  {options.users.map((u) => (
                    <option key={u.id} value={u.id}>
                      {u.fullName}
                      {u.roleName ? ` — ${u.roleName}` : ''}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                نام تحویل‌گیرنده بخش
                <input
                  value={receiverName}
                  onChange={(e) => setReceiverName(e.target.value)}
                  required
                />
              </label>
              <label className="field">
                توضیح تحویل (متعلقات و وضعیت هنگام تحویل)
                <textarea
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  rows={3}
                />
              </label>
            </>
          )}

          {kind === 'return' && (
            <>
              <label className="field">
                وضعیت سلامت دستگاه هنگام برگشت
                <select
                  value={returnCondition}
                  onChange={(e) => setReturnCondition(e.target.value)}
                  required
                >
                  {Object.entries(LOANER_RETURN_CONDITION_LABELS).map(
                    ([value, label]) => (
                      <option key={value} value={value}>
                        {label}
                      </option>
                    ),
                  )}
                </select>
                <span className="field-hint">
                  سالم، نیاز به نظافت یا کسری متعلقات به استخر برمی‌گردد؛
                  آسیب‌دیده و خراب به تعمیر می‌رود و خارج از سرویس می‌شود.
                </span>
              </label>
              <label className="field">
                نام تحویل‌گیرنده برگشت (مسئول استخر)
                <input
                  value={receiverName}
                  onChange={(e) => setReceiverName(e.target.value)}
                  required
                />
              </label>
              <label className="field">
                توضیح برگشت
                <textarea
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  rows={3}
                />
              </label>
            </>
          )}

          {kind === 'extend' && (
            <>
              <label className="field">
                تاریخ برگشت تازه
                <input
                  type="date"
                  value={expectedReturn}
                  onChange={(e) => setExpectedReturn(e.target.value)}
                  required
                />
                {expectedReturn && (
                  <span className="field-hint">
                    برابر {showJalaliDate(expectedReturn)}
                  </span>
                )}
              </label>
              <label className="field">
                دلیل تمدید
                <textarea
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  rows={3}
                />
              </label>
            </>
          )}

          {kind === 'transfer' && (
            <>
              <label className="field">
                دستگاه
                <select
                  value={equipmentId}
                  onChange={(e) => setEquipmentId(e.target.value)}
                  required
                >
                  <option value="">انتخاب کنید…</option>
                  {options.equipment.map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.name} ({e.code}){e.locationName ? ` — ${e.locationName}` : ''}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                بخش مقصد
                <select
                  value={locationId}
                  onChange={(e) => setLocationId(e.target.value)}
                  required
                >
                  <option value="">انتخاب کنید…</option>
                  {options.locations.map((l) => (
                    <option key={l.id} value={l.id}>
                      {l.name}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                دلیل جابه‌جایی
                <select
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  required
                >
                  {Object.entries(TRANSFER_REASON_LABELS)
                    .filter(
                      ([value]) =>
                        value !== 'LOANER_DELIVERY' &&
                        value !== 'LOANER_RETURN',
                    )
                    .map(([value, label]) => (
                      <option key={value} value={value}>
                        {label}
                      </option>
                    ))}
                </select>
              </label>
              <label className="field">
                مسئول جابه‌جایی (پیش‌فرض خود شما)
                <select
                  value={responsibleUserId}
                  onChange={(e) => setResponsibleUserId(e.target.value)}
                >
                  <option value="">خودم</option>
                  {options.users.map((u) => (
                    <option key={u.id} value={u.id}>
                      {u.fullName}
                      {u.roleName ? ` — ${u.roleName}` : ''}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                نام تحویل‌گیرنده مقصد (اختیاری)
                <input
                  value={receiverName}
                  onChange={(e) => setReceiverName(e.target.value)}
                />
              </label>
              <label className="field">
                توضیح دلیل جابه‌جایی
                <textarea
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  rows={3}
                />
              </label>
            </>
          )}
        </div>

        {(kind === 'deliver' || kind === 'return') && (
          <div className="field">
            <span>
              {kind === 'deliver'
                ? 'امضای دستی تحویل‌گیرنده بخش'
                : 'امضای دستی تحویل‌گیرنده برگشت'}
            </span>
            <SignaturePad onChange={setSignature} />
          </div>
        )}

        <div className="page-head-actions">
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? 'در حال ثبت…' : titles[kind]}
          </button>
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={onClose}
          >
            انصراف
          </button>
        </div>
      </form>
    </Modal>
  );
}
