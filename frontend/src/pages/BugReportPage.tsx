import { useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import { showJalaliDate, toFaDigits } from '../labels.ts';
import ComboBox from '../components/ComboBox.tsx';

// داده نمایشی — فرانت‌اند اول؛ بعد از تایید ظاهر، به بک‌اند وصل می‌شود
// (مهاجرت V7: جدول‌های bug_reports و bug_report_replies).
type BugSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
type BugStatus = 'NEW' | 'IN_REVIEW' | 'ANSWERED' | 'CLOSED';

interface BugReply {
  id: number;
  authorName: string;
  isAdmin: boolean;
  text: string;
  createdAt: string;
}

interface BugReport {
  id: number;
  title: string;
  section: string;
  severity: BugSeverity;
  description: string;
  reporterId: number;
  reporterName: string;
  status: BugStatus;
  createdAt: string;
  replies: BugReply[];
}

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

const MOCK_REPORTS: BugReport[] = [
  {
    id: 1,
    title: 'سررسید تقویم نت یک روز عقب‌تر است',
    section: 'تقویم نت',
    severity: 'HIGH',
    description:
      'سررسید سرویس دوره‌ای ونتیلاتور ICU در تقویم یک روز دیرتر از تاریخ واقعی نشان داده می‌شود؛ در فهرست سرویس‌ها تاریخ درست است.',
    reporterId: 2,
    reporterName: 'محمد کریمی',
    status: 'NEW',
    createdAt: '2026-12-03',
    replies: [],
  },
  {
    id: 2,
    title: 'جست‌وجوی تجهیزات با کد سریال نتیجه نمی‌دهد',
    section: 'تجهیزات',
    severity: 'MEDIUM',
    description:
      'در لیست تجهیزات، جست‌وجو با شماره سریال دستگاه هیچ نتیجه‌ای نمی‌دهد؛ با نام و کد دستگاه جست‌وجو کار می‌کند.',
    reporterId: 3,
    reporterName: 'سارا احمدی',
    status: 'IN_REVIEW',
    createdAt: '2026-12-02',
    replies: [],
  },
  {
    id: 3,
    title: 'دکمه تغییر رمز بعد از ورود دوباره دیده نمی‌شود',
    section: 'ورود',
    severity: 'LOW',
    description:
      'بعد از خروج و ورود دوباره، دکمه «تغییر رمز» در سربرگ دیده نمی‌شود تا وقتی صفحه را تازه‌سازی کنم.',
    reporterId: 4,
    reporterName: 'مریم حسینی',
    status: 'NEW',
    createdAt: '2026-12-01',
    replies: [],
  },
  {
    id: 4,
    title: 'گزارش اعتباربخشی CSV خالی دانلود می‌شود',
    section: 'گزارش‌ها',
    severity: 'CRITICAL',
    description:
      'خروجی CSV گزارش اعتباربخشی فقط سربرگ دارد و هیچ ردیفی ندارد؛ در حالی که در صفحه گزارش، اعداد نمایش داده می‌شوند.',
    reporterId: 1,
    reporterName: 'علی رضایی',
    status: 'ANSWERED',
    createdAt: '2026-11-30',
    replies: [
      {
        id: 1,
        authorName: 'مدیر سیستم',
        isAdmin: true,
        text: 'بررسی شد؛ مشکل از خروجی CSV بود و اصلاح شد. لطفاً دوباره دانلود کنید و نتیجه را بگویید.',
        createdAt: '2026-12-01',
      },
    ],
  },
];

interface BugReportPageProps {
  currentUserId: number;
  currentUserName: string;
  // مدیر و سرپرست نت همه گزارش‌ها را می‌بینند و پاسخ می‌دهند؛
  // کاربر عادی فقط گزارش‌های خودش را می‌بیند.
  canReply: boolean;
}

export default function BugReportPage({
  currentUserId,
  currentUserName,
  canReply,
}: BugReportPageProps) {
  const [reports, setReports] = useState<BugReport[]>(MOCK_REPORTS);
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

  const visibleReports = useMemo(
    () =>
      canReply
        ? reports
        : reports.filter((r) => r.reporterId === currentUserId),
    [reports, canReply, currentUserId],
  );

  const filteredReports = useMemo(() => {
    const q = search.trim();
    return visibleReports.filter(
      (r) =>
        (statusFilter === '' || r.status === statusFilter) &&
        (q === '' || r.title.includes(q) || r.description.includes(q)),
    );
  }, [visibleReports, search, statusFilter]);

  const selected = useMemo(
    () => reports.find((r) => r.id === selectedId) ?? null,
    [reports, selectedId],
  );

  function handleSubmit(event: FormEvent) {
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
    const today = new Date().toISOString().slice(0, 10);
    const nextId = reports.reduce((max, r) => Math.max(max, r.id), 0) + 1;
    const created: BugReport = {
      id: nextId,
      title: title.trim(),
      section,
      severity,
      description: description.trim(),
      reporterId: currentUserId,
      reporterName: currentUserName,
      status: 'NEW',
      createdAt: today,
      replies: [],
    };
    setReports((prev) => [created, ...prev]);
    setFormSuccess('گزارش شما ثبت شد؛ پاسخ مدیر در همین صفحه نمایش داده می‌شود.');
    setTitle('');
    setSection('');
    setDescription('');
    setSelectedId(nextId);
  }

  function updateStatus(id: number, status: BugStatus) {
    setReports((prev) =>
      prev.map((r) => (r.id === id ? { ...r, status } : r)),
    );
  }

  function handleReply(event: FormEvent) {
    event.preventDefault();
    if (!selected || replyText.trim() === '') return;
    const today = new Date().toISOString().slice(0, 10);
    const nextReplyId = selected.replies.reduce(
      (max, r) => Math.max(max, r.id),
      0,
    ) + 1;
    setReports((prev) =>
      prev.map((r) =>
        r.id === selected.id
          ? {
              ...r,
              status: 'ANSWERED',
              replies: [
                ...r.replies,
                {
                  id: nextReplyId,
                  authorName: currentUserName,
                  isAdmin: true,
                  text: replyText.trim(),
                  createdAt: today,
                },
              ],
            }
          : r,
      ),
    );
    setReplyText('');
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
        <h2>گزارش‌های ثبت‌شده ({toFaDigits(filteredReports.length)})</h2>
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
        {filteredReports.length === 0 ? (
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
                {filteredReports.map((report) => (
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
                    <td>{showJalaliDate(report.createdAt)}</td>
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
            {showJalaliDate(selected.createdAt)} •{' '}
            {STATUS_LABELS[selected.status]}
          </p>
          <div className="bug-thread">
            <div className="bug-message">
              <div className="bug-message-head">
                <strong>{selected.reporterName}</strong>
                <span>{showJalaliDate(selected.createdAt)}</span>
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
                  <span>{showJalaliDate(reply.createdAt)}</span>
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
