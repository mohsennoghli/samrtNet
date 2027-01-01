// حالت میدانی/بیمارستان صحرایی در سه قدم:
// ۱) آماده‌سازی بسته اکسل دستگاه‌های اعزامی در برنامه اصلی،
// ۲) کار آفلاین روی تبلت/پی‌سی فقط با فرایندهای اجباری دستگاه،
// ۳) برگشت و ورود اکسل نتیجه با پیش‌نمایش و تأیید.
// داده آفلاین در IndexedDB خود دستگاه می‌ماند و با بستن مرورگر پاک نمی‌شود.

import { useEffect, useMemo, useRef, useState } from 'react';
import jsQR from 'jsqr';
import { listEquipment } from '@/features/equipment/api.ts';
import type { Equipment } from '@/features/equipment/types.ts';
import { extractEquipmentCode, normalizeCodeInput } from '@/shared/lib/qr.ts';
import {
  commitFieldReturn,
  createFieldPackage,
  listFieldPackages,
  previewFieldReturn,
} from '../api.ts';
import { clearFieldState, loadFieldState, photoToDataUrl, saveFieldState } from '../store.ts';
import {
  FIELD_EVENT_LABELS,
  FIELD_STATUS_LABELS,
  type FieldEvent,
  type FieldEventType,
  type FieldPackageSummary,
  type FieldReturnPreview,
  type FieldState,
} from '../types.ts';
import { buildResultWorkbook, downloadBlob, parseFieldPackage } from '../xlsx.ts';

type Tab = 'prepare' | 'field' | 'return';

function newUid(): string {
  return 'EV-' + Date.now().toString(36).toUpperCase() + '-'
    + Math.random().toString(36).slice(2, 8).toUpperCase();
}

