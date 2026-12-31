// نمودارهای ساده با SVG خالص (بدون کتابخانه) برای صفحه خانه
import { toFaDigits } from '@/shared/lib/format.ts';

export interface ChartSlice {
  label: string;
  value: number;
  color: string;
}

// نمودار دایره‌ای (دونات) با راهنما
export function DonutChart({
  data,
  centerLabel,
}: {
  data: ChartSlice[];
  centerLabel: string;
}) {
  const total = data.reduce((sum, d) => sum + d.value, 0);
  if (total === 0) {
    return <p className="empty-note">داده‌ای برای نمایش نیست.</p>;
  }
  const R = 70;
  const C = 2 * Math.PI * R;
  let offset = 0;
  const segments = data
    .filter((d) => d.value > 0)
    .map((d) => {
      const len = (d.value / total) * C;
      const seg = {
        ...d,
        dasharray: `${len} ${C - len}`,
        dashoffset: -offset,
      };
      offset += len;
      return seg;
    });

  return (
    <div className="chart-donut-wrap">
      <svg
        viewBox="0 0 200 200"
        className="chart-donut"
        role="img"
        aria-label={centerLabel}
      >
        <g transform="rotate(-90 100 100)">
          {segments.map((s) => (
            <circle
              key={s.label}
              cx="100"
              cy="100"
              r={R}
              fill="none"
              stroke={s.color}
              strokeWidth="28"
              strokeDasharray={s.dasharray}
              strokeDashoffset={s.dashoffset}
            />
          ))}
        </g>
        <text x="100" y="98" textAnchor="middle" className="chart-donut-total">
          {toFaDigits(total)}
        </text>
        <text x="100" y="122" textAnchor="middle" className="chart-donut-label">
          {centerLabel}
        </text>
      </svg>
      <ul className="chart-legend">
        {data
          .filter((d) => d.value > 0)
          .map((d) => (
            <li key={d.label}>
              <span className="chart-dot" style={{ background: d.color }} />
              <span>{d.label}</span>
              <span className="chart-legend-value">
                {toFaDigits(d.value)} (
                {toFaDigits(Math.round((d.value / total) * 100))}٪)
              </span>
            </li>
          ))}
      </ul>
    </div>
  );
}

// نمودار میله‌ای افقی
export function BarChart({ data }: { data: ChartSlice[] }) {
  const max = Math.max(...data.map((d) => d.value), 0);
  if (max === 0) {
    return <p className="empty-note">داده‌ای برای نمایش نیست.</p>;
  }
  return (
    <ul className="chart-bars">
      {data.map((d) => (
        <li key={d.label}>
          <div className="chart-bar-head">
            <span>{d.label}</span>
            <span className="chart-bar-value">{toFaDigits(d.value)}</span>
          </div>
          <div className="chart-bar-track">
            <div
              className="chart-bar-fill"
              style={{
                width: `${(d.value / max) * 100}%`,
                background: d.color,
              }}
            />
          </div>
        </li>
      ))}
    </ul>
  );
}

// حلقه درصد (مثلاً انطباق سرویس دوره‌ای)
export function RingGauge({
  percent,
  centerTop,
  centerBottom,
}: {
  percent: number;
  centerTop: string;
  centerBottom: string;
}) {
  const R = 70;
  const C = 2 * Math.PI * R;
  const len = (Math.max(0, Math.min(100, percent)) / 100) * C;
  return (
    <div className="chart-ring-wrap">
      <svg viewBox="0 0 200 200" className="chart-donut" role="img">
        <circle
          cx="100"
          cy="100"
          r={R}
          fill="none"
          stroke="#e6e8e9"
          strokeWidth="28"
        />
        <g transform="rotate(-90 100 100)">
          <circle
            cx="100"
            cy="100"
            r={R}
            fill="none"
            stroke="#206bc4"
            strokeWidth="28"
            strokeDasharray={`${len} ${C - len}`}
          />
        </g>
        <text x="100" y="98" textAnchor="middle" className="chart-donut-total">
          {centerTop}
        </text>
        <text x="100" y="122" textAnchor="middle" className="chart-donut-label">
          {centerBottom}
        </text>
      </svg>
    </div>
  );
}
