import { useMemo, useRef, useState } from 'react';
import {
  commitEquipmentImport,
  downloadEquipmentImportErrorReport,
  downloadEquipmentImportTemplate,
  previewEquipmentImport,
} from '@/features/equipment/api.ts';
import type { EquipmentImportPreview, EquipmentImportResult } from '@/features/equipment/types.ts';
import Modal from '@/shared/components/Modal.tsx';

interface EquipmentImportProps {
  onClose: () => void;
  // بعد از ثبت موفق صدا زده می‌شود تا فهرست تجهیزات تازه شود
  onImported: (createdCount: number) => void;
}

type Step = 'choose' | 'preview' | 'result';
type RowFilter = 'ALL' | 'VALID' | 'ERROR';

function faNum(value: number): string {
  return value.toLocaleString('fa-IR');
}

// ایمپورت دسته‌ای دستگاه‌ها: دانلود قالب، آپلود فایل، پیش‌نمایش با خطای
// هر ردیف، انتخاب ردیف‌های سالم برای ثبت و گزارش نتیجه نهایی.
export default function EquipmentImport({ onClose, onImported }: EquipmentImportProps) {
  const [step, setStep] = useState<Step>('choose');
  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<EquipmentImportPreview | null>(null);
  const [result, setResult] = useState<EquipmentImportResult | null>(null);
  const [selected, setSelected] = useState<Set<number>>(new Set());
  const [filter, setFilter] = useState<RowFilter>('ALL');
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const visibleRows = useMemo(() => {
    if (!preview) return [];
    if (filter === 'VALID') return preview.rows.filter((r) => r.valid);
    if (filter === 'ERROR') return preview.rows.filter((r) => !r.valid);
    return preview.rows;
  }, [preview, filter]);

  const validRowNumbers = useMemo(
    () => (preview?.rows.filter((r) => r.valid).map((r) => r.rowNumber) ?? []),
    [preview],
  );
  const allValidSelected =
    validRowNumbers.length > 0 && validRowNumbers.every((n) => selected.has(n));

  async function handleTemplate() {
    setError(null);
    setBusy('template');
    try {
      await downloadEquipmentImportTemplate();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'دانلود قالب ممکن نشد.');
    } finally {
      setBusy(null);
    }
  }

  async function handleFile(chosen: File | undefined) {
    if (!chosen) return;
    setError(null);
    setBusy('preview');
    try {
      const data = await previewEquipmentImport(chosen);
      setFile(chosen);
      setPreview(data);
      // پیش‌فرض: همه ردیف‌های سالم برای ثبت انتخاب‌اند
      setSelected(new Set(data.rows.filter((r) => r.valid).map((r) => r.rowNumber)));
      setFilter('ALL');
      setStep('preview');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'خواندن فایل ممکن نشد.');
    } finally {
      setBusy(null);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  }

  function toggleRow(rowNumber: number) {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(rowNumber)) next.delete(rowNumber);
      else next.add(rowNumber);
      return next;
    });
  }

  function toggleAllValid() {
    setSelected(allValidSelected ? new Set() : new Set(validRowNumbers));
  }

  async function handleCommit() {
    if (!file || selected.size === 0) return;
    setError(null);
    setBusy('commit');
    try {
      const data = await commitEquipmentImport(file, [...selected].sort((a, b) => a - b));
      setResult(data);
      setStep('result');
      if (data.createdCount > 0) onImported(data.createdCount);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ثبت دستگاه‌ها ممکن نشد.');
    } finally {
      setBusy(null);
    }
  }

  async function handleErrorReport() {
    if (!file) return;
    setError(null);
    setBusy('report');
    try {
      await downloadEquipmentImportErrorReport(file);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'دانلود گزارش خطا ممکن نشد.');
    } finally {
      setBusy(null);
    }
  }

  function restart() {
    setStep('choose');
    setFile(null);
    setPreview(null);
    setResult(null);
    setSelected(new Set());
    setError(null);
  }

  return (
    <Modal title="ایمپورت دسته‌ای دستگاه‌ها از اکسل" onClose={onClose} wide>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}

      {step === 'choose' && (
        <>
          <p className="form-note">
            اول قالب نمونه را دانلود کنید و دستگاه‌ها را در آن بنویسید؛ بعد فایل را
            آپلود کنید تا قبل از ثبت، پیش‌نمایش و خطای هر ردیف را ببینید. فقط
            ردیف‌های سالم ثبت می‌شوند و کد خالی یعنی کد خودکار.
          </p>
          <div className="import-grid">
            <div className="import-card">
              <h3>۱. قالب نمونه اکسل</h3>
              <p>
                ستون‌های فارسی، چند ردیف نمونه، راهنما و فهرست کشویی
                دسته‌بندی، سازنده، مکان، مسئول و وضعیت.
              </p>
              <button
                type="button"
                className="btn btn-outline"
                onClick={handleTemplate}
                disabled={busy !== null}
              >
                {busy === 'template' ? 'در حال آماده‌سازی…' : 'دانلود قالب نمونه'}
              </button>
            </div>
            <div className="import-card">
              <h3>۲. آپلود فایل دستگاه‌ها</h3>
              <p>
                فایل اکسل xlsx یا CSV با همان سرستون‌های قالب. تاریخ شمسی
                (۱۴۰۳/۰۱/۱۵) و میلادی هر دو پذیرفته می‌شوند.
              </p>
              <label className="btn import-upload">
                {busy === 'preview' ? 'در حال خواندن فایل…' : 'انتخاب فایل و پیش‌نمایش'}
                <input
                  ref={fileInputRef}
                  type="file"
                  accept=".xlsx,.csv"
                  hidden
                  disabled={busy !== null}
                  onChange={(e) => handleFile(e.target.files?.[0])}
                />
              </label>
            </div>
          </div>
        </>
      )}

      {step === 'preview' && preview && (
        <>
          <div className="import-summary" role="status">
            <span>
              فایل «{preview.fileName}»: {faNum(preview.totalRows)} ردیف
            </span>
            <span className="import-badge import-badge-ok">
              سالم: {faNum(preview.validCount)}
            </span>
            <span className="import-badge import-badge-error">
              خطا: {faNum(preview.errorCount)}
            </span>
          </div>
          {preview.warnings.map((warning) => (
            <p key={warning} className="form-note">
              {warning}
            </p>
          ))}

          <div className="chip-row" role="group" aria-label="فیلتر ردیف‌ها">
            {(
              [
                ['ALL', 'همه ردیف‌ها'],
                ['VALID', 'فقط سالم‌ها'],
                ['ERROR', 'فقط خطاها'],
              ] as [RowFilter, string][]
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                className={`chip${filter === key ? ' active' : ''}`}
                onClick={() => setFilter(key)}
              >
                {label}
              </button>
            ))}
          </div>

          <div className="table-wrap import-table-wrap">
            <table className="import-table">
              <thead>
                <tr>
                  <th>
                    <input
                      type="checkbox"
                      checked={allValidSelected}
                      onChange={toggleAllValid}
                      aria-label="انتخاب همه ردیف‌های سالم"
                    />
                  </th>
                  <th>ردیف</th>
                  <th>وضعیت</th>
                  <th>نام دستگاه</th>
                  <th>کد</th>
                  <th>دسته‌بندی</th>
                  <th>محل استقرار</th>
                  <th>شماره سریال</th>
                  <th>دلیل خطا</th>
                </tr>
              </thead>
              <tbody>
                {visibleRows.map((row) => (
                  <tr key={row.rowNumber} className={row.valid ? '' : 'import-row-error'}>
                    <td>
                      <input
                        type="checkbox"
                        checked={selected.has(row.rowNumber)}
                        disabled={!row.valid}
                        onChange={() => toggleRow(row.rowNumber)}
                        aria-label={`انتخاب ردیف ${row.rowNumber} برای ثبت`}
                      />
                    </td>
                    <td>{faNum(row.rowNumber)}</td>
                    <td>
                      <span
                        className={`import-badge ${row.valid ? 'import-badge-ok' : 'import-badge-error'}`}
                      >
                        {row.valid ? 'سالم' : 'خطا'}
                      </span>
                    </td>
                    <td>{row.values.name || '—'}</td>
                    <td>{row.values.code || 'خودکار'}</td>
                    <td>{row.values.category || '—'}</td>
                    <td>{row.values.location || '—'}</td>
                    <td>{row.values.serialNo || '—'}</td>
                    <td>
                      {row.errors.length > 0 ? (
                        <ul className="import-errors">
                          {row.errors.map((message) => (
                            <li key={message}>{message}</li>
                          ))}
                        </ul>
                      ) : (
                        '—'
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="import-actions">
            <button type="button" className="btn btn-outline" onClick={restart} disabled={busy !== null}>
              انتخاب فایل دیگر
            </button>
            {preview.errorCount > 0 && (
              <button
                type="button"
                className="btn btn-outline"
                onClick={handleErrorReport}
                disabled={busy !== null}
              >
                {busy === 'report' ? 'در حال آماده‌سازی…' : 'دانلود گزارش خطاها'}
              </button>
            )}
            <button
              type="button"
              className="btn"
              onClick={handleCommit}
              disabled={busy !== null || selected.size === 0}
            >
              {busy === 'commit'
                ? 'در حال ثبت…'
                : `ثبت ردیف‌های سالم انتخاب‌شده (${faNum(selected.size)})`}
            </button>
          </div>
          {preview.validCount === 0 && (
            <p className="form-note">
              هیچ ردیف سالمی در فایل نیست؛ خطاها را در فایل اصلاح کنید و دوباره آپلود کنید.
            </p>
          )}
        </>
      )}

      {step === 'result' && result && (
        <>
          <p className={result.createdCount > 0 ? 'form-success' : 'form-error'} role="status">
            {faNum(result.createdCount)} دستگاه ثبت شد، {faNum(result.errorCount)} ردیف
            به‌علت خطا رد شد
            {result.notSelectedCount > 0
              ? ` و ${faNum(result.notSelectedCount)} ردیف سالم انتخاب نشده بود`
              : ''}
            .
          </p>

          {result.created.length > 0 && (
            <div className="import-result-block">
              <h3>ثبت‌شده‌ها</h3>
              <ul className="import-result-list">
                {result.created.map((item) => (
                  <li key={item.id}>
                    ردیف {faNum(item.rowNumber)}: «{item.name}» با کد {item.code}
                  </li>
                ))}
              </ul>
            </div>
          )}

          {result.skipped.length > 0 && (
            <div className="import-result-block">
              <h3>ردشده‌ها و دلیلشان</h3>
              <ul className="import-result-list">
                {result.skipped.map((item) => (
                  <li key={item.rowNumber}>
                    ردیف {faNum(item.rowNumber)}
                    {item.name ? ` «${item.name}»` : ''}: {item.errors.join('؛ ')}
                  </li>
                ))}
              </ul>
            </div>
          )}

          <div className="import-actions">
            {result.skipped.length > 0 && (
              <button
                type="button"
                className="btn btn-outline"
                onClick={handleErrorReport}
                disabled={busy !== null}
              >
                {busy === 'report' ? 'در حال آماده‌سازی…' : 'دانلود گزارش خطاها'}
              </button>
            )}
            <button type="button" className="btn btn-outline" onClick={restart} disabled={busy !== null}>
              ایمپورت فایل دیگر
            </button>
            <button type="button" className="btn" onClick={onClose}>
              بستن و دیدن فهرست
            </button>
          </div>
        </>
      )}
    </Modal>
  );
}
