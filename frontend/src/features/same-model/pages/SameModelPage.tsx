import { useCallback, useEffect, useRef, useState } from 'react';
import {
  applySameModelPmPlan,
  createSameModelPmWorkOrders,
  downloadSameModelReportExcel,
  getSameModelGroup,
  getSameModelOptions,
  getSameModelReport,
  listSameModelGroups,
  previewSameModelAlert,
  previewSameModelPmPlan,
  previewSameModelPmWorkOrders,
  sendSameModelAlert,
} from '@/features/same-model/api.ts';
import type {
  SameModelAlertPreview,
  SameModelGroupDetail,
  SameModelGroupKey,
  SameModelGroupSummary,
  SameModelOptions,
  SameModelPreview,
  SameModelReport,
} from '@/features/same-model/types.ts';
import { NOTIFICATION_LOG_STATUS_LABELS } from '@/features/admin/labels.ts';
import { SAME_MODEL_ACTION_LABELS } from '@/features/same-model/labels.ts';
import { WORK_ORDER_PRIORITY_LABELS } from '@/features/work-orders/labels.ts';
import {
  formatMoney,
  formatMoneyShort,
  showJalaliDate,
  showJalaliDateTime,
  toFaDigits,
} from '@/shared/lib/format.ts';
import Icon from '@/shared/components/icons.tsx';
import { errorText } from '@/shared/lib/errors.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import {
  equipmentStatusTone,
  notificationTone,
  pmDueStateTone,
} from '@/shared/lib/status.ts';

interface SameModelPageProps {
  canManage: boolean;
  focusGroup?: SameModelGroupKey | null;
  onOpenEquipment: (id: number) => void;
}


function groupTitle(group: SameModelGroupSummary): string {
  return `${group.manufacturerName ? `${group.manufacturerName} ` : ''}${group.model}`;
}

function keyOf(group: SameModelGroupSummary): SameModelGroupKey {
  return {
    manufacturerId: group.manufacturerId ?? null,
    model: group.model,
    categoryId: group.categoryId ?? null,
  };
}

function sameKey(
  a: SameModelGroupKey | null,
  b: SameModelGroupSummary,
): boolean {
  return (
    !!a &&
    (a.manufacturerId ?? null) === (b.manufacturerId ?? null) &&
    a.model === b.model &&
    (a.categoryId ?? null) === (b.categoryId ?? null)
  );
}

/**
 * اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳): فهرست گروه‌های
 * سازنده+مدل+دسته با تعداد و بخش و وضعیت و PM معوق/نزدیک و
 * خرابی‌های اخیر، برنامه PM گروهی و دستور کار PM گروهی با
 * پیش‌نمایش و جلوگیری از تکراری، هشدار گروهی با متن قابل ویرایش و
 * لاگ ارسال، و گزارش گروهی با خروجی اکسل راست‌چین.
 */
