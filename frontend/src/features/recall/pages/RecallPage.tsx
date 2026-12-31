import { useCallback, useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  addRecallEquipment,
  closeRecall,
  createRecall,
  downloadRecallReportExcel,
  getRecall,
  getRecallOptions,
  getRecallReport,
  listRecalls,
  notifyRecallAgain,
  previewRecall,
  rematchRecall,
  removeRecallEquipment,
  reopenRecall,
  updateRecall,
  updateRecallAction,
} from '@/features/recall/api.ts';
import type {
  RecallActionStatus,
  RecallCriteria,
  RecallDetail,
  RecallOptions,
  RecallPreview,
  RecallReport,
  RecallSeverity,
  RecallSourceType,
  RecallSummary,
} from '@/features/recall/types.ts';
import { NOTIFICATION_LOG_STATUS_LABELS } from '@/features/admin/labels.ts';
import { EQUIPMENT_STATUS_LABELS } from '@/features/equipment/labels.ts';
import {
  RECALL_ACTION_LABELS,
  RECALL_SEVERITY_LABELS,
  RECALL_SOURCE_LABELS,
} from '@/features/recall/labels.ts';
import { showJalaliDate, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import Modal from '@/shared/components/Modal.tsx';
import Icon from '@/shared/components/icons.tsx';
import { errorText } from '@/shared/lib/errors.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import {
  equipmentStatusTone,
  notificationTone,
  recallActionTone,
  recallStatusTone,
  riskLevelTone,
} from '@/shared/lib/status.ts';

interface RecallPageProps {
  canManage: boolean;
  currentUserId: number;
  focusRecallId?: number | null;
  onOpenEquipment: (id: number) => void;
}

const SOURCES = Object.keys(RECALL_SOURCE_LABELS) as RecallSourceType[];
const SEVERITIES = Object.keys(RECALL_SEVERITY_LABELS) as RecallSeverity[];
const ACTIONS = Object.keys(RECALL_ACTION_LABELS) as RecallActionStatus[];


function deadlineText(recall: RecallSummary): string {
  if (!recall.deadline) return '—';
  const base = showJalaliDate(recall.deadline);
  if (recall.status !== 'OPEN' || recall.daysLeft == null) return base;
  if (recall.daysLeft < 0) {
    return `${base} (${toFaDigits(-recall.daysLeft)} روز گذشته)`;
  }
  if (recall.daysLeft === 0) return `${base} (امروز)`;
  return `${base} (${toFaDigits(recall.daysLeft)} روز مانده)`;
}

function criteriaText(recall: RecallSummary): string {
  const parts: string[] = [];
  if (recall.manufacturerName) parts.push(`سازنده: ${recall.manufacturerName}`);
  if (recall.model) parts.push(`مدل: ${recall.model}`);
  if (recall.serialNos) parts.push(`سریال‌ها: ${recall.serialNos}`);
  if (recall.serialFrom && recall.serialTo) {
    parts.push(`بازه سریال: ${recall.serialFrom} تا ${recall.serialTo}`);
  }
  if (recall.partName) parts.push(`قطعه: ${recall.partName}`);
  if (recall.affectedPartName && recall.affectedPartName !== recall.partName) {
    parts.push(`قطعه مشمول: ${recall.affectedPartName}`);
  }
  return parts.length > 0 ? parts.join('؛ ') : 'دستگاه‌های دستی';
}

