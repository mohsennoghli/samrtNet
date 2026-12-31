import { useCallback, useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import { showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';
import ComboBox from '@/shared/components/ComboBox.tsx';
import {
  createBugReport,
  listBugReports,
  replyBugReport,
  updateBugReportStatus,
} from '@/features/support/api.ts';
import type { BugReport, BugSeverity, BugStatus } from '@/features/support/types.ts';

const SEVERITY_LABELS: Record<BugSeverity, string> = {
  LOW: 'کم',
  MEDIUM: 'متوسط',
  HIGH: 'زیاد',
  CRITICAL: 'بحرانی',
};

// قرمز فقط برای بحرانی
const SEVERITY_COLORS: Record<BugSeverity, string> = {
  LOW: '#6c7a91',
  MEDIUM: '#206bc4',
  HIGH: '#f76707',
  CRITICAL: '#d63939',
};

const STATUS_LABELS: Record<BugStatus, string> = {
  NEW: 'جدید',
  IN_REVIEW: 'در حال بررسی',
  ANSWERED: 'پاسخ داده شد',
  CLOSED: 'بسته شد',
};

const STATUS_COLORS: Record<BugStatus, string> = {
  NEW: '#206bc4',
  IN_REVIEW: '#f59f00',
  ANSWERED: '#2fb344',
  CLOSED: '#6c7a91',
};

const SECTIONS = [
  'خانه',
  'تجهیزات',
  'درخواست تعمیر',
  'دستور کار',
  'تقویم نت',
  'گزارش‌ها',
  'کاربران',
  'ورود',
];

interface BugReportPageProps {
  currentUserId: number;
  // مدیر و سرپرست نت همه گزارش‌ها را می‌بینند و پاسخ می‌دهند؛
  // کاربر عادی فقط گزارش‌های خودش را می‌بیند (محدودیت در بک‌اند اعمال می‌شود).
  canReply: boolean;
}

export default function BugReportPage({
  currentUserId,
  canReply,
}: BugReportPageProps) {
  const [reports, setReports] = useState<BugReport[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [title, setTitle] = useState('');
  const [section, setSection] = useState('');
  const [severity, setSeverity] = useState<BugSeverity>('MEDIUM');
  const [description, setDescription] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [formSuccess, setFormSuccess] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [replyText, setReplyText] = useState('');

  const fetchReports = useCallback(async () => {
    setLoading(true);
    try {
      const data = await listBugReports(
        search.trim() || undefined,
        statusFilter || undefined,
      );
      setReports(data);
      setLoadError(null);
    } catch (err) {
      setLoadError(
        err instanceof Error ? err.message : 'خطا در دریافت گزارش‌ها',
      );
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter]);

  // جست‌وجو با مکث کوتاه فرستاده می‌شود تا با هر حرف یک درخواست نرود.
  useEffect(() => {
    const timer = setTimeout(() => {
      void fetchReports();
    }, 300);
    return () => clearTimeout(timer);
  }, [fetchReports]);

  const selected = useMemo(
    () => reports.find((r) => r.id === selectedId) ?? null,
    [reports, selectedId],
  );

  function replaceReport(updated: BugReport) {
    setReports((prev) =>
      prev.map((r) => (r.id === updated.id ? updated : r)),
    );
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setFormSuccess(null);
    if (title.trim() === '') {
      setFormError('عنوان اشکال را بنویسید.');
      return;
    }
    if (section === '') {
      setFormError('بخش مربوط را انتخاب کنید.');
      return;
    }
    try {
      const created = await createBugReport({
        title: title.trim(),
        section,
        severity,
        description: description.trim(),
      });
      setReports((prev) => [created, ...prev]);
      setFormSuccess('گزارش شما ثبت شد؛ پاسخ مدیر در همین صفحه نمایش داده می‌شود.');
      setTitle('');
      setSection('');
      setDescription('');
      setSelectedId(created.id);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطا در ثبت گزارش');
    }
  }

  async function updateStatus(id: number, status: BugStatus) {
    try {
      const updated = await updateBugReportStatus(id, status);
      replaceReport(updated);
    } catch (err) {
      setFormError(
        err instanceof Error ? err.message : 'خطا در تغییر وضعیت',
      );
    }
  }

  async function handleReply(event: FormEvent) {
    event.preventDefault();
    if (!selected || replyText.trim() === '') return;
    try {
      const updated = await replyBugReport(selected.id, replyText.trim());
      replaceReport(updated);
      setReplyText('');
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطا در ارسال پاسخ');
    }
  }

  return (
    <div>
      <h1 className="page-title">اعلام اشکالات</h1>
      <p className="page-subtitle">
        اشکال‌های برنامه را گزارش کنید؛ پاسخ مدیر در همین صفحه نمایش داده می‌شود
      </p>

      <section className="detail-section form-section">
        <h2>گزارش اشکال جدید</h2>
        <form onSubmit={handleSubmit} className="form form-grid">
          <label className="field">
            <span>عنوان اشکال *</span>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="مثلاً: جست‌وجوی تجهیزات با کد سریال نتیجه نمی‌دهد"
            />
          </label>
          <label className="field">
            <span>بخش *</span>
            <ComboBox
              value={section}
              onChange={setSection}
              options={SECTIONS.map((s) => ({ value: s, label: s }))}
              placeholder="— انتخاب بخش —"
              ariaLabel="بخش"
            />
          </label>
          <label className="field">
            <span>شدت</span>
            <ComboBox
              value={severity}
              onChange={(v) => setSeverity(v as BugSeverity)}
              options={(
                Object.keys(SEVERITY_LABELS) as BugSeverity[]
              ).map((k) => ({ value: k, label: SEVERITY_LABELS[k] }))}
              allowClear={false}
              ariaLabel="شدت"
            />
          </label>
          <label className="field form-span">
            <span>توضیح کامل</span>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="دقیقاً چه اتفاقی می‌افتد و در کدام صفحه؟"
            />
          </label>
          {formError && <p className="form-error form-span">{formError}</p>}
          {formSuccess && (
            <p className="form-success form-span">{formSuccess}</p>
          )}
          <div className="form-span">
            <button className="btn" type="submit">
              ثبت گزارش
            </button>
          </div>
        </form>
      </section>

      <section className="detail-section">
        <h2>گزارش‌های ثبت‌شده ({toFaDigits(reports.length)})</h2>
        <div className="list-filters">
          <input
            className="search-input"
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="جست‌وجو در عنوان و توضیح…"
            aria-label="جست‌وجوی گزارش"
          />
          <ComboBox
            value={statusFilter}
            onChange={setStatusFilter}
            options={[
              { value: '', label: 'همه وضعیت‌ها' },
              ...(Object.keys(STATUS_LABELS) as BugStatus[]).map((k) => ({
                value: k,
                label: STATUS_LABELS[k],
              })),
            ]}
            ariaLabel="فیلتر وضعیت"
          />
        </div>
        {loading ? (
          <p className="empty-note">در حال بارگذاری…</p>
        ) : loadError ? (
          <p className="form-error">{loadError}</p>
        ) : reports.length === 0 ? (
          <p className="empty-note">گزارشی پیدا نشد.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>عنوان</th>
                  <th>بخش</th>
                  <th>شدت</th>
                  <th>ثبت‌کننده</th>
                  <th>وضعیت</th>
                  <th>تاریخ ثبت</th>
                </tr>
              </thead>
              <tbody>
                {reports.map((report) => (
                  <tr
                    key={report.id}
                    className="clickable-row"
                    onClick={() => setSelectedId(report.id)}
                  >
                    <td>{report.title}</td>
                    <td>{report.section}</td>
                    <td>
                      <span
                        className="pill"
                        style={{
                          backgroundColor: `${SEVERITY_COLORS[report.severity]}1a`,
                          color: SEVERITY_COLORS[report.severity],
                        }}
                      >
                        {SEVERITY_LABELS[report.severity]}
                      </span>
                    </td>
                    <td>{report.reporterName}</td>
                    <td>
                      <span
                        className="pill"
                        style={{
                          backgroundColor: `${STATUS_COLORS[report.status]}1a`,
                          color: STATUS_COLORS[report.status],
                        }}
                      >
                        {STATUS_LABELS[report.status]}
                      </span>
                    </td>
                    <td>{showJalaliDate(report.createdAt.slice(0, 10))}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {selected && (
        <section className="detail-section" aria-label="گفت‌وگوی گزارش">
          <div className="section-head">
            <h2>{selected.title}</h2>
            <button
              type="button"
              className="link-btn"
              onClick={() => setSelectedId(null)}
            >
              بستن
            </button>
          </div>
          <p className="form-note">
            {selected.section} • {selected.reporterName} •{' '}
            {showJalaliDate(selected.createdAt.slice(0, 10))} •{' '}
            {STATUS_LABELS[selected.status]}
          </p>
          <div className="bug-thread">
            <div className="bug-message">
              <div className="bug-message-head">
                <strong>{selected.reporterName}</strong>
                <span>{showJalaliDate(selected.createdAt.slice(0, 10))}</span>
              </div>
              <p>{selected.description || selected.title}</p>
            </div>
            {selected.replies.map((reply) => (
              <div
                key={reply.id}
                className={`bug-message${reply.isAdmin ? ' bug-message-admin' : ''}`}
              >
                <div className="bug-message-head">
                  <strong>{reply.authorName}</strong>
                  <span>{showJalaliDate(reply.createdAt.slice(0, 10))}</span>
                </div>
                <p>{reply.text}</p>
              </div>
            ))}
          </div>
          {canReply && selected.status === 'NEW' && (
            <button
              type="button"
              className="btn btn-small"
              onClick={() => updateStatus(selected.id, 'IN_REVIEW')}
            >
              در حال بررسی
            </button>
          )}
          {canReply && selected.status !== 'CLOSED' && (
            <form onSubmit={handleReply} className="form bug-reply-form">
              <label className="field">
                <span>پاسخ مدیر</span>
                <textarea
                  rows={3}
                  value={replyText}
                  onChange={(e) => setReplyText(e.target.value)}
                  placeholder="پاسخ را اینجا بنویسید…"
                />
              </label>
              <div>
                <button
                  className="btn"
                  type="submit"
                  disabled={replyText.trim() === ''}
                >
                  ارسال پاسخ
                </button>
              </div>
            </form>
          )}
          {selected.status === 'ANSWERED' &&
            (selected.reporterId === currentUserId || canReply) && (
              <button
                type="button"
                className="btn"
                onClick={() => updateStatus(selected.id, 'CLOSED')}
              >
                مشکل حل شد
              </button>
            )}
        </section>
      )}
    </div>
  );
}
