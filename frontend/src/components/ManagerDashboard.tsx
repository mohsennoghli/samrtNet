import { useEffect, useMemo, useState } from 'react';
import { jalaaliMonthLength, toGregorian, toJalaali } from 'jalaali-js';
import {
  downloadManagerDashboardExcel,
  getManagerDashboard,
  getManagerDashboardOptions,
} from '../api.ts';
import type {
  DashboardCostRow,
  ManagerDashboard as ManagerDashboardData,
  ManagerDashboardOptions,
  ParetoRow,
  ReliabilityRow,
} from '../types.ts';
import {
  formatMoney,
  formatMoneyShort,
  showJalaliDate,
  showJalaliDateTime,
  toFaDigits,
  WORK_ORDER_STATUS_LABELS,
} from '../labels.ts';

// داشبورد مدیر (گام ۱۶): کامل‌کردن داشبورد موجود صفحه خانه با KPI،
// پارتو خرابی، MTBF/MTTR، آپ‌تایم و هزینه هر بخش؛ نمودارها SVG سبک
// خود پروژه‌اند و تعریف هر شاخص کنار عددش نوشته شده است.

type RangeKey = 'month' | 'months3' | 'months12' | 'custom';
type ParetoKind = 'cause' | 'mode' | 'system';

const RANGE_LABELS: Record<RangeKey, string> = {
  month: 'ماه جاری شمسی',
  months3: '۳ ماه اخیر',
  months12: '۱۲ ماه اخیر',
  custom: 'بازه دستی شمسی',
};

const PARETO_LABELS: Record<ParetoKind, string> = {
  cause: 'بر اساس علت خرابی',
  mode: 'بر اساس حالت خرابی',
  system: 'بر اساس سیستم خرابی',
};