export default function SameModelPage({
  canManage,
  focusGroup,
  onOpenEquipment,
}: SameModelPageProps) {
  const [report, setReport] = useState<SameModelReport | null>(null);
  const [groups, setGroups] = useState<SameModelGroupSummary[]>([]);
  const [options, setOptions] = useState<SameModelOptions | null>(null);
  const [multiOnly, setMultiOnly] = useState(true);
  const [query, setQuery] = useState('');
  const [selectedKey, setSelectedKeyState] =
    useState<SameModelGroupKey | null>(focusGroup ?? null);
  // load در closure مقدار قدیمی selectedKey را می‌دید و بعد از هر اقدام
  // به گروه اول برمی‌گشت؛ کلید جاری در ref هم نگه داشته می‌شود.
  const selectedKeyRef = useRef<SameModelGroupKey | null>(
    focusGroup ?? null,
  );
  const setSelectedKey = useCallback((key: SameModelGroupKey | null) => {
    selectedKeyRef.current = key;
    setSelectedKeyState(key);
  }, []);
  const [detail, setDetail] = useState<SameModelGroupDetail | null>(null);
  const [checked, setChecked] = useState<Record<number, boolean>>({});
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  // فرم برنامه PM گروهی
  const [intervalDays, setIntervalDays] = useState('90');
  const [firstDueDate, setFirstDueDate] = useState('');
  const [onlyWithoutPlan, setOnlyWithoutPlan] = useState(true);
  const [pmPlanPreview, setPmPlanPreview] =
    useState<SameModelPreview | null>(null);

  // فرم دستور کار PM گروهی
  const [assignedToId, setAssignedToId] = useState('');
  const [priority, setPriority] = useState('MEDIUM');
  const [woNote, setWoNote] = useState('');
  const [pmWoPreview, setPmWoPreview] = useState<SameModelPreview | null>(
    null,
  );

  // فرم هشدار گروهی
  const [alertTitle, setAlertTitle] = useState('');
  const [alertMessage, setAlertMessage] = useState('');
  const [includeSupervisors, setIncludeSupervisors] = useState(true);
  const [alertPreview, setAlertPreview] =
    useState<SameModelAlertPreview | null>(null);

  const loadDetail = useCallback(async (key: SameModelGroupKey) => {
    const data = await getSameModelGroup(key);
    setDetail(data);
    setChecked(
      Object.fromEntries(data.members.map((m) => [m.equipmentId, true])),
    );
    setAlertTitle(data.defaultAlertTitle);
    setAlertMessage(data.defaultAlertMessage);
    setPmPlanPreview(null);
    setPmWoPreview(null);
    setAlertPreview(null);
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [reportData, groupData, optionData] = await Promise.all([
        getSameModelReport(),
        listSameModelGroups(multiOnly, query),
        getSameModelOptions(),
      ]);
      setReport(reportData);
      setGroups(groupData);
      setOptions(optionData);
      const currentKey = selectedKeyRef.current;
      const key =
        currentKey && groupData.some((g) => sameKey(currentKey, g))
          ? currentKey
          : groupData.length > 0
            ? keyOf(groupData[0])
            : null;
      setSelectedKey(key);
      if (key) await loadDetail(key);
      else setDetail(null);
    } catch (err) {
      setError(errorText(err, 'دریافت گروه‌های هم‌مدل ممکن نشد.'));
    } finally {
      setLoading(false);
    }
  }, [multiOnly, query, loadDetail, setSelectedKey]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    if (focusGroup) {
      setSelectedKey(focusGroup);
      loadDetail(focusGroup).catch((err: unknown) =>
        setError(errorText(err, 'دریافت جزئیات گروه هم‌مدل ممکن نشد.')),
      );
    }
  }, [focusGroup, loadDetail]);

  async function selectGroup(group: SameModelGroupSummary) {
    const key = keyOf(group);
    setSelectedKey(key);
    setError(null);
    setSuccess(null);
    try {
      await loadDetail(key);
    } catch (err) {
      setError(errorText(err, 'دریافت جزئیات گروه هم‌مدل ممکن نشد.'));
    }
  }

  function selectedIds(): number[] {
    if (!detail) return [];
    return detail.members
      .filter((m) => checked[m.equipmentId])
      .map((m) => m.equipmentId);
  }

  async function run(
    action: () => Promise<string>,
    reload = true,
  ) {
    setBusy(true);
    setError(null);
    setSuccess(null);
    try {
      const message = await action();
      setSuccess(message);
      // پیش‌نمایش‌ها نباید صفحه را تازه کنند وگرنه خود پیش‌نمایش و
      // فعال‌شدن دکمه ثبت از بین می‌رود.
      if (reload) await load();
    } catch (err) {
      setError(errorText(err, 'انجام اقدام گروهی ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  if (loading && !report) {
    return <p className="loading">در حال دریافت گروه‌های هم‌مدل…</p>;
  }

  return (
    <div className="samemodel-page">
      <div className="page-head">
        <div>
          <h1>اقدام گروهی دستگاه‌های هم‌مدل</h1>
          <p className="page-subtitle">
            گروه‌بندی با سازنده و مدل و دسته؛ برنامه PM و دستور کار PM و
            هشدار برای همه دستگاه‌های یک مدل با پیش‌نمایش قبل از ثبت.
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              run(async () => {
                await downloadSameModelReportExcel();
                return 'گزارش اکسل همه گروه‌های هم‌مدل دانلود شد.';
              })
            }
          >
            <Icon name="chart" /> اکسل گزارش همه گروه‌ها
          </button>
        </div>
      </div>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
        </div>
      )}
      {success && (
        <div className="success-box" role="status">
          <p>{success}</p>
        </div>
      )}

      {report && (
        <div className="stats-strip">
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.multiGroupCount)}
            </span>
            <span className="stat-label">گروه هم‌مدل (۲+ دستگاه)</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.equipmentInGroups)}
            </span>
            <span className="stat-label">دستگاه عضو گروه‌ها</span>
          </div>
          <div
            className={`stat-card${report.pmOverdue > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">{toFaDigits(report.pmOverdue)}</span>
            <span className="stat-label">PM معوق گروه‌ها</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.pmDueSoon)}</span>
            <span className="stat-label">PM نزدیک (تا ۳۰ روز)</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.pmWithoutPlan)}
            </span>
            <span className="stat-label">بدون برنامه PM</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.recentFailures90d)}
            </span>
            <span className="stat-label">خرابی ۹۰ روز اخیر</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {formatMoneyShort(report.partsCostTotal)}
            </span>
            <span className="stat-label">هزینه قطعات گروه‌ها</span>
          </div>
        </div>
      )}

      <section className="detail-section">
        <h2>گروه‌های هم‌مدل</h2>
        <div className="loaner-filters">
          <label className="field loaner-search">
            <span>جستجو (سازنده، مدل، دسته، بخش)</span>
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="مثلاً IntelliVue"
            />
          </label>
          <label className="field">
            <span>نمایش</span>
            <select
              value={multiOnly ? 'multi' : 'all'}
              onChange={(e) => setMultiOnly(e.target.value === 'multi')}
            >
              <option value="multi">فقط گروه‌های ۲ دستگاه به بالا</option>
              <option value="all">همه مدل‌ها (تک‌دستگاهی هم)</option>
            </select>
          </label>
        </div>
        {groups.length === 0 ? (
          <p className="empty-note">
            گروه هم‌مدلی با این جستجو پیدا نشد؛ دستگاه‌هایی که سازنده و
            مدل و دسته یکسان داشته باشند اینجا یک گروه می‌شوند.
          </p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>گروه هم‌مدل</th>
                  <th>دسته</th>
                  <th>تعداد</th>
                  <th>بخش‌ها</th>
                  <th>وضعیت‌ها</th>
                  <th>PM معوق</th>
                  <th>PM نزدیک</th>
                  <th>بدون برنامه</th>
                  <th>خرابی اخیر</th>
                  <th>هزینه قطعات</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {groups.map((group) => (
                  <tr
                    key={`${group.manufacturerId ?? ''}|${group.model}|${group.categoryId ?? ''}`}
                    className={
                      sameKey(selectedKey, group) ? 'samemodel-selected' : ''
                    }
                  >
                    <td>
                      <strong>{groupTitle(group)}</strong>
                    </td>
                    <td>{group.categoryName ?? '—'}</td>
                    <td>{toFaDigits(group.equipmentCount)}</td>
                    <td>{group.locationNames.join('، ') || '—'}</td>
                    <td>
                      <span className="status-legend">
                        {group.statusCounts.map((c) => (
                          <StatusBadge
                            key={c.status}
                            tone={equipmentStatusTone(c.status)}
                            label={`${c.statusLabel}: ${toFaDigits(c.count)}`}
                          />
                        ))}
                      </span>
                    </td>
                    <td>
                      {group.pmOverdue > 0 ? (
                        <StatusBadge
                          tone="danger"
                          label={`${toFaDigits(group.pmOverdue)} معوق`}
                        />
                      ) : (
                        '—'
                      )}
                    </td>
                    <td>
                      {group.pmDueSoon > 0 ? (
                        <StatusBadge
                          tone="warning"
                          label={`${toFaDigits(group.pmDueSoon)} نزدیک سررسید`}
                        />
                      ) : (
                        toFaDigits(group.pmDueSoon)
                      )}
                    </td>
                    <td>
                      {group.pmWithoutPlan > 0 ? (
                        <StatusBadge
                          tone="muted"
                          label={`${toFaDigits(group.pmWithoutPlan)} بدون برنامه`}
                        />
                      ) : (
                        toFaDigits(group.pmWithoutPlan)
                      )}
                    </td>
                    <td>
                      {toFaDigits(group.recentFailures90d)} در ۹۰ روز
                      {group.lastFailureAt
                        ? ` (آخرین: ${showJalaliDateTime(group.lastFailureAt)})`
                        : ''}
                    </td>
                    <td>{formatMoney(group.partsCostTotal)}</td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline"
                        onClick={() => void selectGroup(group)}
                      >
                        مشاهده و اقدام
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
        <section className="detail-section">
          <div className="page-head">
            <h2>گروه {groupTitle(detail.summary)}</h2>
            <div className="page-head-actions">
              <button
                type="button"
                className="btn btn-outline"
                disabled={busy}
                onClick={() =>
                  run(async () => {
                    await downloadSameModelReportExcel(
                      keyOf(detail.summary),
                    );
                    return 'گزارش اکسل این گروه دانلود شد.';
                  })
                }
              >
                اکسل این گروه
              </button>
            </div>
          </div>
          <p className="page-subtitle">
            {toFaDigits(detail.summary.equipmentCount)} دستگاه در بخش‌های{' '}
            {detail.summary.locationNames.join('، ')}؛ PM معوق{' '}
            {toFaDigits(detail.summary.pmOverdue)}، نزدیک{' '}
            {toFaDigits(detail.summary.pmDueSoon)}، بدون برنامه{' '}
            {toFaDigits(detail.summary.pmWithoutPlan)}، دستور کار PM باز{' '}
            {toFaDigits(detail.summary.openPmWorkOrders)}، خرابی ۹۰ روز
            اخیر {toFaDigits(detail.summary.recentFailures90d)}.
          </p>

          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>انتخاب</th>
                  <th>کد</th>
                  <th>دستگاه</th>
                  <th>سریال</th>
                  <th>وضعیت</th>
                  <th>بخش</th>
                  <th>مسئول</th>
                  <th>وضعیت PM</th>
                  <th>سررسید PM</th>
                  <th>خرابی ۱۲ ماه</th>
                  <th>هزینه قطعات</th>
                </tr>
              </thead>
              <tbody>
                {detail.members.map((member) => (
                  <tr key={member.equipmentId}>
                    <td>
                      <input
                        type="checkbox"
                        checked={!!checked[member.equipmentId]}
                        onChange={(e) =>
                          setChecked((prev) => ({
                            ...prev,
                            [member.equipmentId]: e.target.checked,
                          }))
                        }
                        aria-label={`انتخاب ${member.code}`}
                      />
                    </td>
                    <td>
                      <button
                        type="button"
                        className="back-link"
                        onClick={() => onOpenEquipment(member.equipmentId)}
                      >
                        {member.code}
                      </button>
                    </td>
                    <td>{member.name}</td>
                    <td dir="ltr">{member.serialNo ?? '—'}</td>
                    <td>
                      <StatusBadge
                        tone={equipmentStatusTone(member.status)}
                        label={member.statusLabel}
                      />
                    </td>
                    <td>{member.locationName ?? '—'}</td>
                    <td>{member.responsibleName ?? '—'}</td>
                    <td>
                      <StatusBadge
                        tone={pmDueStateTone(member.pmState)}
                        label={`${member.pmStateLabel}${member.openPmWorkOrderNo ? ` · ${member.openPmWorkOrderNo}` : ''}`}
                      />
                    </td>
                    <td>
                      {member.pmNextDueDate
                        ? `${showJalaliDate(member.pmNextDueDate)}${
                            member.pmDaysLeft != null
                              ? member.pmDaysLeft < 0
                                ? ` (${toFaDigits(-member.pmDaysLeft)} روز معوق)`
                                : ` (${toFaDigits(member.pmDaysLeft)} روز مانده)`
                              : ''
                          }`
                        : '—'}
                    </td>
                    <td>{toFaDigits(member.failures12m)}</td>
                    <td>{formatMoney(member.partsCost)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="field-hint">
            اقدام‌های زیر روی دستگاه‌های تیک‌خورده انجام می‌شود؛ پیش‌نمایش
            قبل از ثبت نشان می‌دهد برای هر دستگاه چه اتفاقی می‌افتد و کدام
            رد می‌شود.
          </p>

          {detail.recentFailures.length > 0 && (
            <>
              <h3>خرابی‌های اخیر گروه</h3>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>دستور کار</th>
                      <th>دستگاه</th>
                      <th>حالت خرابی</th>
                      <th>علت خرابی</th>
                      <th>تاریخ</th>
                      <th>هزینه قطعات</th>
                    </tr>
                  </thead>
                  <tbody>
                    {detail.recentFailures.map((failure) => (
                      <tr key={failure.workOrderId}>
                        <td>{failure.woNo}</td>
                        <td>
                          {failure.equipmentCode} — {failure.equipmentName}
                        </td>
                        <td>{failure.failureModeName ?? '—'}</td>
                        <td>{failure.failureCauseName ?? '—'}</td>
                        <td>{showJalaliDateTime(failure.openedAt)}</td>
                        <td>{formatMoney(failure.partsCost)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}

          {!canManage && (
            <p className="empty-note">
              اقدام گروهی (برنامه PM، دستور کار PM و هشدار) فقط برای
              سرپرست نت و مدیر سیستم است؛ شما فهرست و گزارش را می‌بینید.
            </p>
          )}

          {canManage && (
            <>
              <h3>برنامه PM گروهی</h3>
              <div className="loaner-form-grid">
                <label className="field">
                  <span>فاصله PM (روز)</span>
                  <input
                    type="number"
                    min={1}
                    value={intervalDays}
                    onChange={(e) => setIntervalDays(e.target.value)}
                  />
                </label>
                <label className="field">
                  <span>سررسید بعدی</span>
                  <input
                    type="date"
                    value={firstDueDate}
                    onChange={(e) => setFirstDueDate(e.target.value)}
                  />
                  {firstDueDate && (
                    <span className="field-hint">
                      {showJalaliDate(firstDueDate)}
                    </span>
                  )}
                </label>
                <label className="field">
                  <span>دامنه</span>
                  <select
                    value={onlyWithoutPlan ? 'without' : 'all'}
                    onChange={(e) =>
                      setOnlyWithoutPlan(e.target.value === 'without')
                    }
                  >
                    <option value="without">
                      فقط دستگاه‌های بدون برنامه PM
                    </option>
                    <option value="all">
                      همه انتخاب‌شده‌ها (تنظیم برنامه موجود هم)
                    </option>
                  </select>
                </label>
              </div>
              <div className="page-head-actions">
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={() =>
                    run(async () => {
                      const preview = await previewSameModelPmPlan({
                        group: keyOf(detail.summary),
                        intervalDays: Number(intervalDays),
                        firstDueDate,
                        onlyWithoutPlan,
                        equipmentIds: selectedIds(),
                      });
                      setPmPlanPreview(preview);
                      return `پیش‌نمایش برنامه PM: ${toFaDigits(preview.willApply)} دستگاه اعمال و ${toFaDigits(preview.willSkip)} دستگاه رد می‌شود.`;
                    }, false)
                  }
                >
                  پیش‌نمایش برنامه PM
                </button>
                <button
                  type="button"
                  className="btn"
                  disabled={busy || !pmPlanPreview}
                  onClick={() =>
                    run(async () => {
                      const result = await applySameModelPmPlan({
                        group: keyOf(detail.summary),
                        intervalDays: Number(intervalDays),
                        firstDueDate,
                        onlyWithoutPlan,
                        equipmentIds: selectedIds(),
                      });
                      return result.action.summary ?? 'برنامه PM گروهی ثبت شد.';
                    })
                  }
                >
                  ثبت برنامه PM گروهی
                </button>
              </div>
              {pmPlanPreview && <PreviewRows preview={pmPlanPreview} />}

              <h3>دستور کار PM گروهی</h3>
              <div className="loaner-form-grid">
                <label className="field">
                  <span>ارجاع به تکنسین</span>
                  <select
                    value={assignedToId}
                    onChange={(e) => setAssignedToId(e.target.value)}
                  >
                    <option value="">بدون ارجاع</option>
                    {(options?.technicians ?? []).map((tech) => (
                      <option key={tech.id} value={tech.id}>
                        {tech.fullName}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field">
                  <span>اولویت</span>
                  <select
                    value={priority}
                    onChange={(e) => setPriority(e.target.value)}
                  >
                    {Object.entries(WORK_ORDER_PRIORITY_LABELS).map(
                      ([value, label]) => (
                        <option key={value} value={value}>
                          {label}
                        </option>
                      ),
                    )}
                  </select>
                </label>
                <label className="field">
                  <span>توضیح برای تکنسین</span>
                  <input
                    value={woNote}
                    onChange={(e) => setWoNote(e.target.value)}
                    placeholder="مثلاً بررسی کانکتور سنسور همه هم‌مدل‌ها"
                  />
                </label>
              </div>
              <div className="page-head-actions">
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={() =>
                    run(async () => {
                      const preview = await previewSameModelPmWorkOrders({
                        group: keyOf(detail.summary),
                        assignedToId: assignedToId
                          ? Number(assignedToId)
                          : null,
                        priority,
                        note: woNote,
                        equipmentIds: selectedIds(),
                      });
                      setPmWoPreview(preview);
                      return `پیش‌نمایش دستور کار PM: ${toFaDigits(preview.willApply)} ساخته و ${toFaDigits(preview.willSkip)} رد می‌شود (تکراری ساخته نمی‌شود).`;
                    }, false)
                  }
                >
                  پیش‌نمایش دستور کار PM
                </button>
                <button
                  type="button"
                  className="btn"
                  disabled={busy || !pmWoPreview}
                  onClick={() =>
                    run(async () => {
                      const result = await createSameModelPmWorkOrders({
                        group: keyOf(detail.summary),
                        assignedToId: assignedToId
                          ? Number(assignedToId)
                          : null,
                        priority,
                        note: woNote,
                        equipmentIds: selectedIds(),
                      });
                      return result.action.summary ?? 'دستور کارهای PM ساخته شد.';
                    })
                  }
                >
                  ساخت دستور کار PM گروهی
                </button>
              </div>
              {pmWoPreview && <PreviewRows preview={pmWoPreview} />}

              <h3>هشدار گروهی به مسئولان دستگاه‌ها</h3>
              <div className="missing-form">
                <label className="field">
                  <span>عنوان هشدار</span>
                  <input
                    value={alertTitle}
                    onChange={(e) => setAlertTitle(e.target.value)}
                  />
                </label>
                <label className="field">
                  <span>متن هشدار (قابل ویرایش)</span>
                  <textarea
                    rows={4}
                    value={alertMessage}
                    onChange={(e) => setAlertMessage(e.target.value)}
                  />
                </label>
                <label className="field">
                  <span>گیرنده‌ها</span>
                  <select
                    value={includeSupervisors ? 'with' : 'without'}
                    onChange={(e) =>
                      setIncludeSupervisors(e.target.value === 'with')
                    }
                  >
                    <option value="with">
                      مسئولان دستگاه‌ها و سرپرست نت
                    </option>
                    <option value="without">فقط مسئولان دستگاه‌ها</option>
                  </select>
                  <span className="field-hint">
                    اعلان داخل برنامه و ایمیل/پیامک از مسیر یادآوری سررسید
                    می‌رود؛ حالت تست یادآوری رعایت می‌شود و لاگ ارسال ثبت
                    می‌شود.
                  </span>
                </label>
              </div>
              <div className="page-head-actions">
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={() =>
                    run(async () => {
                      const preview = await previewSameModelAlert({
                        group: keyOf(detail.summary),
                        title: alertTitle,
                        message: alertMessage,
                        includeSupervisors,
                        equipmentIds: selectedIds(),
                      });
                      setAlertPreview(preview);
                      return `پیش‌نمایش هشدار: ${toFaDigits(preview.recipients.length)} گیرنده برای ${toFaDigits(preview.willApply)} دستگاه.`;
                    }, false)
                  }
                >
                  پیش‌نمایش گیرنده‌ها
                </button>
                <button
                  type="button"
                  className="btn"
                  disabled={busy || !alertPreview}
                  onClick={() =>
                    run(async () => {
                      const result = await sendSameModelAlert({
                        group: keyOf(detail.summary),
                        title: alertTitle,
                        message: alertMessage,
                        includeSupervisors,
                        equipmentIds: selectedIds(),
                      });
                      return (
                        result.action.summary ?? 'هشدار گروهی فرستاده شد.'
                      );
                    })
                  }
                >
                  ارسال هشدار گروهی
                </button>
              </div>
              {alertPreview && (
                <>
                  <PreviewRows preview={alertPreview} />
                  <div className="table-wrap">
                    <table>
                      <thead>
                        <tr>
                          <th>گیرنده</th>
                          <th>نقش</th>
                          <th>دستگاه‌های او</th>
                          <th>موبایل</th>
                          <th>ایمیل</th>
                        </tr>
                      </thead>
                      <tbody>
                        {alertPreview.recipients.map((recipient) => (
                          <tr key={recipient.userId}>
                            <td>{recipient.fullName}</td>
                            <td>{recipient.roleName ?? '—'}</td>
                            <td>
                              {recipient.equipmentCodes.join('، ') || '—'}
                            </td>
                            <td>{recipient.hasMobile ? 'دارد' : 'ندارد'}</td>
                            <td>{recipient.hasEmail ? 'دارد' : 'ندارد'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </>
              )}
            </>
          )}

          <h3>سابقه اقدام‌های گروهی</h3>
          {detail.actions.length === 0 ? (
            <p className="empty-note">
              هنوز اقدام گروهی روی این گروه انجام نشده است.
            </p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>تاریخ</th>
                    <th>نوع اقدام</th>
                    <th>خلاصه</th>
                    <th>دستگاه‌ها</th>
                    <th>انجام‌دهنده</th>
                  </tr>
                </thead>
                <tbody>
                  {detail.actions.map((action) => (
                    <tr key={action.id}>
                      <td>{showJalaliDateTime(action.createdAt)}</td>
                      <td>
                        {SAME_MODEL_ACTION_LABELS[action.actionType] ??
                          action.actionTypeLabel}
                      </td>
                      <td>{action.summary ?? action.title ?? '—'}</td>
                      <td>{action.equipmentCodes ?? '—'}</td>
                      <td>{action.actorName ?? '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <h3>لاگ ارسال هشدارهای گروهی</h3>
          {detail.noticeLogs.length === 0 ? (
            <p className="empty-note">لاگ ارسالی برای این گروه نیست.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>تاریخ</th>
                    <th>گیرنده</th>
                    <th>مقصد</th>
                    <th>کانال</th>
                    <th>وضعیت</th>
                  </tr>
                </thead>
                <tbody>
                  {detail.noticeLogs.map((log) => (
                    <tr key={log.id}>
                      <td>{showJalaliDateTime(log.createdAt)}</td>
                      <td>{log.recipientName ?? '—'}</td>
                      <td dir="ltr">{log.destination ?? '—'}</td>
                      <td>{log.channel === 'SMS' ? 'پیامک' : 'ایمیل'}</td>
                      <td>
                        <StatusBadge
                          tone={notificationTone(log.status)}
                          label={
                            NOTIFICATION_LOG_STATUS_LABELS[log.status] ??
                            log.status
                          }
                        />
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

function PreviewRows({ preview }: { preview: SameModelPreview }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>کد</th>
            <th>دستگاه</th>
            <th>بخش</th>
            <th>نتیجه پیش‌نمایش</th>
            <th>دلیل</th>
          </tr>
        </thead>
        <tbody>
          {preview.rows.map((row) => (
            <tr key={row.equipmentId}>
              <td>{row.code}</td>
              <td>
                {row.name}{' '}
                <StatusBadge
                  tone={equipmentStatusTone(row.status)}
                  label={row.statusLabel}
                />
              </td>
              <td>{row.locationName ?? '—'}</td>
              <td>
                <StatusBadge
                  tone={row.action === 'SKIP' ? 'muted' : 'success'}
                  label={row.actionLabel}
                />
              </td>
              <td>{row.reason}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
