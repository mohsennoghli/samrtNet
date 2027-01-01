// خواندن بسته میدانی و ساخت اکسل نتیجه عملیات میدانی با SheetJS.
// هر دو فایل شیت‌های فارسی خوانا برای انسان و شیت _field_data با JSON
// دقیق دارند؛ برنامه اصلی و برنامه exe میدانی همین قالب را می‌خوانند.

import * as XLSX from 'xlsx';
import {
  FIELD_EVENT_LABELS,
  FIELD_STATUS_LABELS,
  type FieldEvent,
  type FieldPackage,
  type FieldState,
} from './types.ts';

const DATA_SHEET = '_field_data';
const CHUNK = 20000;

function readPayload(buffer: ArrayBuffer): Record<string, unknown> {
  const wb = XLSX.read(buffer, { type: 'array' });
  const sheet = wb.Sheets[DATA_SHEET];
  if (!sheet) {
    throw new Error(
      'این فایل داده میدانی ندارد؛ اکسل بسته میدانی صادرشده از برنامه اصلی را انتخاب کنید.',
    );
  }
  const rows = XLSX.utils.sheet_to_json<unknown[]>(sheet, { header: 1 });
  const json = rows.map((r) => String(r[0] ?? '')).join('');
  return JSON.parse(json) as Record<string, unknown>;
}

export async function parseFieldPackage(file: File): Promise<FieldPackage> {
  const payload = readPayload(await file.arrayBuffer());
  if (payload.kind !== 'FIELD_PACKAGE') {
    throw new Error('این فایل «بسته میدانی» نیست؛ فایل صادرشده از قدم آماده‌سازی را وارد کنید.');
  }
  return payload as unknown as FieldPackage;
}

function sheetFromRows(rows: (string | number)[][], widths: number[]): XLSX.WorkSheet {
  const sheet = XLSX.utils.aoa_to_sheet(rows);
  sheet['!cols'] = widths.map((w) => ({ wch: w }));
  (sheet as unknown as Record<string, unknown>)['!sheetViews'] = [{ rightToLeft: true }];
  return sheet;
}

function dataSheet(payload: unknown): XLSX.WorkSheet {
  const json = JSON.stringify(payload);
  const rows: string[][] = [];
  for (let i = 0; i < json.length; i += CHUNK) rows.push([json.slice(i, i + CHUNK)]);
  return XLSX.utils.aoa_to_sheet(rows);
}

export function buildResultWorkbook(state: FieldState): Blob {
  const { pkg, events, operatorName } = state;
  const exportedAt = new Date().toISOString();
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(
    wb,
    sheetFromRows(
      [
        ['شناسه بسته', pkg.packageCode],
        ['عنوان اعزام', pkg.title],
        ['بیمارستان مبدأ', pkg.originHospital],
        ['تاریخ صدور بسته', pkg.createdAt],
        ['تاریخ خروجی نتیجه', exportedAt],
        ['انجام‌دهنده میدانی', operatorName],
        ['نسخه قالب', pkg.version],
        ['تعداد رویداد', events.length],
      ],
      [28, 60],
    ),
    'مشخصات بسته',
  );
  XLSX.utils.book_append_sheet(
    wb,
    sheetFromRows(
      [
        ['ردیف', 'تاریخ و ساعت', 'نوع رویداد', 'کد دستگاه', 'شرح', 'جزئیات'],
        ...events.map((e, i) => [
          i + 1,
          e.at,
          FIELD_EVENT_LABELS[e.type],
          e.equipmentCode,
          e.summary,
          eventDetail(e),
        ]),
      ],
      [8, 22, 30, 16, 50, 70],
    ),
    'رویدادهای میدانی',
  );
  XLSX.utils.book_append_sheet(
    wb,
    sheetFromRows(
      [
        ['قدم ۳ ـ برگشت', 'این فایل را در برنامه اصلی بیمارستان، در صفحه حالت میدانی، اول پیش‌نمایش کنید و بعد از دیدن تعارض‌ها ثبت نهایی را بزنید.'],
        ['هشدار', 'شیت _field_data را حذف یا ویرایش نکنید؛ داده دقیق رویدادها در آن است. ورود دوباره همین بسته در برنامه اصلی جلوگیری می‌شود.'],
      ],
      [28, 110],
    ),
    'راهنما',
  );
  XLSX.utils.book_append_sheet(
    wb,
    dataSheet({
      kind: 'FIELD_RESULT',
      version: pkg.version,
      packageCode: pkg.packageCode,
      exportedAt,
      operatorName,
      events,
    }),
    DATA_SHEET,
  );
  const out = XLSX.write(wb, { bookType: 'xlsx', type: 'array' }) as ArrayBuffer;
  return new Blob([out], {
    type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  });
}

function eventDetail(e: FieldEvent): string {
  const parts: string[] = [];
  if (e.description) parts.push(e.description);
  if (e.woNo) parts.push(`دستور کار: ${e.woNo}`);
  if (e.laborHours != null) parts.push(`زمان کار: ${e.laborHours} ساعت`);
  if (e.downtimeHours != null) parts.push(`خواب دستگاه: ${e.downtimeHours} ساعت`);
  if (e.parts?.length) {
    parts.push('قطعه مصرفی: ' + e.parts.map((p) => `${p.partCode} × ${p.qty}`).join('، '));
  }
  if (e.resultNotes) parts.push(e.resultNotes);
  if (e.checklistResults?.length) {
    parts.push(
      e.checklistResults
        .map((r) => `${r.title}: ${r.result === 'FAIL' ? 'ناموفق' : 'انجام شد'}${r.value ? ` (${r.value})` : ''}`)
        .join('؛ '),
    );
  }
  if (e.nextPmDue) parts.push(`سررسید بعدی PM: ${e.nextPmDue}`);
  if (e.calibrationResult) parts.push(`نتیجه کالیبراسیون: ${e.calibrationResult}`);
  if (e.measuredValue) parts.push(`مقدار اندازه‌گیری: ${e.measuredValue}`);
  if (e.nextCalibrationDue) parts.push(`سررسید بعدی کالیبراسیون: ${e.nextCalibrationDue}`);
  if (e.toLocation) parts.push(`تحویل به: ${e.toLocation}${e.receiverName ? ` ـ گیرنده: ${e.receiverName}` : ''}`);
  if (e.finalStatus) parts.push(`وضعیت نهایی: ${FIELD_STATUS_LABELS[e.finalStatus] ?? e.finalStatus}`);
  if (e.note) parts.push(e.note);
  if (e.photoName) parts.push(`عکس: ${e.photoName}`);
  return parts.join(' | ');
}

export function downloadBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  a.click();
  URL.revokeObjectURL(url);
}