export default function FieldPage({
  offlineOnly = false,
  onExitOffline,
}: {
  offlineOnly?: boolean;
  onExitOffline?: () => void;
}) {
  const [tab, setTab] = useState<Tab>(offlineOnly ? 'field' : 'prepare');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  // قدم ۱: آماده‌سازی
  const [equipment, setEquipment] = useState<Equipment[]>([]);
  const [selected, setSelected] = useState<Set<number>>(new Set());
  const [search, setSearch] = useState('');
  const [title, setTitle] = useState('بیمارستان صحرایی');
  const [origin, setOrigin] = useState('');
  const [packages, setPackages] = useState<FieldPackageSummary[]>([]);
  const [busy, setBusy] = useState(false);

  // قدم ۲: کار آفلاین
  const [state, setState] = useState<FieldState | null>(null);
  const [deviceSearch, setDeviceSearch] = useState('');
  const [activeCode, setActiveCode] = useState('');
  const [eventType, setEventType] = useState<FieldEventType>('FAILURE');
  const [form, setForm] = useState<Record<string, string>>({});
  const [checkResults, setCheckResults] = useState<Record<number, { result: string; value: string }>>({});
  const [photo, setPhoto] = useState<{ name: string; dataUrl: string } | null>(null);
  const [scanning, setScanning] = useState(false);
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);

  // قدم ۳: برگشت
  const [returnFile, setReturnFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<FieldReturnPreview | null>(null);
  const [commitMessages, setCommitMessages] = useState<string[]>([]);

  useEffect(() => {
    void loadFieldState().then((saved) => {
      if (saved) setState(saved);
    });
  }, []);

  useEffect(() => {
    if (offlineOnly) return;
    listEquipment().then(setEquipment).catch((e: unknown) =>
      setError(e instanceof Error ? e.message : 'خواندن فهرست دستگاه‌ها ناموفق بود'));
    listFieldPackages().then(setPackages).catch(() => undefined);
  }, [offlineOnly]);

  const visibleEquipment = useMemo(() => {
    const q = search.trim();
    if (!q) return equipment;
    return equipment.filter((e) =>
      `${e.code} ${e.name} ${e.model ?? ''} ${e.locationName ?? ''}`.includes(q));
  }, [equipment, search]);

  const activeDevice = state?.pkg.devices.find((d) => d.code === activeCode) ?? null;
  const deviceEvents = state?.events.filter((e) => e.equipmentCode === activeCode) ?? [];
  const openWos = state?.pkg.openWorkOrders.filter((w) => w.equipmentCode === activeCode) ?? [];
  const deviceParts = state?.pkg.parts.filter((p) => p.equipmentCodes.includes(activeCode)) ?? [];
  const deviceChecklists = state?.pkg.checklists.filter((c) => c.equipmentCode === activeCode) ?? [];
  const deviceHistory = state?.pkg.history.filter((h) => h.equipmentCode === activeCode).slice(0, 8) ?? [];

  async function persist(next: FieldState) {
    setState(next);
    await saveFieldState(next);
  }

  async function handleCreatePackage() {
    setError(''); setSuccess('');
    if (selected.size === 0) {
      setError('حداقل یک دستگاه برای اعزام انتخاب کنید.');
      return;
    }
    setBusy(true);
    try {
      await createFieldPackage(title, origin, [...selected]);
      setSuccess('بسته میدانی ساخته و دانلود شد؛ فایل را روی تبلت/پی‌سی میدانی ببرید و در قدم ۲ وارد کنید.');
      setPackages(await listFieldPackages());
    } catch (e) {
      setError(e instanceof Error ? e.message : 'ساخت بسته میدانی ناموفق بود');
    } finally {
      setBusy(false);
    }
  }

  async function handleImportPackage(file: File) {
    setError(''); setSuccess('');
    try {
      const pkg = await parseFieldPackage(file);
      if (state && state.events.length > 0
        && !window.confirm('بسته قبلی و رویدادهای ثبت‌شده‌اش روی این دستگاه پاک می‌شود؛ ادامه می‌دهید؟')) {
        return;
      }
      await persist({ pkg, operatorName: state?.operatorName ?? '', events: [], savedAt: '' });
      setActiveCode(pkg.devices[0]?.code ?? '');
      setSuccess(`بسته «${pkg.title}» با ${pkg.devices.length} دستگاه وارد شد؛ حالا بدون شبکه کار کنید.`);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'ورود بسته میدانی ناموفق بود');
    }
  }

  function openByCode(raw: string) {
    const code = extractEquipmentCode(raw) ?? normalizeCodeInput(raw);
    const found = state?.pkg.devices.find(
      (d) => d.code.toUpperCase() === code.toUpperCase());
    if (found) {
      setActiveCode(found.code);
      setError('');
    } else {
      setError(`دستگاه «${code}» در این بسته میدانی نیست.`);
    }
  }

  async function startScan() {
    setError('');
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
      });
      streamRef.current = stream;
      setScanning(true);
      requestAnimationFrame(() => {
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          void videoRef.current.play();
          scanLoop();
        }
      });
    } catch {
      setError('دوربین در دسترس نیست یا اجازه داده نشد؛ کد دستگاه را دستی وارد کنید.');
    }
  }

  function stopScan() {
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
    setScanning(false);
  }

  function scanLoop() {
    const video = videoRef.current;
    if (!video || !streamRef.current) return;
    if (video.readyState === video.HAVE_ENOUGH_DATA) {
      const canvas = document.createElement('canvas');
      canvas.width = video.videoWidth;
      canvas.height = video.videoHeight;
      const ctx = canvas.getContext('2d');
      if (ctx) {
        ctx.drawImage(video, 0, 0);
        const image = ctx.getImageData(0, 0, canvas.width, canvas.height);
        const found = jsQR(image.data, image.width, image.height);
        if (found?.data) {
          stopScan();
          openByCode(found.data);
          return;
        }
      }
    }
    requestAnimationFrame(scanLoop);
  }

  async function addEvent() {
    if (!state || !activeDevice) return;
    setError(''); setSuccess('');
    const f = form;
    const base: FieldEvent = {
      uid: newUid(),
      type: eventType,
      equipmentCode: activeDevice.code,
      at: new Date().toISOString(),
      summary: '',
    };
    try {
      switch (eventType) {
        case 'FAILURE':
          if (!f.description?.trim()) throw new Error('شرح خرابی را بنویسید.');
          base.severity = f.severity || 'TOLERABLE';
          base.description = f.description.trim();
          base.summary = `خرابی ${activeDevice.code}: ${base.description}`;
          break;
        case 'WORK_ORDER_DONE': {
          base.woNo = f.woNo || `FIELD-${newUid()}`;
          base.laborHours = f.laborHours ? Number(f.laborHours) : undefined;
          base.downtimeHours = f.downtimeHours ? Number(f.downtimeHours) : undefined;
          base.resultNotes = f.resultNotes?.trim() ?? '';
          base.parts = f.partCode
            ? [{ partCode: f.partCode, qty: Math.max(1, Number(f.partQty) || 1) }]
            : [];
          base.summary = `اتمام دستور کار ${base.woNo} دستگاه ${activeDevice.code}`;
          break;
        }
        case 'PM_DONE': {
          const checklist = deviceChecklists.find(
            (c) => c.templateId === Number(f.templateId)) ?? deviceChecklists[0];
          base.templateId = checklist?.templateId;
          base.checklistResults = (checklist?.steps ?? []).map((s) => ({
            stepId: s.stepId,
            title: s.title,
            result: checkResults[s.stepId]?.result ?? 'PASS',
            value: checkResults[s.stepId]?.value ?? '',
          }));
          base.resultNotes = f.resultNotes?.trim() ?? '';
          base.nextPmDue = f.nextPmDue || undefined;
          base.summary = `سرویس دوره‌ای ${activeDevice.code}${checklist ? ` ـ ${checklist.templateName}` : ''}`;
          break;
        }
        case 'CALIBRATION':
          base.calibrationResult = f.calibrationResult || 'GREEN';
          base.measuredValue = f.measuredValue?.trim() ?? '';
          base.nextCalibrationDue = f.nextCalibrationDue || undefined;
          base.summary = `کالیبراسیون ${activeDevice.code}: ${base.calibrationResult}`;
          break;
        case 'TRANSFER':
          if (!f.toLocation?.trim()) throw new Error('محل تحویل/جابه‌جایی را بنویسید.');
          base.toLocation = f.toLocation.trim();
          base.receiverName = f.receiverName?.trim() ?? '';
          base.note = f.note?.trim() ?? '';
          base.summary = `تحویل ${activeDevice.code} به ${base.toLocation}`;
          break;
        case 'STATUS':
          base.finalStatus = f.finalStatus || 'ACTIVE';
          base.note = f.note?.trim() ?? '';
          base.summary = `وضعیت نهایی ${activeDevice.code}: ${FIELD_STATUS_LABELS[base.finalStatus] ?? base.finalStatus}`;
          break;
        case 'NOTE':
          base.note = f.note?.trim() ?? '';
          if (photo) {
            base.photoName = photo.name;
            base.photoDataUrl = photo.dataUrl;
          }
          if (!base.note && !photo) throw new Error('یادداشت بنویسید یا عکس بگیرید.');
          base.summary = `یادداشت ${activeDevice.code}${photo ? ' با عکس' : ''}`;
          break;
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : 'ثبت رویداد ناموفق بود');
      return;
    }
    await persist({ ...state, events: [...state.events, base] });
    setForm({});
    setCheckResults({});
    setPhoto(null);
    setSuccess('رویداد روی همین دستگاه ذخیره شد و بدون شبکه هم می‌ماند.');
  }

  async function handlePreview() {
    if (!returnFile) return;
    setError(''); setSuccess(''); setCommitMessages([]);
    setBusy(true);
    try {
      setPreview(await previewFieldReturn(returnFile));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'پیش‌نمایش ناموفق بود');
    } finally {
      setBusy(false);
    }
  }

  async function handleCommit() {
    if (!returnFile || !preview) return;
    if (!window.confirm('رویدادهای سالم و تعارض‌دار این فایل در دیتابیس اصلی ثبت می‌شوند؛ ادامه می‌دهید؟')) return;
    setError(''); setSuccess('');
    setBusy(true);
    try {
      const result = await commitFieldReturn(returnFile);
      setCommitMessages(result.messages);
      setSuccess(`ورود نتیجه بسته ${result.packageCode} تمام شد: ${result.appliedCount} رویداد ثبت و ${result.skippedCount} رویداد رد شد.`);
      setPreview(await previewFieldReturn(returnFile));
      setPackages(await listFieldPackages());
    } catch (e) {
      setError(e instanceof Error ? e.message : 'ثبت نهایی ناموفق بود');
    } finally {
      setBusy(false);
    }
  }

  const setF = (key: string, value: string) => setForm((prev) => ({ ...prev, [key]: value }));

  return (
    <div className="container">
      <h1 className="page-title">حالت میدانی (بیمارستان صحرایی)</h1>
      <p className="page-subtitle">
        تجهیزات اعزامی را با یک فایل اکسل ببرید، بدون شبکه فقط کارهای اجباری دستگاه را
        انجام دهید و هنگام برگشت نتیجه را با اکسل به برنامه اصلی وصل کنید.
      </p>
      {offlineOnly && onExitOffline && (
        <p><button className="btn btn-outline" onClick={onExitOffline}>بازگشت به صفحه ورود</button></p>
      )}
      {!offlineOnly && (
        <div className="chip-row" role="tablist" aria-label="قدم‌های حالت میدانی">
          <button className={`chip${tab === 'prepare' ? ' active' : ''}`} onClick={() => setTab('prepare')}>
            قدم ۱: آماده‌سازی بسته
          </button>
          <button className={`chip${tab === 'field' ? ' active' : ''}`} onClick={() => setTab('field')}>
            قدم ۲: کار آفلاین
          </button>
          <button className={`chip${tab === 'return' ? ' active' : ''}`} onClick={() => setTab('return')}>
            قدم ۳: برگشت و ورود اکسل
          </button>
        </div>
      )}
      {error && <div className="error-box">{error}</div>}
      {success && <div className="form-success">{success}</div>}

      {tab === 'prepare' && !offlineOnly && (
        <section className="form-section">
          <h2>قدم ۱ ـ آماده‌سازی بسته میدانی</h2>
          <p className="form-note">
            دستگاه‌هایی را که از بیمارستان جدا می‌شوند انتخاب کنید؛ فقط مشخصات، وضعیت،
            سررسید سرویس/کالیبراسیون، دستور کارهای باز، قطعات مرتبط، چک‌لیست PM و
            سابقه اخیر همان دستگاه‌ها داخل اکسل می‌رود.
          </p>
          <div className="form-grid">
            <label>عنوان اعزام
              <input value={title} onChange={(e) => setTitle(e.target.value)} />
            </label>
            <label>بیمارستان مبدأ
              <input value={origin} onChange={(e) => setOrigin(e.target.value)} placeholder="نام بیمارستان" />
            </label>
            <label>جست‌وجوی دستگاه
              <input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="کد، نام، مدل یا محل" />
            </label>
          </div>
          <p className="form-note">{selected.size} دستگاه انتخاب شده است.</p>
          <div className="table-wrap">
            <table>
              <thead><tr><th>انتخاب</th><th>کد</th><th>نام دستگاه</th><th>مدل</th><th>محل</th><th>وضعیت</th></tr></thead>
              <tbody>
                {visibleEquipment.map((e) => (
                  <tr key={e.id}>
                    <td>
                      <input type="checkbox" checked={selected.has(e.id)} onChange={(ev) => {
                        const next = new Set(selected);
                        if (ev.target.checked) next.add(e.id); else next.delete(e.id);
                        setSelected(next);
                      }} />
                    </td>
                    <td>{e.code}</td><td>{e.name}</td><td>{e.model ?? ''}</td>
                    <td>{e.locationName ?? ''}</td>
                    <td>{FIELD_STATUS_LABELS[e.status] ?? e.status}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p>
            <button className="btn btn-gold" disabled={busy} onClick={() => void handleCreatePackage()}>
              ساخت و دانلود بسته میدانی اکسل
            </button>
          </p>
          {packages.length > 0 && (
            <>
              <h3>بسته‌های صادرشده</h3>
              <div className="table-wrap">
                <table>
                  <thead><tr><th>شناسه بسته</th><th>عنوان</th><th>مبدأ</th><th>دستگاه</th><th>وضعیت</th><th>صدور</th><th>برگشت</th></tr></thead>
                  <tbody>
                    {packages.map((p) => (
                      <tr key={p.packageCode}>
                        <td>{p.packageCode}</td><td>{p.title}</td><td>{p.originHospital}</td>
                        <td>{p.deviceCount}</td>
                        <td>{p.status === 'RETURNED' ? 'برگشته و واردشده' : 'در میدان'}</td>
                        <td>{p.createdAt.slice(0, 16).replace('T', ' ')}</td>
                        <td>{p.returnedAt ? p.returnedAt.slice(0, 16).replace('T', ' ') : ''}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </section>
      )}

      {tab === 'field' && (
        <section className="form-section">
          <h2>قدم ۲ ـ کار آفلاین در بیمارستان صحرایی</h2>
          <p className="form-note">
            فایل بسته میدانی را روی همین تبلت/پی‌سی وارد کنید. بعد از آن شبکه لازم نیست؛
            بسته و همه ثبت‌ها روی خود دستگاه می‌مانند و با بستن مرورگر پاک نمی‌شوند.
            فقط فرایندهای اجباری دستگاه اینجاست، نه همه برنامه.
          </p>
          <div className="form-grid">
            <label>فایل بسته میدانی اکسل
              <input type="file" accept=".xlsx" onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) void handleImportPackage(file);
              }} />
            </label>
            <label>نام انجام‌دهنده میدانی
              <input value={state?.operatorName ?? ''} disabled={!state}
                onChange={(e) => state && void persist({ ...state, operatorName: e.target.value })} />
            </label>
          </div>
          {!state && <p className="form-note">هنوز بسته‌ای روی این دستگاه وارد نشده است.</p>}
          {state && (
            <>
              <p className="form-note">
                بسته {state.pkg.packageCode} ـ {state.pkg.title} ـ {state.pkg.devices.length} دستگاه ـ
                {' '}{state.events.length} رویداد ثبت‌شده روی این دستگاه
              </p>
              <div className="form-grid">
                <label>جست‌وجو یا کد دستگاه (اسکن QR هم همین کد را می‌خواند)
                  <input value={deviceSearch} onChange={(e) => setDeviceSearch(e.target.value)}
                    placeholder="کد یا نام دستگاه" />
                </label>
                <div className="form-actions">
                  <button className="btn btn-outline" onClick={() => openByCode(deviceSearch)}>باز کردن با کد</button>
                  {!scanning
                    ? <button className="btn btn-outline" onClick={() => void startScan()}>اسکن QR با دوربین</button>
                    : <button className="btn btn-outline" onClick={stopScan}>بستن دوربین</button>}
                </div>
              </div>
              {scanning && <video ref={videoRef} style={{ width: '100%', maxWidth: 480, borderRadius: 12 }} muted playsInline />}
              <div className="chip-row">
                {state.pkg.devices
                  .filter((d) => !deviceSearch.trim()
                    || `${d.code} ${d.name} ${d.model}`.includes(deviceSearch.trim()))
                  .map((d) => (
                    <button key={d.code} className={`chip${activeCode === d.code ? ' active' : ''}`}
                      onClick={() => setActiveCode(d.code)}>
                      {d.code} ـ {d.name}
                    </button>
                  ))}
              </div>
              {activeDevice && (
                <>
                  <h3>پرونده {activeDevice.code} ـ {activeDevice.name}</h3>
                  <div className="table-wrap">
                    <table><tbody>
                      <tr><th>دسته/سازنده/مدل</th><td>{activeDevice.category} / {activeDevice.manufacturer} / {activeDevice.model}</td></tr>
                      <tr><th>سریال / UDI</th><td>{activeDevice.serialNo} / {activeDevice.udi}</td></tr>
                      <tr><th>محل و مسئول</th><td>{activeDevice.location} ـ {activeDevice.responsible}</td></tr>
                      <tr><th>وضعیت هنگام صدور</th><td>{FIELD_STATUS_LABELS[activeDevice.status] ?? activeDevice.status}</td></tr>
                      <tr><th>سررسید PM / کالیبراسیون</th><td>{activeDevice.pmDue || 'ندارد'} / {activeDevice.calibrationDue || 'ندارد'}</td></tr>
                      <tr><th>دستور کار باز</th><td>{openWos.map((w) => w.woNo).join('، ') || 'ندارد'}</td></tr>
                      <tr><th>قطعات مرتبط</th><td>{deviceParts.map((p) => `${p.code} ${p.name} (موجودی صدور ${p.stock})`).join('؛ ') || 'ندارد'}</td></tr>
                    </tbody></table>
                  </div>
                  {deviceHistory.length > 0 && (
                    <p className="form-note">
                      سابقه اخیر: {deviceHistory.map((h) => `${h.kind}: ${h.summary}`).join(' | ')}
                    </p>
                  )}
                  <h3>ثبت کار میدانی</h3>
                  <div className="chip-row">
                    {(Object.keys(FIELD_EVENT_LABELS) as FieldEventType[]).map((t) => (
                      <button key={t} className={`chip${eventType === t ? ' active' : ''}`}
                        onClick={() => setEventType(t)}>
                        {FIELD_EVENT_LABELS[t]}
                      </button>
                    ))}
                  </div>
                  <div className="form-grid">
                    {eventType === 'FAILURE' && (<>
                      <label>شدت خرابی
                        <select value={form.severity ?? 'TOLERABLE'} onChange={(e) => setF('severity', e.target.value)}>
                          <option value="FULL_STOP">توقف کامل دستگاه</option>
                          <option value="DEGRADED">کار می‌کند ولی ناقص</option>
                          <option value="TOLERABLE">قابل تحمل</option>
                        </select>
                      </label>
                      <label className="form-span">شرح خرابی
                        <textarea value={form.description ?? ''} onChange={(e) => setF('description', e.target.value)} />
                      </label>
                    </>)}
                    {eventType === 'WORK_ORDER_DONE' && (<>
                      <label>دستور کار
                        <select value={form.woNo ?? ''} onChange={(e) => setF('woNo', e.target.value)}>
                          <option value="">دستور کار تازه میدانی</option>
                          {openWos.map((w) => <option key={w.woNo} value={w.woNo}>{w.woNo} ـ {w.type}</option>)}
                        </select>
                      </label>
                      <label>زمان کار (ساعت)
                        <input type="number" min="0" step="0.25" value={form.laborHours ?? ''} onChange={(e) => setF('laborHours', e.target.value)} />
                      </label>
                      <label>خواب دستگاه (ساعت)
                        <input type="number" min="0" step="0.25" value={form.downtimeHours ?? ''} onChange={(e) => setF('downtimeHours', e.target.value)} />
                      </label>
                      <label>قطعه مصرفی
                        <select value={form.partCode ?? ''} onChange={(e) => setF('partCode', e.target.value)}>
                          <option value="">بدون قطعه</option>
                          {deviceParts.map((p) => <option key={p.code} value={p.code}>{p.code} ـ {p.name}</option>)}
                        </select>
                      </label>
                      <label>تعداد قطعه
                        <input type="number" min="1" value={form.partQty ?? '1'} onChange={(e) => setF('partQty', e.target.value)} />
                      </label>
                      <label className="form-span">نتیجه تعمیر
                        <textarea value={form.resultNotes ?? ''} onChange={(e) => setF('resultNotes', e.target.value)} />
                      </label>
                    </>)}
                    {eventType === 'PM_DONE' && (<>
                      {deviceChecklists.length > 0 ? (
                        <label>چک‌لیست PM
                          <select value={form.templateId ?? String(deviceChecklists[0].templateId)}
                            onChange={(e) => setF('templateId', e.target.value)}>
                            {deviceChecklists.map((c) => (
                              <option key={c.templateId} value={c.templateId}>{c.templateName}</option>
                            ))}
                          </select>
                        </label>
                      ) : <p className="form-note">برای این دستگاه چک‌لیست PM در بسته نیست؛ سرویس بدون چک‌لیست ثبت می‌شود.</p>}
                      {(deviceChecklists.find((c) => c.templateId === Number(form.templateId)) ?? deviceChecklists[0])
                        ?.steps.map((s) => (
                          <div key={s.stepId} className="form-span">
                            <span>{s.order}. {s.title}{s.unit ? ` (${s.unit})` : ''}</span>
                            <select value={checkResults[s.stepId]?.result ?? 'PASS'}
                              onChange={(e) => setCheckResults((prev) => ({
                                ...prev, [s.stepId]: { result: e.target.value, value: prev[s.stepId]?.value ?? '' },
                              }))}>
                              <option value="PASS">انجام شد</option>
                              <option value="FAIL">ناموفق</option>
                            </select>
                            <input placeholder="مقدار/توضیح مرحله" value={checkResults[s.stepId]?.value ?? ''}
                              onChange={(e) => setCheckResults((prev) => ({
                                ...prev, [s.stepId]: { result: prev[s.stepId]?.result ?? 'PASS', value: e.target.value },
                              }))} />
                          </div>
                        ))}
                      <label>سررسید بعدی PM
                        <input type="date" value={form.nextPmDue ?? ''} onChange={(e) => setF('nextPmDue', e.target.value)} />
                      </label>
                      <label className="form-span">توضیح سرویس
                        <textarea value={form.resultNotes ?? ''} onChange={(e) => setF('resultNotes', e.target.value)} />
                      </label>
                    </>)}
                    {eventType === 'CALIBRATION' && (<>
                      <label>نتیجه کالیبراسیون
                        <select value={form.calibrationResult ?? 'GREEN'} onChange={(e) => setF('calibrationResult', e.target.value)}>
                          <option value="GREEN">سبز ـ قبول</option>
                          <option value="YELLOW">زرد ـ مشروط</option>
                          <option value="RED">قرمز ـ رد</option>
                        </select>
                      </label>
                      <label>مقدار اندازه‌گیری
                        <input value={form.measuredValue ?? ''} onChange={(e) => setF('measuredValue', e.target.value)} />
                      </label>
                      <label>سررسید بعدی کالیبراسیون
                        <input type="date" value={form.nextCalibrationDue ?? ''} onChange={(e) => setF('nextCalibrationDue', e.target.value)} />
                      </label>
                    </>)}
                    {eventType === 'TRANSFER' && (<>
                      <label>محل تحویل/جابه‌جایی
                        <input value={form.toLocation ?? ''} onChange={(e) => setF('toLocation', e.target.value)} placeholder="مثلاً بخش اورژانس صحرایی" />
                      </label>
                      <label>گیرنده
                        <input value={form.receiverName ?? ''} onChange={(e) => setF('receiverName', e.target.value)} />
                      </label>
                      <label className="form-span">توضیح تحویل
                        <textarea value={form.note ?? ''} onChange={(e) => setF('note', e.target.value)} />
                      </label>
                    </>)}
                    {eventType === 'STATUS' && (<>
                      <label>وضعیت نهایی دستگاه
                        <select value={form.finalStatus ?? 'ACTIVE'} onChange={(e) => setF('finalStatus', e.target.value)}>
                          {Object.entries(FIELD_STATUS_LABELS).map(([v, label]) => (
                            <option key={v} value={v}>{label}</option>
                          ))}
                        </select>
                      </label>
                      <label className="form-span">توضیح وضعیت
                        <textarea value={form.note ?? ''} onChange={(e) => setF('note', e.target.value)} />
                      </label>
                    </>)}
                    {eventType === 'NOTE' && (<>
                      <label className="form-span">یادداشت
                        <textarea value={form.note ?? ''} onChange={(e) => setF('note', e.target.value)} />
                      </label>
                      <label>عکس دستگاه
                        <input type="file" accept="image/*" capture="environment" onChange={(e) => {
                          const file = e.target.files?.[0];
                          if (!file) return;
                          void photoToDataUrl(file)
                            .then((dataUrl) => setPhoto({ name: file.name, dataUrl }))
                            .catch(() => setError('خواندن عکس ممکن نشد.'));
                        }} />
                      </label>
                      {photo && <p className="form-note">عکس «{photo.name}» آماده ثبت است.</p>}
                    </>)}
                  </div>
                  <p>
                    <button className="btn btn-gold" onClick={() => void addEvent()}>
                      ثبت روی همین دستگاه (آفلاین)
                    </button>
                  </p>
                  {deviceEvents.length > 0 && (
                    <>
                      <h3>رویدادهای این دستگاه روی تبلت</h3>
                      <ul>
                        {deviceEvents.map((e) => (
                          <li key={e.uid}>{e.at.slice(0, 16).replace('T', ' ')} ـ {FIELD_EVENT_LABELS[e.type]} ـ {e.summary}</li>
                        ))}
                      </ul>
                    </>
                  )}
                </>
              )}
              <h3>پایان کار میدانی</h3>
              <p className="form-note">
                وقتی به بیمارستان رسیدید، اکسل نتیجه را بگیرید و در قدم ۳ برنامه اصلی وارد کنید.
                تا وقتی از ورود آن مطمئن نشده‌اید، بسته را از این دستگاه پاک نکنید.
              </p>
              <div className="form-actions">
                <button className="btn btn-gold" onClick={() => {
                  downloadBlob(buildResultWorkbook(state), `نتیجه-عملیات-میدانی-${state.pkg.packageCode}.xlsx`);
                  setSuccess('اکسل نتیجه عملیات میدانی دانلود شد.');
                }}>
                  دانلود اکسل نتیجه عملیات میدانی
                </button>
                <button className="btn btn-outline" onClick={() => {
                  if (window.confirm('بسته و رویدادهای روی این دستگاه پاک شود؟')) {
                    void clearFieldState().then(() => { setState(null); setActiveCode(''); });
                  }
                }}>
                  پاک‌کردن بسته از این دستگاه
                </button>
              </div>
            </>
          )}
        </section>
      )}

      {tab === 'return' && !offlineOnly && (
        <section className="form-section">
          <h2>قدم ۳ ـ برگشت و ورود اکسل نتیجه</h2>
          <p className="form-note">
            اول پیش‌نمایش را ببینید؛ هیچ داده‌ای بدون تأیید شما بازنویسی نمی‌شود.
            تعارض‌ها (مثلاً دستور کاری که در بیمارستان تمام شده) مشخص می‌شوند و
            ورود دوباره همان بسته جلوگیری می‌شود.
          </p>
          <div className="form-grid">
            <label>فایل اکسل نتیجه عملیات میدانی
              <input type="file" accept=".xlsx" onChange={(e) => {
                setReturnFile(e.target.files?.[0] ?? null);
                setPreview(null);
                setCommitMessages([]);
              }} />
            </label>
          </div>
          <div className="form-actions">
            <button className="btn btn-outline" disabled={!returnFile || busy} onClick={() => void handlePreview()}>
              پیش‌نمایش ورود
            </button>
            <button className="btn btn-gold"
              disabled={!returnFile || !preview || busy || preview.alreadyImported || !preview.packageFound}
              onClick={() => void handleCommit()}>
              تأیید و ثبت نهایی در برنامه اصلی
            </button>
          </div>
          {preview && (
            <>
              <p className="form-note">
                بسته {preview.packageCode} ـ {preview.title} ـ {preview.originHospital} ـ
                سالم {preview.okCount}، تعارض‌دار {preview.conflictCount}، خطادار {preview.errorCount}
                {preview.alreadyImported ? ' ـ این بسته قبلاً وارد شده است' : ''}
                {!preview.packageFound ? ' ـ این بسته در برنامه اصلی پیدا نشد' : ''}
              </p>
              <div className="table-wrap">
                <table>
                  <thead><tr><th>ردیف</th><th>نوع</th><th>کد دستگاه</th><th>شرح</th><th>وضعیت</th><th>پیام</th></tr></thead>
                  <tbody>
                    {preview.rows.map((r) => (
                      <tr key={r.uid}>
                        <td>{r.row}</td><td>{r.typeLabel}</td><td>{r.equipmentCode}</td>
                        <td>{r.summary}</td>
                        <td>{r.status === 'OK' ? 'سالم' : r.status === 'CONFLICT' ? 'تعارض' : 'خطا'}</td>
                        <td>{r.messages.join('؛ ')}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
          {commitMessages.length > 0 && (
            <ul>{commitMessages.map((m) => <li key={m}>{m}</li>)}</ul>
          )}
        </section>
      )}
    </div>
  );
}