export default function RecallPage({
  canManage,
  currentUserId,
  focusRecallId,
  onOpenEquipment,
}: RecallPageProps) {
  const [report, setReport] = useState<RecallReport | null>(null);
  const [recalls, setRecalls] = useState<RecallSummary[]>([]);
  const [options, setOptions] = useState<RecallOptions | null>(null);
  const [detail, setDetail] = useState<RecallDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const [statusFilter, setStatusFilter] = useState('');
  const [severityFilter, setSeverityFilter] = useState('');
  const [sourceFilter, setSourceFilter] = useState('');
  const [query, setQuery] = useState('');

  const [createOpen, setCreateOpen] = useState(false);
  const [editOpen, setEditOpen] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [reportData, listData, optionsData] = await Promise.all([
        getRecallReport(),
        listRecalls(),
        getRecallOptions(),
      ]);
      setReport(reportData);
      setRecalls(listData);
      setOptions(optionsData);
    } catch (err) {
      setError(errorText(err, 'دریافت فراخوان‌ها ممکن نشد.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const openDetail = useCallback(async (recallId: number) => {
    setError(null);
    try {
      setDetail(await getRecall(recallId));
    } catch (err) {
      setError(errorText(err, 'دریافت جزئیات فراخوان ممکن نشد.'));
    }
  }, []);

  // کلیک روی اعلان فراخوان در زنگوله، همان فراخوان را باز می‌کند.
  useEffect(() => {
    if (focusRecallId) void openDetail(focusRecallId);
  }, [focusRecallId, openDetail]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return recalls.filter(
      (r) =>
        (!statusFilter || r.status === statusFilter) &&
        (!severityFilter || r.severity === severityFilter) &&
        (!sourceFilter || r.sourceType === sourceFilter) &&
        (!q ||
          r.referenceNo.toLowerCase().includes(q) ||
          r.title.toLowerCase().includes(q) ||
          (r.model ?? '').toLowerCase().includes(q)),
    );
  }, [recalls, statusFilter, severityFilter, sourceFilter, query]);

  async function run(action: () => Promise<string>) {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      setMessage(await action());
      await load();
    } catch (err) {
      setError(errorText(err, 'انجام عملیات ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="recall-page">
      <div className="page-head">
        <div>
          <h1>فراخوان دستگاه و قطعه</h1>
          <p className="page-subtitle">
            اطلاعیه سازنده، وزارت بهداشت یا داخلی با تطبیق خودکار دستگاه‌های
            مشمول، اطلاع‌رسانی به مسئولان و پیگیری وضعیت اقدام هر دستگاه تا
            برگشت به سرویس و بستن فراخوان.
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              void run(async () => {
                await downloadRecallReportExcel();
                return 'گزارش اکسل فراخوان‌ها دانلود شد.';
              })
            }
          >
            دانلود گزارش اکسل
          </button>
          {canManage && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => setCreateOpen(true)}
            >
              ثبت فراخوان تازه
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
        <section className="stats-strip" aria-label="خلاصه فراخوان‌ها">
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.openRecalls)}</span>
            <span className="stat-label">فراخوان باز</span>
          </div>
          <div className={`stat-card${report.overdueOpenRecalls > 0 ? ' stat-alert' : ''}`}>
            <span className="stat-value">
              {toFaDigits(report.overdueOpenRecalls)}
            </span>
            <span className="stat-label">فراخوان باز معوق</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.dueWithin7Days)}</span>
            <span className="stat-label">مهلت در ۷ روز آینده</span>
          </div>
          <div className={`stat-card${report.pendingEquipment > 0 ? ' stat-alert' : ''}`}>
            <span className="stat-value">
              {toFaDigits(report.pendingEquipment)}
            </span>
            <span className="stat-label">دستگاه مشمول تمام‌نشده</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.outOfServiceEquipment)}
            </span>
            <span className="stat-label">خارج از سرویس به دلیل فراخوان</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.closedRecalls)}</span>
            <span className="stat-label">فراخوان بسته‌شده</span>
          </div>
        </section>
      )}

      {report && report.overdueList.length > 0 && (
        <section className="detail-section recall-overdue-section">
          <h2>
            <Icon name="alert" className="status-badge-icon" /> فراخوان‌های باز
            معوق
          </h2>
          <ul className="recall-overdue-list">
            {report.overdueList.map((recall) => (
              <li key={recall.id}>
                <button
                  type="button"
                  className="recall-overdue-item"
                  onClick={() => void openDetail(recall.id)}
                >
                  <span>
                    {recall.title} (اطلاعیه {recall.referenceNo})
                  </span>
                  <span>
                    مهلت: {deadlineText(recall)} · دستگاه تمام‌نشده:{' '}
                    {toFaDigits(recall.pendingCount)}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="detail-section">
        <h2>فهرست فراخوان‌ها</h2>
        <div className="recall-filters">
          <label className="field">
            <span>وضعیت</span>
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
            >
              <option value="">همه</option>
              <option value="OPEN">باز</option>
              <option value="CLOSED">بسته‌شده</option>
            </select>
          </label>
          <label className="field">
            <span>شدت خطر</span>
            <select
              value={severityFilter}
              onChange={(e) => setSeverityFilter(e.target.value)}
            >
              <option value="">همه</option>
              {SEVERITIES.map((s) => (
                <option key={s} value={s}>
                  {RECALL_SEVERITY_LABELS[s]}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>منبع</span>
            <select
              value={sourceFilter}
              onChange={(e) => setSourceFilter(e.target.value)}
            >
              <option value="">همه</option>
              {SOURCES.map((s) => (
                <option key={s} value={s}>
                  {RECALL_SOURCE_LABELS[s]}
                </option>
              ))}
            </select>
          </label>
          <label className="field recall-search">
            <span>جست‌وجو در عنوان، اطلاعیه و مدل</span>
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="مثلاً Hamilton یا MOH"
            />
          </label>
        </div>

        {loading ? (
          <p className="empty-note">در حال دریافت فراخوان‌ها…</p>
        ) : filtered.length === 0 ? (
          <p className="empty-note">فراخوانی با این فیلترها نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>شماره اطلاعیه</th>
                  <th>عنوان</th>
                  <th>منبع</th>
                  <th>شدت خطر</th>
                  <th>مهلت اقدام</th>
                  <th>دستگاه مشمول</th>
                  <th>وضعیت</th>
                  <th>عملیات</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((recall) => (
                  <tr
                    key={recall.id}
                    className={recall.overdue ? 'recall-row-overdue' : ''}
                  >
                    <td>{recall.referenceNo}</td>
                    <td>{recall.title}</td>
                    <td>{recall.sourceTypeLabel}</td>
                    <td>
                      <StatusBadge
                        tone={riskLevelTone(recall.severity)}
                        label={`خطر ${recall.severityLabel}`}
                      />
                    </td>
                    <td>
                      {deadlineText(recall)}
                      {recall.overdue && (
                        <>
                          {' '}
                          <StatusBadge tone="danger" label="معوق" />
                        </>
                      )}
                    </td>
                    <td>
                      {toFaDigits(recall.equipmentCount)} دستگاه ·{' '}
                      {toFaDigits(recall.pendingCount)} تمام‌نشده
                    </td>
                    <td>
                      <StatusBadge
                        tone={recallStatusTone(recall.status)}
                        label={recall.statusLabel}
                      />
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline"
                        onClick={() => void openDetail(recall.id)}
                      >
                        مشاهده و پیگیری
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {detail && (
        <RecallDetailSection
          detail={detail}
          options={options}
          canManage={canManage}
          currentUserId={currentUserId}
          busy={busy}
          onOpenEquipment={onOpenEquipment}
          onEdit={() => setEditOpen(true)}
          onChanged={(next, msg) => {
            setDetail(next);
            setMessage(msg);
            void load();
          }}
          onNotice={(next, msg) => {
            setDetail(next);
            setMessage(msg);
            void load();
          }}
          onError={(msg) => setError(msg)}
          setBusy={setBusy}
        />
      )}

      {createOpen && options && (
        <RecallCreateModal
          options={options}
          onClose={() => setCreateOpen(false)}
          onCreated={(result) => {
            setCreateOpen(false);
            setDetail(result.detail);
            setMessage(
              `فراخوان «${result.detail.recall.title}» ثبت شد و ${toFaDigits(result.detail.recall.equipmentCount)} دستگاه مشمول شد. ${result.notice.summary}`,
            );
            void load();
          }}
        />
      )}

      {editOpen && detail && (
        <RecallEditModal
          recall={detail.recall}
          onClose={() => setEditOpen(false)}
          onSaved={(next) => {
            setEditOpen(false);
            setDetail(next);
            setMessage('مشخصات فراخوان ذخیره شد.');
            void load();
          }}
        />
      )}
    </div>
  );
}

// ---------- جزئیات و پیگیری یک فراخوان ----------

function RecallDetailSection({
  detail,
  options,
  canManage,
  currentUserId,
  busy,
  onOpenEquipment,
  onEdit,
  onChanged,
  onNotice,
  onError,
  setBusy,
}: {
  detail: RecallDetail;
  options: RecallOptions | null;
  canManage: boolean;
  currentUserId: number;
  busy: boolean;
  onOpenEquipment: (id: number) => void;
  onEdit: () => void;
  onChanged: (next: RecallDetail, message: string) => void;
  onNotice: (next: RecallDetail, message: string) => void;
  onError: (message: string) => void;
  setBusy: (busy: boolean) => void;
}) {
  const recall = detail.recall;
  const [addEquipmentId, setAddEquipmentId] = useState('');
  const [closeNote, setCloseNote] = useState('');
  const [rowState, setRowState] = useState<
    Record<number, { status: RecallActionStatus; note: string; responsible: string }>
  >({});
  const [openHistory, setOpenHistory] = useState<number | null>(null);

  useEffect(() => {
    const initial: typeof rowState = {};
    for (const item of detail.equipment) {
      initial[item.id] = {
        status: item.actionStatus,
        note: '',
        responsible: item.responsibleUserId
          ? String(item.responsibleUserId)
          : '',
      };
    }
    setRowState(initial);
  }, [detail]);

  async function run(action: () => Promise<void>) {
    setBusy(true);
    try {
      await action();
    } catch (err) {
      onError(errorText(err, 'انجام عملیات ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  const isOpen = recall.status === 'OPEN';

  return (
    <section className="detail-section recall-detail" id="recall-detail">
      <div className="page-head">
        <div>
          <h2>
            {recall.title}{' '}
            <StatusBadge
              tone={riskLevelTone(recall.severity)}
              label={`خطر ${recall.severityLabel}`}
            />{' '}
            <StatusBadge
              tone={recallStatusTone(recall.status)}
              label={recall.statusLabel}
            />{' '}
            {recall.overdue && (
              <StatusBadge tone="danger" label="مهلت گذشته (معوق)" />
            )}
          </h2>
          <p className="page-subtitle">
            اطلاعیه {recall.referenceNo} · {recall.sourceTypeLabel}
            {recall.source ? ` (${recall.source})` : ''} · تاریخ اطلاعیه:{' '}
            {showJalaliDate(recall.issuedAt.slice(0, 10))} · مهلت اقدام:{' '}
            {deadlineText(recall)}
          </p>
        </div>
        {canManage && (
          <div className="page-head-actions">
            <button type="button" className="btn btn-outline" onClick={onEdit}>
              ویرایش مشخصات
            </button>
            {isOpen && (
              <>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={() =>
                    void run(async () => {
                      const result = await rematchRecall(recall.id);
                      onNotice(
                        result.detail,
                        `تطبیق دوباره انجام شد. ${result.notice.summary}`,
                      );
                    })
                  }
                >
                  تطبیق دوباره دستگاه‌ها
                </button>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={() =>
                    void run(async () => {
                      const result = await notifyRecallAgain(recall.id);
                      onNotice(
                        result.detail,
                        `اطلاع‌رسانی دوباره انجام شد. ${result.notice.summary}`,
                      );
                    })
                  }
                >
                  اطلاع‌رسانی دوباره
                </button>
              </>
            )}
          </div>
        )}
      </div>

      <dl className="spec-grid">
        <dt>معیار مشمول</dt>
        <dd>{criteriaText(recall)}</dd>
        <dt>اقدام لازم</dt>
        <dd>{recall.requiredAction ?? '—'}</dd>
        {recall.description && (
          <>
            <dt>توضیح اطلاعیه</dt>
            <dd>{recall.description}</dd>
          </>
        )}
        <dt>دستگاه‌های مشمول</dt>
        <dd>
          {toFaDigits(recall.equipmentCount)} دستگاه · شناسایی‌شده{' '}
          {toFaDigits(recall.identifiedCount)} · خارج از سرویس{' '}
          {toFaDigits(recall.outOfServiceCount)} · اصلاح‌شده{' '}
          {toFaDigits(recall.correctedCount)} · برگشت به سرویس{' '}
          {toFaDigits(recall.returnedCount)}
        </dd>
        {recall.closedAt && (
          <>
            <dt>بسته‌شده</dt>
            <dd>
              {showJalaliDateTime(recall.closedAt)}
              {recall.closedByName ? ` توسط ${recall.closedByName}` : ''}
              {recall.closeNote ? ` — ${recall.closeNote}` : ''}
            </dd>
          </>
        )}
      </dl>

      <h3>دستگاه‌های مشمول و وضعیت اقدام</h3>
      {detail.equipment.length === 0 ? (
        <p className="empty-note">
          هیچ دستگاه موجودی مشمول این فراخوان نشده است.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>دستگاه</th>
                <th>مدل / سریال</th>
                <th>محل</th>
                <th>دلیل مشمول شدن</th>
                <th>وضعیت اقدام</th>
                <th>مسئول پیگیری</th>
                <th>آخرین تغییر</th>
                <th>ثبت وضعیت تازه</th>
              </tr>
            </thead>
            <tbody>
              {detail.equipment.map((item) => {
                const row = rowState[item.id] ?? {
                  status: item.actionStatus,
                  note: '',
                  responsible: '',
                };
                const canUpdate =
                  isOpen &&
                  (canManage || item.responsibleUserId === currentUserId);
                return (
                  <tr key={item.id}>
                    <td>
                      <button
                        type="button"
                        className="link-btn"
                        onClick={() => onOpenEquipment(item.equipmentId)}
                      >
                        {item.equipmentName} ({item.equipmentCode})
                      </button>
                      <div className="recall-equipment-status">
                        <StatusBadge
                          tone={equipmentStatusTone(item.equipmentStatus)}
                          label={
                            EQUIPMENT_STATUS_LABELS[
                              item.equipmentStatus as keyof typeof EQUIPMENT_STATUS_LABELS
                            ] ?? item.equipmentStatus
                          }
                        />
                      </div>
                    </td>
                    <td>
                      {item.model ?? '—'}
                      <div>{item.serialNo ?? '—'}</div>
                    </td>
                    <td>{item.locationName ?? '—'}</td>
                    <td>{item.matchReason ?? '—'}</td>
                    <td>
                      <StatusBadge
                        tone={recallActionTone(item.actionStatus)}
                        label={item.actionStatusLabel}
                      />
                      {item.note && (
                        <div className="recall-item-note">{item.note}</div>
                      )}
                      <button
                        type="button"
                        className="link-btn"
                        onClick={() =>
                          setOpenHistory(
                            openHistory === item.id ? null : item.id,
                          )
                        }
                      >
                        سابقه ({toFaDigits(item.history.length)})
                      </button>
                      {openHistory === item.id && (
                        <ul className="recall-history">
                          {item.history.map((h) => (
                            <li key={h.id}>
                              {h.actionStatusLabel} ·{' '}
                              {showJalaliDateTime(h.changedAt)}
                              {h.changedByName ? ` · ${h.changedByName}` : ''}
                              {h.note ? ` — ${h.note}` : ''}
                            </li>
                          ))}
                        </ul>
                      )}
                    </td>
                    <td>{item.responsibleUserName ?? '—'}</td>
                    <td>
                      {showJalaliDateTime(item.statusChangedAt)}
                      {item.statusChangedByName && (
                        <div>{item.statusChangedByName}</div>
                      )}
                    </td>
                    <td>
                      {canUpdate ? (
                        <div className="recall-row-actions">
                          <select
                            aria-label={`وضعیت اقدام ${item.equipmentCode}`}
                            value={row.status}
                            onChange={(e) =>
                              setRowState((prev) => ({
                                ...prev,
                                [item.id]: {
                                  ...row,
                                  status: e.target.value as RecallActionStatus,
                                },
                              }))
                            }
                          >
                            {ACTIONS.map((a) => (
                              <option key={a} value={a}>
                                {RECALL_ACTION_LABELS[a]}
                              </option>
                            ))}
                          </select>
                          {canManage && options && (
                            <select
                              aria-label={`مسئول پیگیری ${item.equipmentCode}`}
                              value={row.responsible}
                              onChange={(e) =>
                                setRowState((prev) => ({
                                  ...prev,
                                  [item.id]: {
                                    ...row,
                                    responsible: e.target.value,
                                  },
                                }))
                              }
                            >
                              <option value="">مسئول پیگیری…</option>
                              {options.users.map((u) => (
                                <option key={u.id} value={u.id}>
                                  {u.fullName}
                                  {u.roleName ? ` (${u.roleName})` : ''}
                                </option>
                              ))}
                            </select>
                          )}
                          <input
                            aria-label={`توضیح اقدام ${item.equipmentCode}`}
                            placeholder="توضیح اقدام…"
                            value={row.note}
                            onChange={(e) =>
                              setRowState((prev) => ({
                                ...prev,
                                [item.id]: { ...row, note: e.target.value },
                              }))
                            }
                          />
                          <button
                            type="button"
                            className="btn btn-primary"
                            disabled={busy}
                            onClick={() =>
                              void run(async () => {
                                const next = await updateRecallAction(
                                  recall.id,
                                  item.id,
                                  {
                                    actionStatus: row.status,
                                    responsibleUserId: row.responsible
                                      ? Number(row.responsible)
                                      : null,
                                    note: row.note || null,
                                  },
                                );
                                onChanged(
                                  next,
                                  `وضعیت اقدام دستگاه ${item.equipmentCode} به «${RECALL_ACTION_LABELS[row.status]}» ثبت شد.`,
                                );
                              })
                            }
                          >
                            ثبت
                          </button>
                          {canManage && (
                            <button
                              type="button"
                              className="btn btn-outline"
                              disabled={busy}
                              onClick={() =>
                                void run(async () => {
                                  const next = await removeRecallEquipment(
                                    recall.id,
                                    item.id,
                                  );
                                  onChanged(
                                    next,
                                    `دستگاه ${item.equipmentCode} از فهرست مشمول‌ها حذف شد.`,
                                  );
                                })
                              }
                            >
                              حذف از مشمول‌ها
                            </button>
                          )}
                        </div>
                      ) : (
                        <span className="empty-note">
                          {isOpen
                            ? 'فقط مسئول دستگاه و سرپرست نت'
                            : 'فراخوان بسته است'}
                        </span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {canManage && isOpen && options && (
        <div className="recall-add-equipment">
          <label className="field">
            <span>افزودن دستی دستگاه به مشمول‌ها</span>
            <select
              value={addEquipmentId}
              onChange={(e) => setAddEquipmentId(e.target.value)}
            >
              <option value="">دستگاه را انتخاب کنید…</option>
              {options.equipment
                .filter(
                  (e) =>
                    !detail.equipment.some((i) => i.equipmentId === e.id),
                )
                .map((e) => (
                  <option key={e.id} value={e.id}>
                    {e.name} ({e.code}){e.model ? ` — ${e.model}` : ''}
                  </option>
                ))}
            </select>
          </label>
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy || !addEquipmentId}
            onClick={() =>
              void run(async () => {
                const next = await addRecallEquipment(
                  recall.id,
                  Number(addEquipmentId),
                );
                setAddEquipmentId('');
                onChanged(next, 'دستگاه دستی به مشمول‌ها اضافه و اطلاع‌رسانی شد.');
              })
            }
          >
            افزودن و اطلاع‌رسانی
          </button>
        </div>
      )}

      {canManage && (
        <div className="recall-close-box">
          {isOpen ? (
            <>
              <label className="field">
                <span>توضیح بستن فراخوان (اختیاری)</span>
                <input
                  value={closeNote}
                  onChange={(e) => setCloseNote(e.target.value)}
                  placeholder="مثلاً همه دستگاه‌ها اصلاح و به سرویس برگشتند"
                />
              </label>
              <button
                type="button"
                className="btn btn-primary"
                disabled={busy}
                onClick={() =>
                  void run(async () => {
                    const next = await closeRecall(recall.id, closeNote);
                    onChanged(
                      next,
                      'فراخوان بسته شد و هشدار دستگاه‌های مشمول برداشته شد.',
                    );
                  })
                }
              >
                بستن فراخوان
              </button>
              <span className="empty-note">
                بستن فقط وقتی ممکن است که اقدام همه دستگاه‌ها تمام شده باشد.
              </span>
            </>
          ) : (
            <button
              type="button"
              className="btn btn-outline"
              disabled={busy}
              onClick={() =>
                void run(async () => {
                  const next = await reopenRecall(recall.id);
                  onChanged(next, 'فراخوان دوباره باز شد.');
                })
              }
            >
              باز کردن دوباره فراخوان
            </button>
          )}
        </div>
      )}

      <h3>لاگ اطلاع‌رسانی ایمیل و پیامک</h3>
      {detail.noticeLogs.length === 0 ? (
        <p className="empty-note">
          هنوز لاگ ایمیل/پیامکی برای این فراخوان ثبت نشده است.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>تاریخ</th>
                <th>گیرنده</th>
                <th>کانال</th>
                <th>مقصد</th>
                <th>وضعیت</th>
                <th>توضیح خطا</th>
              </tr>
            </thead>
            <tbody>
              {detail.noticeLogs.map((log) => (
                <tr key={log.id}>
                  <td>{showJalaliDateTime(log.createdAt)}</td>
                  <td>{log.recipientName ?? '—'}</td>
                  <td>{log.channel === 'SMS' ? 'پیامک' : 'ایمیل'}</td>
                  <td>{log.destination ?? '—'}</td>
                  <td>
                    <StatusBadge
                      tone={notificationTone(log.status)}
                      label={NOTIFICATION_LOG_STATUS_LABELS[log.status] ?? log.status}
                    />
                  </td>
                  <td>{log.errorMessage ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

// ---------- فرم ثبت فراخوان با پیش‌نمایش تطبیق ----------

function RecallCreateModal({
  options,
  onClose,
  onCreated,
}: {
  options: RecallOptions;
  onClose: () => void;
  onCreated: (result: Awaited<ReturnType<typeof createRecall>>) => void;
}) {
  const [referenceNo, setReferenceNo] = useState('');
  const [sourceType, setSourceType] = useState<RecallSourceType>('MANUFACTURER');
  const [source, setSource] = useState('');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [severity, setSeverity] = useState<RecallSeverity>('HIGH');
  const [requiredAction, setRequiredAction] = useState('');
  const [issuedDate, setIssuedDate] = useState('');
  const [deadline, setDeadline] = useState('');
  const [manufacturerId, setManufacturerId] = useState('');
  const [model, setModel] = useState('');
  const [serialNos, setSerialNos] = useState('');
  const [serialFrom, setSerialFrom] = useState('');
  const [serialTo, setSerialTo] = useState('');
  const [partId, setPartId] = useState('');
  const [affectedPartName, setAffectedPartName] = useState('');
  const [manualIds, setManualIds] = useState<number[]>([]);
  const [preview, setPreview] = useState<RecallPreview | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function criteria(): RecallCriteria {
    return {
      manufacturerId: manufacturerId ? Number(manufacturerId) : null,
      model: model.trim() || null,
      serialNos: serialNos.trim() || null,
      serialFrom: serialFrom.trim() || null,
      serialTo: serialTo.trim() || null,
      partId: partId ? Number(partId) : null,
      affectedPartName: affectedPartName.trim() || null,
      equipmentIds: manualIds,
    };
  }

  async function handlePreview() {
    setBusy(true);
    setError(null);
    try {
      setPreview(await previewRecall(criteria()));
    } catch (err) {
      setPreview(null);
      setError(errorText(err, 'پیش‌نمایش تطبیق ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const result = await createRecall({
        referenceNo: referenceNo.trim(),
        sourceType,
        source: source.trim() || null,
        title: title.trim(),
        description: description.trim() || null,
        severity,
        requiredAction: requiredAction.trim(),
        issuedDate: issuedDate || null,
        deadline,
        criteria: criteria(),
      });
      onCreated(result);
    } catch (err) {
      setError(errorText(err, 'ثبت فراخوان ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title="ثبت فراخوان دستگاه یا قطعه" onClose={onClose} wide>
      <form className="form" onSubmit={handleSubmit}>
        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}
        <div className="form-grid">
          <label className="field">
            <span>
              شماره اطلاعیه <span className="required-mark">*</span>
            </span>
            <input
              value={referenceNo}
              onChange={(e) => setReferenceNo(e.target.value)}
              placeholder="مثلاً MOH-1405-031"
              required
            />
          </label>
          <label className="field">
            <span>
              منبع فراخوان <span className="required-mark">*</span>
            </span>
            <select
              value={sourceType}
              onChange={(e) => setSourceType(e.target.value as RecallSourceType)}
            >
              {SOURCES.map((s) => (
                <option key={s} value={s}>
                  {RECALL_SOURCE_LABELS[s]}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>توضیح منبع (نام نماینده، شماره نامه و...)</span>
            <input value={source} onChange={(e) => setSource(e.target.value)} />
          </label>
          <label className="field">
            <span>
              شدت خطر <span className="required-mark">*</span>
            </span>
            <select
              value={severity}
              onChange={(e) => setSeverity(e.target.value as RecallSeverity)}
            >
              {SEVERITIES.map((s) => (
                <option key={s} value={s}>
                  {RECALL_SEVERITY_LABELS[s]}
                </option>
              ))}
            </select>
          </label>
          <label className="field form-span">
            <span>
              عنوان فراخوان <span className="required-mark">*</span>
            </span>
            <input
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              required
            />
          </label>
          <label className="field form-span">
            <span>توضیح اطلاعیه</span>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              rows={2}
            />
          </label>
          <label className="field form-span">
            <span>
              اقدام لازم <span className="required-mark">*</span>
            </span>
            <textarea
              value={requiredAction}
              onChange={(e) => setRequiredAction(e.target.value)}
              rows={2}
              placeholder="مثلاً دستگاه خارج از سرویس شود و قطعه طبق دستورالعمل سازنده تعویض شود"
              required
            />
          </label>
          <label className="field">
            <span>تاریخ اطلاعیه</span>
            <input
              type="date"
              value={issuedDate}
              onChange={(e) => setIssuedDate(e.target.value)}
            />
            {issuedDate && <span>{showJalaliDate(issuedDate)}</span>}
          </label>
          <label className="field">
            <span>
              مهلت انجام اقدام <span className="required-mark">*</span>
            </span>
            <input
              type="date"
              value={deadline}
              onChange={(e) => setDeadline(e.target.value)}
              required
            />
            {deadline && <span>{showJalaliDate(deadline)}</span>}
          </label>
        </div>

        <h3>معیار دستگاه یا قطعه مشمول</h3>
        <p className="empty-note">
          دست‌کم یک معیار را پر کنید؛ معیارهای پرشده با هم ترکیب می‌شوند و
          دستگاه‌های دستی به نتیجه اضافه می‌شوند. قبل از ثبت، پیش‌نمایش
          تطبیق را ببینید.
        </p>
        <div className="form-grid">
          <label className="field">
            <span>سازنده</span>
            <select
              value={manufacturerId}
              onChange={(e) => setManufacturerId(e.target.value)}
            >
              <option value="">همه سازنده‌ها</option>
              {options.manufacturers.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.name}
                  {m.country ? ` (${m.country})` : ''}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>مدل</span>
            <input
              value={model}
              onChange={(e) => setModel(e.target.value)}
              placeholder="مثلاً IntelliVue MX750"
            />
          </label>
          <label className="field form-span">
            <span>سریال‌های مشخص (با کاما یا خط تازه جدا کنید)</span>
            <textarea
              value={serialNos}
              onChange={(e) => setSerialNos(e.target.value)}
              rows={2}
              placeholder="HM-2024-0117, HM-2024-0205"
            />
          </label>
          <label className="field">
            <span>بازه سریال: از</span>
            <input
              value={serialFrom}
              onChange={(e) => setSerialFrom(e.target.value)}
              placeholder="HM-2024-0100"
            />
          </label>
          <label className="field">
            <span>بازه سریال: تا</span>
            <input
              value={serialTo}
              onChange={(e) => setSerialTo(e.target.value)}
              placeholder="HM-2024-0210"
            />
          </label>
          <label className="field">
            <span>قطعه مشمول از انبار</span>
            <select value={partId} onChange={(e) => setPartId(e.target.value)}>
              <option value="">بدون قطعه انبار</option>
              {options.parts.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} ({p.code}) — موجودی {toFaDigits(p.currentStock)}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>نام قطعه مشمول (اگر در انبار نیست)</span>
            <input
              value={affectedPartName}
              onChange={(e) => setAffectedPartName(e.target.value)}
            />
          </label>
        </div>

        <div className="field">
          <span>دستگاه‌های دستی (به نتیجه تطبیق اضافه می‌شوند)</span>
          <div className="recall-manual-list">
            {options.equipment.map((e) => (
              <label key={e.id} className="recall-manual-item">
                <input
                  type="checkbox"
                  checked={manualIds.includes(e.id)}
                  onChange={(event) =>
                    setManualIds((prev) =>
                      event.target.checked
                        ? [...prev, e.id]
                        : prev.filter((id) => id !== e.id),
                    )
                  }
                />
                {e.name} ({e.code}){e.model ? ` — ${e.model}` : ''}
                {e.serialNo ? ` — سریال ${e.serialNo}` : ''}
              </label>
            ))}
          </div>
        </div>

        <div className="recall-preview-actions">
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() => void handlePreview()}
          >
            پیش‌نمایش دستگاه‌های مشمول
          </button>
          {preview && <span>{preview.summary}</span>}
        </div>
        {preview && preview.matches.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دستگاه</th>
                  <th>مدل / سریال</th>
                  <th>محل</th>
                  <th>مسئول دستگاه</th>
                  <th>دلیل مشمول شدن</th>
                </tr>
              </thead>
              <tbody>
                {preview.matches.map((m) => (
                  <tr key={m.equipmentId}>
                    <td>
                      {m.equipmentName} ({m.equipmentCode})
                    </td>
                    <td>
                      {m.model ?? '—'} / {m.serialNo ?? '—'}
                    </td>
                    <td>{m.locationName ?? '—'}</td>
                    <td>{m.responsibleUserName ?? '—'}</td>
                    <td>{m.matchReason}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="form-actions">
          <button type="button" className="btn" onClick={onClose}>
            انصراف
          </button>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            ثبت فراخوان و اطلاع‌رسانی به مسئولان
          </button>
        </div>
      </form>
    </Modal>
  );
}

// ---------- ویرایش مشخصات فراخوان ----------

function RecallEditModal({
  recall,
  onClose,
  onSaved,
}: {
  recall: RecallSummary;
  onClose: () => void;
  onSaved: (next: RecallDetail) => void;
}) {
  const [referenceNo, setReferenceNo] = useState(recall.referenceNo);
  const [sourceType, setSourceType] = useState<RecallSourceType>(
    recall.sourceType,
  );
  const [source, setSource] = useState(recall.source ?? '');
  const [title, setTitle] = useState(recall.title);
  const [description, setDescription] = useState(recall.description ?? '');
  const [severity, setSeverity] = useState<RecallSeverity>(recall.severity);
  const [requiredAction, setRequiredAction] = useState(
    recall.requiredAction ?? '',
  );
  const [issuedDate, setIssuedDate] = useState(recall.issuedAt.slice(0, 10));
  const [deadline, setDeadline] = useState(recall.deadline ?? '');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      onSaved(
        await updateRecall(recall.id, {
          referenceNo: referenceNo.trim(),
          sourceType,
          source: source.trim() || null,
          title: title.trim(),
          description: description.trim() || null,
          severity,
          requiredAction: requiredAction.trim(),
          issuedDate: issuedDate || null,
          deadline,
        }),
      );
    } catch (err) {
      setError(errorText(err, 'ذخیره مشخصات فراخوان ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title="ویرایش مشخصات فراخوان" onClose={onClose} wide>
      <form className="form" onSubmit={handleSubmit}>
        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}
        <div className="form-grid">
          <label className="field">
            <span>
              شماره اطلاعیه <span className="required-mark">*</span>
            </span>
            <input
              value={referenceNo}
              onChange={(e) => setReferenceNo(e.target.value)}
              required
            />
          </label>
          <label className="field">
            <span>منبع فراخوان</span>
            <select
              value={sourceType}
              onChange={(e) => setSourceType(e.target.value as RecallSourceType)}
            >
              {SOURCES.map((s) => (
                <option key={s} value={s}>
                  {RECALL_SOURCE_LABELS[s]}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>توضیح منبع</span>
            <input value={source} onChange={(e) => setSource(e.target.value)} />
          </label>
          <label className="field">
            <span>شدت خطر</span>
            <select
              value={severity}
              onChange={(e) => setSeverity(e.target.value as RecallSeverity)}
            >
              {SEVERITIES.map((s) => (
                <option key={s} value={s}>
                  {RECALL_SEVERITY_LABELS[s]}
                </option>
              ))}
            </select>
          </label>
          <label className="field form-span">
            <span>
              عنوان فراخوان <span className="required-mark">*</span>
            </span>
            <input
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              required
            />
          </label>
          <label className="field form-span">
            <span>توضیح اطلاعیه</span>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              rows={2}
            />
          </label>
          <label className="field form-span">
            <span>
              اقدام لازم <span className="required-mark">*</span>
            </span>
            <textarea
              value={requiredAction}
              onChange={(e) => setRequiredAction(e.target.value)}
              rows={2}
              required
            />
          </label>
          <label className="field">
            <span>تاریخ اطلاعیه</span>
            <input
              type="date"
              value={issuedDate}
              onChange={(e) => setIssuedDate(e.target.value)}
            />
            {issuedDate && <span>{showJalaliDate(issuedDate)}</span>}
          </label>
          <label className="field">
            <span>
              مهلت انجام اقدام <span className="required-mark">*</span>
            </span>
            <input
              type="date"
              value={deadline}
              onChange={(e) => setDeadline(e.target.value)}
              required
            />
            {deadline && <span>{showJalaliDate(deadline)}</span>}
          </label>
        </div>
        <p className="empty-note">
          معیار مشمول با ویرایش عوض نمی‌شود؛ برای دستگاه‌های تازه‌مشمول از
          «تطبیق دوباره دستگاه‌ها» یا افزودن دستی استفاده کنید.
        </p>
        <div className="form-actions">
          <button type="button" className="btn" onClick={onClose}>
            انصراف
          </button>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            ذخیره مشخصات
          </button>
        </div>
      </form>
    </Modal>
  );
}
