import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  downloadAccreditationCsv,
  downloadAccreditationDocumentsZip,
  downloadAccreditationPackExcel,
  downloadAccreditationPackPdf,
  downloadAttachmentFile,
  getAccreditationOptions,
  getAccreditationPack,
  updateAccreditationSettings,
} from '@/features/reports/api.ts';
import type { AccreditationOptions, AccreditationPack } from '@/features/reports/types.ts';
import { showFileSize, showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';
import {
  RANGE_LABELS,
  parseJalaliInput,
  rangeOf,
  type RangeKey,
} from '@/shared/lib/jalali.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { accreditationTone } from '@/shared/lib/status.ts';

/**
 * صفحه «بسته اسناد اعتباربخشی» (گام ۱۷): تولید بسته در لحظه از داده
 * واقعی برنامه با بازه شمسی و فیلتر بخش/دسته، چک‌لیست آمادگی با
 * وضعیت کامل/ناقص/معوق و لینک صفحه اصلاح، شاخص‌های بازرس با تعریف،
 * فهرست اسناد پیوست هر دستگاه با دانلود تکی و یکجای zip و خروجی
 * اکسل راست‌چین چندشیتی و PDF فارسی چاپ‌پذیر. نام بیمارستان و واحد
 * سربرگ از تنظیم همین صفحه می‌آید.
 */



const STATUS_LABELS: Record<string, string> = {
  COMPLETE: 'کامل',
  INCOMPLETE: 'ناقص',
  OVERDUE: 'معوق',
};





function faValue(value: string): string {
  return toFaDigits(value.replace('.', '٫'));
}

export default function ReportsPage({
  onNavigate,
  onOpenEquipment,
}: {
  onNavigate?: (route: string) => void;
  onOpenEquipment?: (id: number) => void;
}) {
  const [options, setOptions] = useState<AccreditationOptions | null>(null);
  const [pack, setPack] = useState<AccreditationPack | null>(null);
  const [rangeKey, setRangeKey] = useState<RangeKey>('months12');
  const [customFrom, setCustomFrom] = useState('');
  const [customTo, setCustomTo] = useState('');
  const [locationId, setLocationId] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [selected, setSelected] = useState<Set<number>>(new Set());
  const [hospitalName, setHospitalName] = useState('');
  const [unitName, setUnitName] = useState('');
  const [settingsMessage, setSettingsMessage] = useState<string | null>(null);

  const range = useMemo(() => {
    if (rangeKey !== 'custom') return rangeOf(rangeKey);
    const from = parseJalaliInput(customFrom);
    const to = parseJalaliInput(customTo);
    return from && to ? { from, to } : null;
  }, [rangeKey, customFrom, customTo]);

  const filters = useMemo(
    () =>
      range
        ? {
            ...range,
            locationId: locationId ? Number(locationId) : null,
            categoryId: categoryId ? Number(categoryId) : null,
          }
        : null,
    [range, locationId, categoryId],
  );

  const load = useCallback(async () => {
    if (!filters) {
      setError('بازه شمسی را درست بنویسید؛ مثل ۱۴۰۵/۰۱/۰۱ تا ۱۴۰۵/۱۲/۲۹.');
      return;
    }
    setLoading(true);
    try {
      const result = await getAccreditationPack(filters);
      setPack(result);
      setSelected(new Set());
      setHospitalName(result.settings.hospitalName);
      setUnitName(result.settings.unitName);
      setError(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'تولید بسته اسناد ممکن نشد.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    getAccreditationOptions().then(setOptions).catch(() => setOptions(null));
  }, []);

  useEffect(() => {
    void load();
    // فقط بار اول خودکار تولید شود؛ بعدش با دکمه «تولید بسته».
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function runBusy(key: string, action: () => Promise<void>) {
    setBusy(key);
    setError(null);
    try {
      await action();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'دانلود ممکن نشد.');
    } finally {
      setBusy(null);
    }
  }

  async function saveSettings() {
    setSettingsMessage(null);
    await runBusy('settings', async () => {
      const saved = await updateAccreditationSettings(hospitalName, unitName);
      setPack((prev) => (prev ? { ...prev, settings: saved } : prev));
      setSettingsMessage('نام بیمارستان و واحد سربرگ ذخیره شد.');
    });
  }

  function toggleSelected(id: number) {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  const allSelected =
    pack != null && pack.attachments.length > 0 &&
    selected.size === pack.attachments.length;

  return (
    <div className="accreditation-page">
      <h1 className="page-title">بسته اسناد اعتباربخشی</h1>
      <p className="page-subtitle">
        بسته در لحظه از داده ثبت‌شده برنامه تولید می‌شود: چک‌لیست آمادگی،
        شاخص‌های بازرس با تعریف، جدول کامل شناسنامه و PM و کالیبراسیون و
        کلاس خطر/AEM و فراخوان و قرارداد و دستور کار و اسناد پیوست و
        پیدا‌نشده/UTL/اسقاط، با خروجی اکسل و PDF. بازه شمسی فعالیت‌های دوره
        را می‌برد و معوق‌ها و پوشش جاری همین لحظه سنجیده می‌شوند.
      </p>

      <section className="detail-section">
        <h2>تولید بسته</h2>
        <div className="chip-row" role="group" aria-label="بازه گزارش">
          {(Object.keys(RANGE_LABELS) as RangeKey[]).map((key) => (
            <button key={key} type="button"
              className={rangeKey === key ? 'chip active' : 'chip'}
              onClick={() => setRangeKey(key)}>
              {RANGE_LABELS[key]}
            </button>
          ))}
        </div>
        <div className="form-grid">
          {rangeKey === 'custom' && (
            <>
              <label className="field">
                <span>از تاریخ شمسی</span>
                <input value={customFrom}
                  onChange={(e) => setCustomFrom(e.target.value)}
                  placeholder="۱۴۰۵/۰۱/۰۱" dir="ltr" />
              </label>
              <label className="field">
                <span>تا تاریخ شمسی</span>
                <input value={customTo}
                  onChange={(e) => setCustomTo(e.target.value)}
                  placeholder="۱۴۰۵/۱۲/۲۹" dir="ltr" />
              </label>
            </>
          )}
          <label className="field">
            <span>بخش</span>
            <select value={locationId} onChange={(e) => setLocationId(e.target.value)}>
              <option value="">همه بخش‌ها</option>
              {options?.locations.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name} ({toFaDigits(option.equipmentCount)} دستگاه)
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>دسته دستگاه</span>
            <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
              <option value="">همه دسته‌ها</option>
              {options?.categories.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name} ({toFaDigits(option.equipmentCount)} دستگاه)
                </option>
              ))}
            </select>
          </label>
        </div>
        <div className="chip-row">
          <button type="button" className="btn btn-gold"
            onClick={() => void load()} disabled={loading}>
            {loading ? 'در حال تولید…' : 'تولید بسته'}
          </button>
          <button type="button" className="btn"
            disabled={!pack || busy != null || !filters}
            onClick={() => filters && void runBusy('excel',
              () => downloadAccreditationPackExcel(filters))}>
            {busy === 'excel' ? 'در حال دانلود…' : 'دانلود اکسل بسته'}
          </button>
          <button type="button" className="btn"
            disabled={!pack || busy != null || !filters}
            onClick={() => filters && void runBusy('pdf',
              () => downloadAccreditationPackPdf(filters))}>
            {busy === 'pdf' ? 'در حال دانلود…' : 'دانلود PDF بسته'}
          </button>
          <button type="button" className="btn btn-outline" disabled={busy != null}
            onClick={() => void runBusy('csv', () => downloadAccreditationCsv())}>
            دانلود CSV خلاصه
          </button>
        </div>
        {pack && (
          <p className="form-note">
            سربرگ بسته: {pack.settings.hospitalName} · {pack.settings.unitName}
            {' — '}بازه {toFaDigits(pack.fromJalali)} تا {toFaDigits(pack.toJalali)}
            {' · '}تولید {toFaDigits(pack.generatedJalali)}
            {pack.locationName ? ` · بخش ${pack.locationName}` : ''}
            {pack.categoryName ? ` · دسته ${pack.categoryName}` : ''}
          </p>
        )}
        {pack?.settings.canEdit && (
          <div className="form-grid">
            <label className="field">
              <span>نام بیمارستان روی سربرگ</span>
              <input value={hospitalName}
                onChange={(e) => setHospitalName(e.target.value)} />
            </label>
            <label className="field">
              <span>نام واحد روی سربرگ</span>
              <input value={unitName}
                onChange={(e) => setUnitName(e.target.value)} />
            </label>
            <div className="field">
              <span>&nbsp;</span>
              <button type="button" className="btn btn-outline"
                disabled={busy != null} onClick={() => void saveSettings()}>
                ذخیره سربرگ
              </button>
            </div>
          </div>
        )}
        {settingsMessage && <p className="form-success">{settingsMessage}</p>}
      </section>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
          <button type="button" className="btn" onClick={() => void load()}>
            تلاش دوباره
          </button>
        </div>
      )}
      {loading && !pack && <p className="loading">در حال تولید بسته…</p>}

      {pack && (
        <>
          <section className="stats-strip" aria-label="آمادگی اعتباربخشی">
            <div className="stat-card">
              <span className="stat-value">{faValue(String(pack.readinessPct))}٪</span>
              <span className="stat-label">
                آمادگی چک‌لیست ({toFaDigits(
                  pack.checklist.filter((i) => i.status === 'COMPLETE').length)}
                {' '}از {toFaDigits(pack.checklist.length)} مورد کامل)
              </span>
            </div>
            {pack.indicators.slice(0, 5).map((indicator) => (
              <div key={indicator.key}
                className={indicator.alert ? 'stat-card stat-alert' : 'stat-card'}>
                <span className="stat-value">{faValue(indicator.value)}</span>
                <span className="stat-label">{indicator.label}</span>
              </div>
            ))}
          </section>

          <section className="detail-section">
            <h2>چک‌لیست آمادگی اعتباربخشی</h2>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>مورد</th><th>وضعیت</th><th>سالم از کل</th>
                    <th>معوق</th><th>توضیح و نمونه مسئله‌ها</th><th>اصلاح</th>
                  </tr>
                </thead>
                <tbody>
                  {pack.checklist.map((item) => (
                    <tr key={item.key}>
                      <td>{item.title}</td>
                      <td>
                        <StatusBadge
                          tone={accreditationTone(item.status)}
                          label={STATUS_LABELS[item.status] ?? item.status}
                        />
                      </td>
                      <td>{toFaDigits(item.okCount)} از {toFaDigits(item.total)}</td>
                      <td>
                        {item.overdueCount > 0 ? (
                          <StatusBadge
                            tone="danger"
                            label={`${toFaDigits(item.overdueCount)} معوق`}
                          />
                        ) : (
                          toFaDigits(item.overdueCount)
                        )}
                      </td>
                      <td>
                        {item.detail}
                        {item.samples.length > 0 && (
                          <ul className="accreditation-samples">
                            {item.samples.map((sample) => (
                              <li key={sample}>{sample}</li>
                            ))}
                          </ul>
                        )}
                      </td>
                      <td>
                        {item.status !== 'COMPLETE' && onNavigate ? (
                          <button type="button" className="btn btn-outline"
                            onClick={() => onNavigate(item.fixRoute)}>
                            {item.fixLabel}
                          </button>
                        ) : '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="detail-section">
            <h2>خلاصه شاخص‌ها برای بازرس</h2>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr><th>شاخص</th><th>مقدار</th><th>تعریف</th></tr>
                </thead>
                <tbody>
                  {pack.indicators.map((indicator) => (
                    <tr key={indicator.key}
                      className={indicator.alert ? 'accreditation-alert' : ''}>
                      <td>{indicator.label}</td>
                      <td>{faValue(indicator.value)}</td>
                      <td>{indicator.definition}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="detail-section">
            <h2>اسناد پیوست دستگاه‌ها ({toFaDigits(pack.attachments.length)} سند)</h2>
            <div className="chip-row">
              <button type="button" className="btn"
                disabled={selected.size === 0 || busy != null}
                onClick={() => void runBusy('zip',
                  () => downloadAccreditationDocumentsZip([...selected]))}>
                {busy === 'zip' ? 'در حال ساخت zip…'
                  : `دانلود یکجای ${toFaDigits(selected.size)} سند انتخاب‌شده (zip)`}
              </button>
            </div>
            {pack.attachments.length === 0 ? (
              <p className="empty-note">
                در این محدوده سند پیوستی ثبت نشده است؛ از پرونده هر دستگاه سند اضافه کنید.
              </p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>
                        <input type="checkbox" aria-label="انتخاب همه اسناد"
                          checked={allSelected}
                          onChange={(e) => setSelected(e.target.checked
                            ? new Set(pack.attachments.map((a) => a.id))
                            : new Set())} />
                      </th>
                      <th>دستگاه</th><th>نوع سند</th><th>نام فایل</th>
                      <th>حجم</th><th>انقضا</th><th>بارگذاری</th><th>دانلود</th>
                    </tr>
                  </thead>
                  <tbody>
                    {pack.attachments.map((attachment) => (
                      <tr key={attachment.id}
                        className={attachment.expired ? 'accreditation-alert' : ''}>
                        <td>
                          <input type="checkbox"
                            aria-label={`انتخاب ${attachment.originalName}`}
                            checked={selected.has(attachment.id)}
                            onChange={() => toggleSelected(attachment.id)} />
                        </td>
                        <td>
                          {attachment.equipmentId && onOpenEquipment ? (
                            <button type="button" className="link-button"
                              onClick={() => onOpenEquipment(attachment.equipmentId!)}>
                              {attachment.equipmentCode} {attachment.equipmentName}
                            </button>
                          ) : (
                            <>{attachment.equipmentCode} {attachment.equipmentName}</>
                          )}
                          <div className="form-note">{attachment.ownerLabel}</div>
                        </td>
                        <td>{attachment.docTypeLabel}</td>
                        <td>
                          {attachment.originalName}
                          {attachment.description && (
                            <div className="form-note">{attachment.description}</div>
                          )}
                        </td>
                        <td>{showFileSize(attachment.sizeBytes)}</td>
                        <td>
                          {attachment.expiryDate
                            ? `${showJalaliDate(attachment.expiryDate)}${attachment.expired ? ' (منقضی)' : ''}`
                            : 'بدون انقضا'}
                        </td>
                        <td>
                          {attachment.uploadedAt
                            ? showJalaliDate(attachment.uploadedAt.slice(0, 10))
                            : '—'}
                          {attachment.uploadedByName
                            ? ` · ${attachment.uploadedByName}` : ''}
                        </td>
                        <td>
                          <button type="button" className="btn btn-outline"
                            disabled={busy != null}
                            onClick={() => void runBusy(`file-${attachment.id}`,
                              () => downloadAttachmentFile(
                                attachment.id, attachment.originalName))}>
                            دانلود
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="detail-section">
            <h2>توضیح و محدودیت داده</h2>
            <ul className="accreditation-notes">
              {pack.notes.map((note) => (
                <li key={note}>{note}</li>
              ))}
            </ul>
          </section>
        </>
      )}
    </div>
  );
}