function isoOf(date: Date): string {
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${m}-${d}`;
}

function jalaliToIso(jy: number, jm: number, jd: number): string {
  const g = toGregorian(jy, jm, jd);
  return isoOf(new Date(g.gy, g.gm - 1, g.gd));
}

/** بازه میلادی متناظر با انتخاب شمسی؛ پایان بازه امروز است. */
function rangeOf(key: Exclude<RangeKey, 'custom'>): { from: string; to: string } {
  const today = new Date();
  const j = toJalaali(today);
  const monthsBack = key === 'month' ? 0 : key === 'months3' ? 2 : 11;
  let jy = j.jy;
  let jm = j.jm - monthsBack;
  while (jm <= 0) {
    jm += 12;
    jy -= 1;
  }
  return { from: jalaliToIso(jy, jm, 1), to: isoOf(today) };
}

/** «۱۴۰۵/۰۱/۰۱» یا «1405-1-1» را به ISO میلادی تبدیل می‌کند. */
function parseJalaliInput(value: string): string | null {
  const normalized = value
    .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)))
    .trim();
  const parts = normalized.split(/[/-]/).map(Number);
  if (parts.length !== 3 || parts.some((p) => !Number.isInteger(p))) {
    return null;
  }
  const [jy, jm, jd] = parts;
  if (jy < 1300 || jy > 1500 || jm < 1 || jm > 12) return null;
  if (jd < 1 || jd > jalaaliMonthLength(jy, jm)) return null;
  return jalaliToIso(jy, jm, jd);
}

function faNumber(value: number, digits = 0): string {
  return toFaDigits(value.toFixed(digits).replace('.', '٫'));
}

function faHours(value?: number | null): string {
  if (value == null) return 'داده کافی نیست';
  const hours = `${faNumber(value, value < 10 ? 1 : 0)} ساعت`;
  if (value >= 48) {
    return `${hours} (${faNumber(value / 24, 1)} روز)`;
  }
  return hours;
}

function faPct(value?: number | null): string {
  return value == null ? 'داده کافی نیست' : `${faNumber(value, 1)}٪`;
}

interface KpiCard {
  label: string;
  value: string;
  definition: string;
  alert?: boolean;
}

function kpiCards(data: ManagerDashboardData): KpiCard[] {
  const k = data.kpis;
  return [
    {
      label: 'دستگاه فعال',
      value: toFaDigits(k.activeEquipment),
      definition: `از ${toFaDigits(k.equipmentTotal)} دستگاه فیلتر؛ فعال یا رزرو آماده‌به‌کار، همین لحظه`,
    },
    {
      label: 'دستگاه خراب',
      value: toFaDigits(k.inRepairEquipment),
      definition: 'وضعیت در حال تعمیر، همین لحظه',
      alert: k.inRepairEquipment > 0,
    },
    {
      label: 'خارج از سرویس',
      value: toFaDigits(k.outOfServiceEquipment),
      definition: `متوقف، پیدا‌نشده یا UTL؛ اسقاط‌شده جدا: ${toFaDigits(k.scrappedEquipment)}`,
      alert: k.outOfServiceEquipment > 0,
    },
    {
      label: 'دستور کار باز',
      value: toFaDigits(k.openWorkOrders),
      definition: `انجام‌نشده و بسته‌نشده؛ معوق (باز بیش از ۷ روز): ${toFaDigits(k.overdueWorkOrders)}`,
      alert: k.overdueWorkOrders > 0,
    },
    {
      label: 'درخواست تعمیر در انتظار',
      value: toFaDigits(k.pendingRepairRequests),
      definition: 'جدید یا در حال بررسی، هنوز دستور کار نشده',
    },
    {
      label: 'PM انجام‌شده و به‌موقع',
      value: `${toFaDigits(k.pmOnTime)} از ${toFaDigits(k.pmCompleted)}`,
      definition: `در بازه؛ به‌موقع یعنی حداکثر ۷ روز پس از گشایش تمام شده (${faPct(k.pmOnTimePct)})`,
    },
    {
      label: 'برنامه PM معوق',
      value: toFaDigits(k.overduePmPlans),
      definition: 'برنامه فعال با سررسید گذشته، همین لحظه',
      alert: k.overduePmPlans > 0,
    },
    {
      label: 'میانگین زمان پاسخ',
      value: faHours(k.avgResponseHours),
      definition: `از ثبت درخواست تا گشایش دستور کار (${toFaDigits(k.responseSamples)} نمونه در بازه)`,
    },
    {
      label: 'میانگین زمان انجام',
      value: faHours(k.avgCompletionHours),
      definition: `از گشایش تا انجام دستور کارهای تمام‌شده بازه (${toFaDigits(k.completionSamples)} نمونه)`,
    },
    {
      label: 'خرابی و زمان خواب بازه',
      value: `${toFaDigits(k.failures)} خرابی`,
      definition: `دستور کار تعمیری گشوده‌شده در بازه؛ زمان خواب ثبت‌شده ${faHours(k.downtimeHours)}`,
    },
    {
      label: 'آپ‌تایم کلی',
      value: faPct(k.uptimePct),
      definition: 'دسترس‌پذیری بر اساس زمان خواب ثبت‌شده و فرض کارکرد شبانه‌روزی',
    },
    {
      label: 'هزینه کل دوره',
      value: formatMoneyShort(k.totalCost),
      definition: `قطعات خالص ${formatMoneyShort(k.partsCost)} + اجرت ${formatMoneyShort(k.laborCost)} + سهم قرارداد ${formatMoneyShort(k.contractCost)}`,
    },
  ];
}

// نمودار پارتو: میله تعداد (راست‌به‌چپ) + خط درصد تجمعی
function ParetoChart({
  rows,
  selectedKey,
  onSelect,
}: {
  rows: ParetoRow[];
  selectedKey: string | null;
  onSelect: (row: ParetoRow) => void;
}) {
  const shown = rows.slice(0, 10);
  if (shown.length === 0) {
    return <p className="empty-note">در این بازه خرابی ثبت‌شده‌ای نیست.</p>;
  }
  const width = 760;
  const height = 300;
  const padTop = 24;
  const padBottom = 64;
  const padSide = 58;
  const plotW = width - padSide * 2;
  const plotH = height - padTop - padBottom;
  const maxCount = Math.max(...shown.map((r) => r.count), 1);
  const slot = plotW / shown.length;
  const barW = Math.min(52, slot * 0.62);
  // راست‌به‌چپ: پرتکرارترین علت سمت راست
  const centerX = (i: number) => width - padSide - slot * (i + 0.5);
  const yForCount = (count: number) =>
    padTop + plotH - (count / maxCount) * plotH;
  const yForPct = (pct: number) => padTop + plotH - (pct / 100) * plotH;
  const linePoints = shown
    .map((r, i) => `${centerX(i)},${yForPct(r.cumulativePct)}`)
    .join(' ');
  return (
    <svg
      viewBox={`0 0 ${width} ${height}`}
      className="manager-chart"
      role="img"
      aria-label="نمودار پارتو خرابی‌ها با خط درصد تجمعی"
    >
      {[0, 25, 50, 75, 100].map((pct) => (
        <g key={pct}>
          <line
            x1={padSide}
            x2={width - padSide}
            y1={yForPct(pct)}
            y2={yForPct(pct)}
            className="manager-chart-grid"
          />
          <text
            x={width - 4}
            y={yForPct(pct) + 4}
            textAnchor="end"
            className="manager-chart-axis"
          >
            {toFaDigits(pct)}٪
          </text>
        </g>
      ))}
      {/* خط ۸۰ درصد پارتو */}
      <line
        x1={padSide}
        x2={width - padSide}
        y1={yForPct(80)}
        y2={yForPct(80)}
        className="manager-chart-eighty"
      />
      {shown.map((row, i) => (
        <g key={row.key}>
          <rect
            x={centerX(i) - barW / 2}
            y={yForCount(row.count)}
            width={barW}
            height={padTop + plotH - yForCount(row.count)}
            rx={4}
            className={
              selectedKey === row.key
                ? 'manager-chart-bar selected'
                : 'manager-chart-bar'
            }
            onClick={() => onSelect(row)}
          >
            <title>{`${row.label}: ${row.count} خرابی (${row.pct}٪)`}</title>
          </rect>
          <text
            x={centerX(i)}
            y={yForCount(row.count) - 6}
            textAnchor="middle"
            className="manager-chart-value"
          >
            {toFaDigits(row.count)}
          </text>
          <text
            x={centerX(i)}
            y={height - padBottom + 16}
            textAnchor="end"
            className="manager-chart-label"
            transform={`rotate(-30 ${centerX(i)} ${height - padBottom + 16})`}
          >
            {row.label.length > 18 ? `${row.label.slice(0, 17)}…` : row.label}
          </text>
        </g>
      ))}
      <polyline points={linePoints} className="manager-chart-line" />
      {shown.map((row, i) => (
        <circle
          key={`dot-${row.key}`}
          cx={centerX(i)}
          cy={yForPct(row.cumulativePct)}
          r={4}
          className="manager-chart-dot"
        >
          <title>{`تجمعی تا «${row.label}»: ${row.cumulativePct}٪`}</title>
        </circle>
      ))}
    </svg>
  );
}

// میله‌های ساده روند ماهانه (خرابی یا هزینه)
function TrendBars({
  title,
  labels,
  values,
  format,
  color,
}: {
  title: string;
  labels: string[];
  values: number[];
  format: (value: number) => string;
  color: string;
}) {
  const width = 560;
  const height = 220;
  const padTop = 26;
  const padBottom = 52;
  const padSide = 16;
  const plotW = width - padSide * 2;
  const plotH = height - padTop - padBottom;
  const max = Math.max(...values, 1);
  const slot = plotW / Math.max(values.length, 1);
  const barW = Math.min(34, slot * 0.62);
  const centerX = (i: number) => width - padSide - slot * (i + 0.5);
  return (
    <div className="manager-trend-panel">
      <h4>{title}</h4>
      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="manager-chart"
        role="img"
        aria-label={title}
      >
        {values.map((value, i) => {
          const barH = (value / max) * plotH;
          return (
            <g key={`${labels[i]}-${i}`}>
              <rect
                x={centerX(i) - barW / 2}
                y={padTop + plotH - barH}
                width={barW}
                height={Math.max(barH, value > 0 ? 3 : 0)}
                rx={3}
                fill={color}
              >
                <title>{`${labels[i]}: ${format(value)}`}</title>
              </rect>
              <text
                x={centerX(i)}
                y={padTop + plotH - barH - 5}
                textAnchor="middle"
                className="manager-chart-value"
              >
                {value > 0 ? format(value) : ''}
              </text>
              <text
                x={centerX(i)}
                y={height - padBottom + 16}
                textAnchor="middle"
                className="manager-chart-label"
                transform={`rotate(-38 ${centerX(i)} ${height - padBottom + 16})`}
              >
                {labels[i]}
              </text>
            </g>
          );
        })}
      </svg>
    </div>
  );
}

// هزینه انباشته هر بخش/دسته: قطعات + اجرت + سهم قرارداد
function CostStackBars({ rows }: { rows: DashboardCostRow[] }) {
  const max = Math.max(...rows.map((r) => r.totalCost), 1);
  if (rows.length === 0) {
    return <p className="empty-note">داده‌ای برای نمایش نیست.</p>;
  }
  return (
    <ul className="manager-cost-bars">
      {rows.map((row) => (
        <li key={row.key}>
          <div className="manager-cost-head">
            <span>
              {row.label}
              <span className="manager-cost-meta">
                {' '}
                ({toFaDigits(row.equipmentCount)} دستگاه،{' '}
                {toFaDigits(row.failures)} خرابی)
              </span>
            </span>
            <span>
              {formatMoneyShort(row.totalCost)} ({faPct(row.sharePct)})
            </span>
          </div>
          <div className="manager-cost-track">
            <span
              className="manager-cost-parts"
              style={{ width: `${(row.partsCost / max) * 100}%` }}
              title={`قطعات خالص: ${formatMoney(row.partsCost)}`}
            />
            <span
              className="manager-cost-labor"
              style={{ width: `${(row.laborCost / max) * 100}%` }}
              title={`اجرت: ${formatMoney(row.laborCost)}`}
            />
            <span
              className="manager-cost-contract"
              style={{ width: `${(row.contractCost / max) * 100}%` }}
              title={`سهم قرارداد: ${formatMoney(row.contractCost)}`}
            />
          </div>
        </li>
      ))}
    </ul>
  );
}

function ReliabilityTable({
  title,
  rows,
  onOpenEquipment,
}: {
  title: string;
  rows: ReliabilityRow[];
  onOpenEquipment?: (id: number) => void;
}) {
  return (
    <div className="manager-table-block">
      <h4>{title}</h4>
      {rows.length === 0 ? (
        <p className="empty-note">داده‌ای برای نمایش نیست.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>عنوان</th>
                <th>دستگاه</th>
                <th>خرابی</th>
                <th>زمان خواب</th>
                <th>MTBF</th>
                <th>MTTR</th>
                <th>آپ‌تایم</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={row.key}>
                  <td>
                    {onOpenEquipment ? (
                      <button
                        type="button"
                        className="link-btn"
                        onClick={() => onOpenEquipment(Number(row.key))}
                      >
                        {row.label}
                      </button>
                    ) : (
                      row.label
                    )}
                  </td>
                  <td>{toFaDigits(row.equipmentCount)}</td>
                  <td>{toFaDigits(row.failures)}</td>
                  <td>{faHours(row.downtimeHours)}</td>
                  <td>{faHours(row.mtbfHours)}</td>
                  <td>
                    {faHours(row.mttrHours)}
                    {row.mttrHours != null
                      ? ` (${toFaDigits(row.mttrSamples)} نمونه)`
                      : ''}
                  </td>
                  <td>{faPct(row.uptimePct)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

function CostTable({ title, rows }: { title: string; rows: DashboardCostRow[] }) {
  return (
    <div className="manager-table-block">
      <h4>{title}</h4>
      <CostStackBars rows={rows} />
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>عنوان</th>
              <th>قطعات خالص</th>
              <th>اجرت</th>
              <th>سهم قرارداد</th>
              <th>جمع</th>
              <th>سهم از کل</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.key}>
                <td>{row.label}</td>
                <td>{formatMoney(row.partsCost)}</td>
                <td>{formatMoney(row.laborCost)}</td>
                <td>{formatMoney(row.contractCost)}</td>
                <td>{formatMoney(row.totalCost)}</td>
                <td>{faPct(row.sharePct)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

interface ManagerDashboardProps {
  onOpenEquipment: (id: number) => void;
  onOpenWorkOrder: (id: number) => void;
}

export default function ManagerDashboard({
  onOpenEquipment,
  onOpenWorkOrder,
}: ManagerDashboardProps) {
  const [rangeKey, setRangeKey] = useState<RangeKey>('months12');
  const [customFrom, setCustomFrom] = useState('');
  const [customTo, setCustomTo] = useState('');
  const [locationId, setLocationId] = useState<number | null>(null);
  const [categoryId, setCategoryId] = useState<number | null>(null);
  const [options, setOptions] = useState<ManagerDashboardOptions | null>(null);
  const [data, setData] = useState<ManagerDashboardData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);
  const [paretoKind, setParetoKind] = useState<ParetoKind>('cause');
  const [selectedPareto, setSelectedPareto] = useState<ParetoRow | null>(null);

  const range = useMemo(() => {
    if (rangeKey !== 'custom') return rangeOf(rangeKey);
    const from = parseJalaliInput(customFrom);
    const to = parseJalaliInput(customTo);
    return from && to ? { from, to } : null;
  }, [rangeKey, customFrom, customTo]);

  useEffect(() => {
    getManagerDashboardOptions()
      .then(setOptions)
      .catch(() => setOptions(null));
  }, []);

  useEffect(() => {
    if (!range) {
      setLoading(false);
      return;
    }
    let cancelled = false;
    setLoading(true);
    setError(null);
    getManagerDashboard({ ...range, locationId, categoryId })
      .then((result) => {
        if (!cancelled) {
          setData(result);
          setSelectedPareto(null);
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : 'خطایی در دریافت داشبورد مدیر رخ داد.',
          );
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [range, locationId, categoryId]);

  const paretoRows = data
    ? paretoKind === 'cause'
      ? data.paretoByCause
      : paretoKind === 'mode'
        ? data.paretoByMode
        : data.paretoBySystem
    : [];

  const drilldown = useMemo(() => {
    if (!data || !selectedPareto) return [];
    return data.failureWorkOrders.filter((wo) => {
      const key =
        paretoKind === 'cause'
          ? wo.causeKey
          : paretoKind === 'mode'
            ? wo.modeKey
            : wo.systemKey;
      return key === selectedPareto.key;
    });
  }, [data, selectedPareto, paretoKind]);

  async function handleDownload() {
    if (!range) return;
    setDownloading(true);
    setError(null);
    try {
      await downloadManagerDashboardExcel({ ...range, locationId, categoryId });
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'دانلود اکسل داشبورد ناموفق بود.',
      );
    } finally {
      setDownloading(false);
    }
  }

  function handlePrint() {
    document.body.classList.add('printing-manager');
    const cleanup = () => {
      document.body.classList.remove('printing-manager');
      window.removeEventListener('afterprint', cleanup);
    };
    window.addEventListener('afterprint', cleanup);
    window.print();
    window.setTimeout(cleanup, 1000);
  }

  return (
    <section className="home-section manager-dashboard" aria-label="داشبورد مدیر">
      <div className="section-head">
        <h2>داشبورد مدیر — KPI، پارتو، MTBF/MTTR، آپ‌تایم و هزینه هر بخش</h2>
      </div>

      <div className="manager-filters no-print">
        <div className="chip-row" role="tablist" aria-label="بازه زمانی داشبورد">
          {(Object.keys(RANGE_LABELS) as RangeKey[]).map((key) => (
            <button
              key={key}
              type="button"
              role="tab"
              aria-selected={rangeKey === key}
              className={`chip${rangeKey === key ? ' active' : ''}`}
              onClick={() => setRangeKey(key)}
            >
              {RANGE_LABELS[key]}
            </button>
          ))}
        </div>
        {rangeKey === 'custom' && (
          <div className="manager-custom-range">
            <label>
              از تاریخ شمسی
              <input
                value={customFrom}
                onChange={(e) => setCustomFrom(e.target.value)}
                placeholder="۱۴۰۴/۱۰/۰۱"
                inputMode="numeric"
              />
            </label>
            <label>
              تا تاریخ شمسی
              <input
                value={customTo}
                onChange={(e) => setCustomTo(e.target.value)}
                placeholder="۱۴۰۵/۱۰/۱۰"
                inputMode="numeric"
              />
            </label>
            {!range && (
              <span className="manager-range-hint">
                هر دو تاریخ را شمسی وارد کنید؛ مثل ۱۴۰۵/۰۱/۰۱
              </span>
            )}
          </div>
        )}
        <div className="manager-filter-selects">
          <label>
            بخش
            <select
              value={locationId ?? ''}
              onChange={(e) =>
                setLocationId(e.target.value ? Number(e.target.value) : null)
              }
            >
              <option value="">همه بخش‌ها</option>
              {(options?.locations ?? []).map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name} ({toFaDigits(option.equipmentCount)} دستگاه)
                </option>
              ))}
            </select>
          </label>
          <label>
            دسته دستگاه
            <select
              value={categoryId ?? ''}
              onChange={(e) =>
                setCategoryId(e.target.value ? Number(e.target.value) : null)
              }
            >
              <option value="">همه دسته‌ها</option>
              {(options?.categories ?? []).map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name} ({toFaDigits(option.equipmentCount)} دستگاه)
                </option>
              ))}
            </select>
          </label>
          <button
            type="button"
            className="btn btn-gold"
            onClick={() => void handleDownload()}
            disabled={!range || downloading || loading}
          >
            {downloading ? 'در حال دانلود…' : 'دانلود اکسل داشبورد'}
          </button>
          <button
            type="button"
            className="btn"
            onClick={handlePrint}
            disabled={!data}
          >
            چاپ داشبورد
          </button>
        </div>
      </div>

      {loading && <p className="loading">در حال محاسبه داشبورد مدیر…</p>}
      {error && (
        <div className="error-box">
          <p>{error}</p>
        </div>
      )}

      {!loading && data && (
        <>
          <p className="manager-period">
            بازه: {showJalaliDate(data.from)} تا {showJalaliDate(data.to)} (
            {toFaDigits(data.periodDays)} روز)
            {locationId != null || categoryId != null
              ? ' — با فیلتر انتخاب‌شده'
              : ''}
          </p>

          <div className="manager-kpi-grid">
            {kpiCards(data).map((card) => (
              <div
                key={card.label}
                className={`manager-kpi-card${card.alert ? ' alert' : ''}`}
              >
                <span className="manager-kpi-label">{card.label}</span>
                <span className="manager-kpi-value">{card.value}</span>
                <span className="manager-kpi-definition">
                  {card.definition}
                </span>
              </div>
            ))}
          </div>

          <div className="detail-section manager-block">
            <div className="section-head">
              <h3>پارتو خرابی‌ها</h3>
              <div className="chip-row no-print" role="tablist" aria-label="نوع پارتو">
                {(Object.keys(PARETO_LABELS) as ParetoKind[]).map((kind) => (
                  <button
                    key={kind}
                    type="button"
                    role="tab"
                    aria-selected={paretoKind === kind}
                    className={`chip${paretoKind === kind ? ' active' : ''}`}
                    onClick={() => {
                      setParetoKind(kind);
                      setSelectedPareto(null);
                    }}
                  >
                    {PARETO_LABELS[kind]}
                  </button>
                ))}
              </div>
            </div>
            <p className="chart-note">
              میله‌ها تعداد خرابی و خط، درصد تجمعی است؛ خط چین ۸۰٪ نشان
              می‌دهد چند علت اول، بخش اصلی خرابی‌ها را می‌سازند. روی میله یا
              ردیف جدول بزنید تا دستور کارهای همان علت دیده شود.
            </p>
            <ParetoChart
              rows={paretoRows}
              selectedKey={selectedPareto?.key ?? null}
              onSelect={setSelectedPareto}
            />
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>عنوان</th>
                    <th>خرابی</th>
                    <th>درصد</th>
                    <th>درصد تجمعی</th>
                    <th>زمان خواب</th>
                    <th>هزینه قطعه و اجرت</th>
                  </tr>
                </thead>
                <tbody>
                  {paretoRows.map((row) => (
                    <tr
                      key={row.key}
                      className={
                        selectedPareto?.key === row.key ? 'row-selected' : ''
                      }
                      onClick={() => setSelectedPareto(row)}
                    >
                      <td>{row.label}</td>
                      <td>{toFaDigits(row.count)}</td>
                      <td>{faPct(row.pct)}</td>
                      <td>{faPct(row.cumulativePct)}</td>
                      <td>{faHours(row.downtimeHours)}</td>
                      <td>{formatMoney(row.workOrderCost)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {selectedPareto && (
              <div className="manager-drilldown">
                <h4>
                  دستور کارهای «{selectedPareto.label}» (
                  {toFaDigits(drilldown.length)} مورد)
                </h4>
                {drilldown.map((wo) => (
                  <button
                    key={wo.id}
                    type="button"
                    className="task-row"
                    onClick={() => onOpenWorkOrder(wo.id)}
                  >
                    <span className="task-main">
                      <span className="task-title">
                        {wo.woNo} — {wo.equipmentCode} {wo.equipmentName}
                      </span>
                      <span className="task-meta">
                        {wo.locationName} • {wo.causeLabel} • گشایش{' '}
                        {showJalaliDateTime(wo.openedAt)}
                        {wo.downtimeHours != null
                          ? ` • خواب ${faHours(wo.downtimeHours)}`
                          : ''}
                      </span>
                    </span>
                    <span className="pill">
                      {WORK_ORDER_STATUS_LABELS[wo.status ?? ''] ??
                        wo.status ??
                        '—'}
                    </span>
                  </button>
                ))}
              </div>
            )}
          </div>

          <div className="detail-section manager-block">
            <h3>MTBF، MTTR و آپ‌تایم</h3>
            <p className="chart-note">
              MTBF (میانگین زمان بین خرابی‌ها) = ساعت کارکرد ÷ تعداد خرابی؛
              ساعت کارکرد = تعداد دستگاه × روزهای بازه × ۲۴ − زمان خواب
              ثبت‌شده (فرض کارکرد شبانه‌روزی). MTTR (میانگین زمان تعمیر) =
              میانگین زمان خواب ثبت‌شده تعمیرهای انجام‌شده بازه. آپ‌تایم =
              سهم زمانی که دستگاه‌ها خواب ثبت‌شده نداشته‌اند. با نمونه کمتر
              از دو، «داده کافی نیست» می‌آید و عدد جعلی ساخته نمی‌شود.
            </p>
            <div className="manager-overall-reliability">
              <span>
                کلی: MTBF <strong>{faHours(data.reliabilityOverall.mtbfHours)}</strong>
              </span>
              <span>
                MTTR <strong>{faHours(data.reliabilityOverall.mttrHours)}</strong>
              </span>
              <span>
                آپ‌تایم <strong>{faPct(data.reliabilityOverall.uptimePct)}</strong>
              </span>
              <span>
                {toFaDigits(data.reliabilityOverall.failures)} خرابی،{' '}
                {faHours(data.reliabilityOverall.downtimeHours)} خواب ثبت‌شده
              </span>
            </div>
            <ReliabilityTable
              title="به تفکیک دسته دستگاه"
              rows={data.reliabilityByCategory}
            />
            <ReliabilityTable
              title="به تفکیک بخش"
              rows={data.reliabilityByLocation}
            />
            <ReliabilityTable
              title="دستگاه‌های پرخرابی بازه"
              rows={data.topFailureDevices}
              onOpenEquipment={onOpenEquipment}
            />
          </div>

          <div className="detail-section manager-block">
            <h3>هزینه دوره هر بخش و هر دسته</h3>
            <p className="chart-note">
              <span className="manager-legend-dot parts" /> قطعات خالص از
              برگشت <span className="manager-legend-dot labor" /> اجرت
              ثبت‌شده <span className="manager-legend-dot contract" /> سهم
              قرارداد سرویس به نسبت روزهای هم‌پوشانی با بازه
            </p>
            <CostTable title="هزینه هر بخش" rows={data.costByLocation} />
            <CostTable title="هزینه هر دسته" rows={data.costByCategory} />
          </div>

          <div className="detail-section manager-block">
            <h3>روند ماهانه شمسی هزینه و خرابی</h3>
            <div className="manager-trend-grid">
              <TrendBars
                title="خرابی هر ماه"
                labels={data.trend.map((r) => r.label)}
                values={data.trend.map((r) => r.failures)}
                format={(v) => toFaDigits(v)}
                color="#d63939"
              />
              <TrendBars
                title="هزینه کل هر ماه (تومان)"
                labels={data.trend.map((r) => r.label)}
                values={data.trend.map((r) => r.totalCost)}
                format={(v) => formatMoneyShort(v).replace(' تومان', '')}
                color="#206bc4"
              />
            </div>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>ماه شمسی</th>
                    <th>خرابی</th>
                    <th>PM انجام‌شده</th>
                    <th>زمان خواب</th>
                    <th>قطعات</th>
                    <th>اجرت</th>
                    <th>سهم قرارداد</th>
                    <th>جمع هزینه</th>
                  </tr>
                </thead>
                <tbody>
                  {data.trend.map((row) => (
                    <tr key={`${row.from}-${row.to}`}>
                      <td>{row.label}</td>
                      <td>{toFaDigits(row.failures)}</td>
                      <td>{toFaDigits(row.pmCompleted)}</td>
                      <td>{faHours(row.downtimeHours)}</td>
                      <td>{formatMoney(row.partsCost)}</td>
                      <td>{formatMoney(row.laborCost)}</td>
                      <td>{formatMoney(row.contractCost)}</td>
                      <td>{formatMoney(row.totalCost)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="detail-section manager-block manager-notes">
            <h3>محدودیت داده و روش محاسبه</h3>
            <ul>
              {data.notes.map((note) => (
                <li key={note}>{note}</li>
              ))}
            </ul>
          </div>
        </>
      )}
    </section>
  );
}
