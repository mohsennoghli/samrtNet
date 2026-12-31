import { useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent, KeyboardEvent as ReactKeyboardEvent } from 'react';
import { searchEquipment } from '@/features/equipment/api.ts';
import { listPmPlans } from '@/features/pm/api.ts';
import { getAccreditationReport, getDashboardStats } from '@/features/reports/api.ts';
import {
  listMyWorkOrders,
  listRepairRequests,
  listWorkOrders,
} from '@/features/work-orders/api.ts';
import type { AuthUser } from '@/features/admin/types.ts';
import type { Equipment } from '@/features/equipment/types.ts';
import type { PmPlanItem } from '@/features/pm/types.ts';
import type { AccreditationReport, DashboardStats } from '@/features/reports/types.ts';
import type { RepairRequest, WorkOrder } from '@/features/work-orders/types.ts';
import EquipmentCard from '@/features/equipment/components/EquipmentCard.tsx';
import Icon, { type IconName } from '@/shared/components/icons.tsx';
import Modal from '@/shared/components/Modal.tsx';
import { BarChart, DonutChart, RingGauge } from '@/shared/components/Charts.tsx';
import ManagerDashboard from '@/features/reports/components/ManagerDashboard.tsx';
import { EQUIPMENT_STATUS_LABELS } from '@/features/equipment/labels.ts';
import {
  REQUEST_STATUS_LABELS,
  SEVERITY_LABELS,
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_STATUS_LABELS,
} from '@/features/work-orders/labels.ts';
import { showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';

const CALIBRATION_RESULT_LABELS: Record<string, string> = {
  GREEN: 'قبول',
  YELLOW: 'مشروط',
  RED: 'رد',
};

const EQUIPMENT_STATUS_COLORS: Record<string, string> = {
  ACTIVE: '#2fb344',
  IN_REPAIR: '#f59f00',
  STOPPED: '#d63939',
  RESERVED: '#206bc4',
  MISSING: '#d63939',
  UNABLE_TO_LOCATE: '#862e9c',
  SCRAPPED: '#6c7a91',
};

const WORK_ORDER_STATUS_COLORS: Record<string, string> = {
  NEW: '#1d273b',
  ASSIGNED: '#206bc4',
  IN_PROGRESS: '#f59f00',
  WAITING_PART: '#f76707',
  WAITING_DECISION: '#6c7a91',
  DONE: '#206bc4',
  RETURNED: '#d63939',
  CLOSED: '#2fb344',
};

const CALIBRATION_RESULT_COLORS: Record<string, string> = {
  GREEN: '#2fb344',
  YELLOW: '#f59f00',
  RED: '#d63939',
};

// رنگ برچسب اولویت؛ قرمز فقط برای فوری (هشدار)، بقیه فیروزه‌ای/کهربایی/خاکستری.
const PRIORITY_COLORS: Record<string, string> = {
  LOW: '#6c7a91',
  MEDIUM: '#206bc4',
  HIGH: '#f76707',
  URGENT: '#d63939',
};

const PRIORITY_WEIGHT: Record<string, number> = {
  URGENT: 0,
  HIGH: 1,
  MEDIUM: 2,
  LOW: 3,
};

const SEVERITY_COLORS: Record<string, string> = {
  FULL_STOP: '#d63939',
  DEGRADED: '#f76707',
  TOLERABLE: '#206bc4',
};

export type HomeRoute =
  | 'list'
  | 'pm'
  | 'workorders'
  | 'myworkorders'
  | 'repair'
  | 'reports'
  | 'calendar'
  | 'missing'
  | 'users'
  | 'pilot'
  | 'reminders'
  | 'prediction';

interface HomePageProps {
  onOpenEquipment: (id: number) => void;
  onNavigate: (name: HomeRoute) => void;
  currentUser: AuthUser;
  onOpenWorkOrder: (id: number) => void;
}

type ChartModalKey = 'equipment' | 'workorders' | 'pm' | 'calibration';

// چیدمان خانه از نقش واقعی کاربر می‌آید (پنج نقش برنامه):
// مدیر سیستم و مدیر بیمارستان نمای شاخص‌ها، سرپرست نت نمای معوق‌ها،
// تکنسین نمای کارهای خودش و درخواست‌کننده نمای درخواست‌های خودش.
type RoleKind = 'manager' | 'supervisor' | 'technician' | 'requester';

function roleKindOf(roleName?: string): RoleKind {
  if (roleName === 'تکنسین') return 'technician';
  if (roleName === 'سرپرست نت') return 'supervisor';
  if (roleName === 'درخواست‌کننده') return 'requester';
  return 'manager';
}

const ROLE_FOCUS: Record<RoleKind, string> = {
  technician: 'دستور کارهای ارجاع‌شده به شما و کارهای در انتظارتان، اول همین‌جا',
  supervisor: 'معوق‌ها و کارهای نیازمند اقدام شما، اول همین‌جا',
  manager: 'شاخص‌های کلیدی و خلاصه وضعیت نت بیمارستان، اول همین‌جا',
  requester: 'درخواست‌های شما و تحویل‌های در انتظار تأییدتان، اول همین‌جا',
};

function localIsoDate(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(
    d.getDate(),
  ).padStart(2, '0')}`;
}

// فاصله روزی یک تاریخ ISO تا امروز؛ مثبت یعنی گذشته است.
function daysAgo(isoDate: string): number {
  const then = new Date(`${isoDate.slice(0, 10)}T00:00:00`);
  const now = new Date();
  now.setHours(0, 0, 0, 0);
  return Math.round((now.getTime() - then.getTime()) / 86_400_000);
}

function ageLabel(isoDate: string): string {
  const days = daysAgo(isoDate);
  if (days <= 0) return 'امروز';
  if (days === 1) return 'دیروز';
  return `${toFaDigits(days)} روز پیش`;
}

function isOpenOrder(order: WorkOrder): boolean {
  return order.status !== 'DONE' && order.status !== 'CLOSED';
}

// ترتیب کار تکنسین: برگشتی برای اصلاح اول، بعد اولویت، بعد قدیمی‌ترین.
function sortForTechnician(a: WorkOrder, b: WorkOrder): number {
  const returned = Number(b.status === 'RETURNED') - Number(a.status === 'RETURNED');
  if (returned !== 0) return returned;
  const priority =
    (PRIORITY_WEIGHT[a.priority] ?? 9) - (PRIORITY_WEIGHT[b.priority] ?? 9);
  if (priority !== 0) return priority;
  return a.openedAt < b.openedAt ? -1 : 1;
}

interface KpiCard {
  label: string;
  value: number | string;
  hint?: string;
  icon: IconName;
  route: HomeRoute;
  alert?: boolean;
}

// ردیف‌های جزئیات داخل مودال نمودار: نقطه رنگی + برچسب + تعداد + درصد
function DetailRows({
  data,
  total,
}: {
  data: { label: string; value: number; color: string }[];
  total: number;
}) {
  return (
    <ul className="modal-detail-list">
      {data.map((d) => (
        <li key={d.label} className="modal-detail-row">
          <span className="modal-dot" style={{ backgroundColor: d.color }} />
          <span className="modal-detail-label">{d.label}</span>
          <span className="modal-detail-value">{toFaDigits(d.value)}</span>
          <span className="modal-detail-pct">
            {total > 0
              ? `${toFaDigits(Math.round((d.value / total) * 100))}٪`
              : '—'}
          </span>
        </li>
      ))}
    </ul>
  );
}

// تجهیزات نمونه‌ای که در داده‌های اولیه (seed) بک‌اند وجود دارند
const SAMPLE_DEVICES = ['ونتیلاتور ICU', 'مانیتور بیمار', 'سی‌تی‌اسکن'];

export default function HomePage({
  onOpenEquipment,
  onNavigate,
  currentUser,
  onOpenWorkOrder,
}: HomePageProps) {
  const roleKind = roleKindOf(currentUser.roleName);
  const isAdmin = currentUser.roleName === 'مدیر سیستم';
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<Equipment[] | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [searched, setSearched] = useState(false);
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [report, setReport] = useState<AccreditationReport | null>(null);
  const [workOrders, setWorkOrders] = useState<WorkOrder[] | null>(null);
  const [repairRequests, setRepairRequests] = useState<RepairRequest[] | null>(null);
  const [pmPlans, setPmPlans] = useState<PmPlanItem[] | null>(null);
  const [dataError, setDataError] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [chartModal, setChartModal] = useState<ChartModalKey | null>(null);
  const debounceTimer = useRef<number | undefined>(undefined);

  // هر نقش فقط داده‌ای را می‌گیرد که خانه‌اش لازم دارد؛ همه از API موجود.
  // تکنسین از /mine (ارجاع‌شده به خودش) می‌خواند، نه فیلتر روی نام.
  useEffect(() => {
    let cancelled = false;
    setDataError(false);
    const guard = <T,>(promise: Promise<T>, apply: (value: T) => void) => {
      promise
        .then((value) => {
          if (!cancelled) apply(value);
        })
        .catch(() => {
          if (!cancelled) setDataError(true);
        });
    };
    if (roleKind === 'manager' || roleKind === 'supervisor') {
      guard(getDashboardStats(), setStats);
    }
    if (roleKind === 'manager') {
      guard(getAccreditationReport(), setReport);
    }
    guard(
      roleKind === 'technician' ? listMyWorkOrders() : listWorkOrders(),
      setWorkOrders,
    );
    if (roleKind === 'supervisor' || roleKind === 'requester') {
      guard(listRepairRequests(), setRepairRequests);
    }
    if (roleKind === 'technician' || roleKind === 'supervisor') {
      guard(listPmPlans(), setPmPlans);
    }
    return () => {
      cancelled = true;
    };
  }, [roleKind, reloadKey]);

  const todayIso = useMemo(() => localIsoDate(new Date()), []);
  const today = useMemo(() => showJalaliDate(todayIso), [todayIso]);

  // ---- داده مشتق‌شده هر نقش ----
  const openOrders = useMemo(
    () => (workOrders ?? []).filter(isOpenOrder),
    [workOrders],
  );

  // تکنسین: کارهای باز خودش (سرور فقط ارجاع‌شده به او را داده است)
  const myOpenOrders = useMemo(
    () => [...openOrders].sort(sortForTechnician),
    [openOrders],
  );
  const myWaitingOrders = useMemo(
    () =>
      myOpenOrders.filter(
        (o) => o.status === 'WAITING_PART' || o.status === 'WAITING_DECISION',
      ),
    [myOpenOrders],
  );
  const myUrgentCount = useMemo(
    () =>
      myOpenOrders.filter((o) => o.priority === 'URGENT' || o.priority === 'HIGH')
        .length,
    [myOpenOrders],
  );

  // PM سررسیدگذشته و سررسید امروز (برنامه‌ها مسئول مشخص در API ندارند؛
  // پس با عنوان سرویس‌های سررسیدشده بیمارستان نشان داده می‌شوند، نه «مال من»)
  const overduePm = useMemo(
    () =>
      (pmPlans ?? [])
        .filter((p) => p.active && p.nextDueDate && p.nextDueDate < todayIso)
        .sort((a, b) => (a.nextDueDate! < b.nextDueDate! ? -1 : 1)),
    [pmPlans, todayIso],
  );
  const dueTodayPm = useMemo(
    () =>
      (pmPlans ?? []).filter(
        (p) => p.active && p.nextDueDate === todayIso,
      ),
    [pmPlans, todayIso],
  );

  // سرپرست: درخواست در انتظار بررسی، قدیمی‌ترین اول
  const pendingRequests = useMemo(
    () =>
      (repairRequests ?? [])
        .filter((r) => r.status === 'NEW' || r.status === 'TRIAGE')
        .sort((a, b) => (a.createdAt < b.createdAt ? -1 : 1)),
    [repairRequests],
  );
  // سرپرست: دستور کار نیازمند اقدام او (بدون تکنسین، برگشتی، در انتظار تصمیم)
  const actionOrders = useMemo(
    () =>
      openOrders
        .filter(
          (o) =>
            !o.assignedToId ||
            o.status === 'RETURNED' ||
            o.status === 'WAITING_DECISION',
        )
        .sort(sortForTechnician),
    [openOrders],
  );
  const unassignedCount = useMemo(
    () => openOrders.filter((o) => !o.assignedToId).length,
    [openOrders],
  );

  // درخواست‌کننده: فقط درخواست‌ها و دستور کارهای خودش
  const myRequests = useMemo(
    () =>
      (repairRequests ?? [])
        .filter((r) => r.requesterId === currentUser.id)
        .sort((a, b) => (a.createdAt < b.createdAt ? 1 : -1)),
    [repairRequests, currentUser.id],
  );
  const myPendingRequests = useMemo(
    () => myRequests.filter((r) => r.status === 'NEW' || r.status === 'TRIAGE'),
    [myRequests],
  );
  const myOrders = useMemo(
    () =>
      (workOrders ?? [])
        .filter((o) => o.requesterId === currentUser.id)
        .sort((a, b) => (a.openedAt < b.openedAt ? 1 : -1)),
    [workOrders, currentUser.id],
  );
  const awaitingAcceptance = useMemo(
    () => myOrders.filter((o) => o.status === 'DONE'),
    [myOrders],
  );
  const myOpenRequesterOrders = useMemo(
    () => myOrders.filter(isOpenOrder),
    [myOrders],
  );

  // مدیر: آخرین دستور کارهای باز
  const recentOpenOrders = useMemo(
    () =>
      [...openOrders]
        .sort((a, b) => (a.openedAt < b.openedAt ? 1 : -1))
        .slice(0, 6),
    [openOrders],
  );

  // نوار هفته شمسی (شنبه تا جمعه) برای تکنسین
  const weekStrip = useMemo(() => {
    const now = new Date();
    const daysSinceSaturday = (now.getDay() + 1) % 7;
    const saturday = new Date(now);
    saturday.setDate(now.getDate() - daysSinceSaturday);
    const weekdayFmt = new Intl.DateTimeFormat('fa-IR', { weekday: 'short' });
    const dayFmt = new Intl.DateTimeFormat('fa-IR', { day: 'numeric' });
    return Array.from({ length: 7 }, (_, i) => {
      const d = new Date(saturday);
      d.setDate(saturday.getDate() + i);
      return {
        key: d.toDateString(),
        weekday: weekdayFmt.format(d),
        day: dayFmt.format(d),
        isToday: d.toDateString() === now.toDateString(),
      };
    });
  }, []);

  // برش‌های نمودارهای مدیر از داده واقعی گزارش اعتباربخشی
  const equipmentSlices = useMemo(
    () =>
      report
        ? Object.keys(EQUIPMENT_STATUS_COLORS).map((key) => ({
            label:
              (EQUIPMENT_STATUS_LABELS as Record<string, string>)[key] ?? key,
            value: report.equipmentByStatus[key] ?? 0,
            color: EQUIPMENT_STATUS_COLORS[key],
          }))
        : [],
    [report],
  );
  const workOrderSlices = useMemo(
    () =>
      report
        ? Object.keys(WORK_ORDER_STATUS_COLORS).map((key) => ({
            label:
              (WORK_ORDER_STATUS_LABELS as Record<string, string>)[key] ?? key,
            value: report.openWorkOrdersByStatus[key] ?? 0,
            color: WORK_ORDER_STATUS_COLORS[key],
          }))
        : [],
    [report],
  );
  const calibrationSlices = useMemo(
    () =>
      report
        ? Object.keys(CALIBRATION_RESULT_COLORS).map((key) => ({
            label: CALIBRATION_RESULT_LABELS[key] ?? key,
            value: report.calibrationResults[key] ?? 0,
            color: CALIBRATION_RESULT_COLORS[key],
          }))
        : [],
    [report],
  );
  const pmCompliance = useMemo(() => {
    if (!report || report.pmTotal === 0) return 100;
    return Math.round(((report.pmTotal - report.pmOverdue) / report.pmTotal) * 100);
  }, [report]);
  const workOrderTotal = useMemo(
    () => workOrderSlices.reduce((sum, s) => sum + s.value, 0),
    [workOrderSlices],
  );
  const calibrationTotal = useMemo(
    () => calibrationSlices.reduce((sum, s) => sum + s.value, 0),
    [calibrationSlices],
  );

  function handleChartCardKey(e: ReactKeyboardEvent, key: ChartModalKey) {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      setChartModal(key);
    }
  }

  function closeModalAndGoReports() {
    setChartModal(null);
    onNavigate('reports');
  }

  async function runSearch(q: string) {
    const trimmed = q.trim();
    if (!trimmed) {
      setResults(null);
      setSearched(false);
      setError(null);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const data = await searchEquipment(trimmed);
      setResults(data);
      setSearched(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'خطایی در جست‌وجو رخ داد.');
      setResults(null);
      setSearched(true);
    } finally {
      setLoading(false);
    }
  }

  // جست‌وجوی خودکار با کمی تاخیر هنگام تایپ (debounce)
  function handleChange(value: string) {
    setQuery(value);
    window.clearTimeout(debounceTimer.current);
    debounceTimer.current = window.setTimeout(() => {
      void runSearch(value);
    }, 500);
  }

  useEffect(() => {
    return () => window.clearTimeout(debounceTimer.current);
  }, []);

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    window.clearTimeout(debounceTimer.current);
    void runSearch(query);
  }

  // ---- کارت‌های شمارشی بالای خانه، به تفکیک نقش ----
  const alertCount = stats
    ? stats.missingSearching + stats.utlEquipment + stats.pendingDisposals
    : 0;
  const kpis: KpiCard[] =
    roleKind === 'technician'
      ? [
          {
            label: 'دستور کار باز من',
            value: myOpenOrders.length,
            hint: 'ارجاع‌شده به شما',
            icon: 'clipboard',
            route: 'myworkorders',
          },
          {
            label: 'فوری و با اولویت بالا',
            value: myUrgentCount,
            icon: 'alert',
            route: 'myworkorders',
            alert: myUrgentCount > 0,
          },
          {
            label: 'در انتظار قطعه یا تصمیم',
            value: myWaitingOrders.length,
            icon: 'wrench',
            route: 'myworkorders',
          },
          {
            label: 'سرویس سررسیدشده و امروز',
            value: overduePm.length + dueTodayPm.length,
            hint: `${toFaDigits(overduePm.length)} معوق، ${toFaDigits(dueTodayPm.length)} سررسید امروز`,
            icon: 'calendarCheck',
            route: 'calendar',
            alert: overduePm.length > 0,
          },
        ]
      : roleKind === 'supervisor'
        ? [
            {
              label: 'درخواست در انتظار بررسی',
              value: pendingRequests.length,
              icon: 'filePlus',
              route: 'repair',
              alert: pendingRequests.length > 0,
            },
            {
              label: 'دستور کار بدون تکنسین',
              value: unassignedCount,
              hint: `${toFaDigits(actionOrders.length)} کار نیازمند اقدام`,
              icon: 'clipboard',
              route: 'workorders',
              alert: unassignedCount > 0,
            },
            {
              label: 'سرویس دوره‌ای معوق',
              value: overduePm.length,
              icon: 'calendarCheck',
              route: 'pm',
              alert: overduePm.length > 0,
            },
            {
              label: 'هشدار پیدا‌نشده، UTL و اسقاط',
              value: alertCount,
              icon: 'alert',
              route: 'missing',
              alert: alertCount > 0,
            },
          ]
        : roleKind === 'requester'
          ? [
              {
                label: 'در انتظار تأیید تحویل شما',
                value: awaitingAcceptance.length,
                icon: 'shield',
                route: 'workorders',
                alert: awaitingAcceptance.length > 0,
              },
              {
                label: 'درخواست در جریان من',
                value: myPendingRequests.length,
                icon: 'filePlus',
                route: 'repair',
              },
              {
                label: 'دستور کار باز درخواست‌های من',
                value: myOpenRequesterOrders.length,
                icon: 'clipboard',
                route: 'workorders',
              },
              {
                label: 'خرابی تازه‌ای دارید؟',
                value: 'ثبت درخواست',
                icon: 'wrench',
                route: 'repair',
              },
            ]
          : stats
            ? [
                {
                  label: 'دستور کار باز',
                  value: stats.openWorkOrders,
                  icon: 'clipboard',
                  route: 'workorders',
                },
                {
                  label: 'درخواست تعمیر جدید',
                  value: stats.newRepairRequests,
                  icon: 'filePlus',
                  route: 'repair',
                  alert: stats.newRepairRequests > 0,
                },
                {
                  label: 'سرویس سررسید گذشته',
                  value: stats.overduePmPlans,
                  icon: 'calendarCheck',
                  route: 'pm',
                  alert: stats.overduePmPlans > 0,
                },
                {
                  label: 'تجهیز ثبت‌شده',
                  value: stats.equipmentTotal,
                  icon: 'monitor',
                  route: 'list',
                },
                {
                  label: 'پیدا‌نشده و UTL',
                  value: stats.missingSearching + stats.utlEquipment,
                  icon: 'alert',
                  route: 'missing',
                  alert: stats.missingSearching + stats.utlEquipment > 0,
                },
                {
                  label: 'کالیبراسیون در ۳۰ روز آینده',
                  value: stats.calibrationsDueSoon,
                  icon: 'calendar',
                  route: 'reports',
                },
              ]
            : [];

  // ---- ردیف‌های مشترک ----
  function workOrderRow(order: WorkOrder, showAssignee = false) {
    const statusColor = WORK_ORDER_STATUS_COLORS[order.status] ?? '#6b7280';
    const priorityColor = PRIORITY_COLORS[order.priority] ?? '#6b7280';
    return (
      <button
        key={order.id}
        type="button"
        className="task-row"
        onClick={() => onOpenWorkOrder(order.id)}
      >
        <span className="task-main">
          <span className="task-title">
            {order.equipmentName} — {order.woNo}
          </span>
          <span className="task-meta">
            {showAssignee
              ? order.assignedToName
                ? `تکنسین: ${order.assignedToName} • `
                : 'بدون تکنسین • '
              : ''}
            گشایش: {showJalaliDate(order.openedAt.slice(0, 10))} ({ageLabel(order.openedAt)})
          </span>
        </span>
        <span
          className="pill"
          style={{ backgroundColor: `${priorityColor}1a`, color: priorityColor }}
        >
          اولویت {WORK_ORDER_PRIORITY_LABELS[order.priority] ?? order.priority}
        </span>
        <span
          className="pill"
          style={{ backgroundColor: `${statusColor}1a`, color: statusColor }}
        >
          {WORK_ORDER_STATUS_LABELS[order.status] ?? order.status}
        </span>
      </button>
    );
  }

  function requestRow(request: RepairRequest, showRequester = false) {
    const severityColor = SEVERITY_COLORS[request.severity] ?? '#6b7280';
    return (
      <button
        key={request.id}
        type="button"
        className="task-row"
        onClick={() => onNavigate('repair')}
      >
        <span className="task-main">
          <span className="task-title">
            {request.equipmentName} — {request.requestNo}
          </span>
          <span className="task-meta">
            {showRequester ? `درخواست‌کننده: ${request.requesterName} • ` : ''}
            {request.description}
          </span>
          <span className="task-meta">
            ثبت: {showJalaliDate(request.createdAt.slice(0, 10))} ({ageLabel(request.createdAt)})
          </span>
        </span>
        <span
          className="pill"
          style={{ backgroundColor: `${severityColor}1a`, color: severityColor }}
        >
          {SEVERITY_LABELS[request.severity] ?? request.severity}
        </span>
        <span className="pill" style={{ backgroundColor: '#206bc41a', color: '#206bc4' }}>
          {REQUEST_STATUS_LABELS[request.status] ?? request.status}
        </span>
      </button>
    );
  }

  function pmRow(plan: PmPlanItem) {
    const overdueDays = plan.nextDueDate ? daysAgo(plan.nextDueDate) : 0;
    return (
      <button
        key={plan.id}
        type="button"
        className="task-row"
        onClick={() => onNavigate('calendar')}
      >
        <span className="task-main">
          <span className="task-title">
            {plan.equipmentName} — {plan.equipmentCode}
          </span>
          <span className="task-meta">
            سررسید: {plan.nextDueDate ? showJalaliDate(plan.nextDueDate) : '—'}
          </span>
        </span>
        <span
          className="pill"
          style={
            overdueDays > 0
              ? { backgroundColor: '#d639391a', color: '#d63939' }
              : { backgroundColor: '#f59f001a', color: '#b97a00' }
          }
        >
          {overdueDays > 0 ? `${toFaDigits(overdueDays)} روز معوق` : 'سررسید امروز'}
        </span>
      </button>
    );
  }

  function sectionHead(title: string, route: HomeRoute, linkLabel = 'مشاهده همه') {
    return (
      <div className="section-head">
        <h2>{title}</h2>
        <button type="button" className="link-btn" onClick={() => onNavigate(route)}>
          {linkLabel}
        </button>
      </div>
    );
  }

  const loadingHome =
    workOrders === null ||
    ((roleKind === 'supervisor' || roleKind === 'requester') &&
      repairRequests === null);

  // بخش اصلی هر نقش؛ بلافاصله زیر کارت‌های شمارشی می‌آید.
  const primarySection =
    roleKind === 'technician' ? (
      <section className="home-section" aria-label="کارهای امروز من">
        {sectionHead('کارهای امروز من', 'myworkorders')}
        <div className="week-strip" aria-label="هفته جاری">
          {weekStrip.map((d) => (
            <div key={d.key} className={`week-day${d.isToday ? ' today' : ''}`}>
              <span className="week-weekday">{d.weekday}</span>
              <span className="week-date">{d.day}</span>
            </div>
          ))}
        </div>
        {workOrders === null ? (
          <p className="empty-state">در حال دریافت دستور کارهای شما…</p>
        ) : myOpenOrders.length === 0 ? (
          <p className="empty-state">
            دستور کار بازی به شما ارجاع نشده است؛ روز آرامی دارید.
          </p>
        ) : (
          myOpenOrders.slice(0, 8).map((order) => workOrderRow(order))
        )}
      </section>
    ) : roleKind === 'supervisor' ? (
      <section className="home-section" aria-label="درخواست‌های در انتظار بررسی">
        {sectionHead('درخواست‌های در انتظار بررسی', 'repair', 'بررسی و تبدیل درخواست‌ها')}
        {repairRequests === null ? (
          <p className="empty-state">در حال دریافت درخواست‌ها…</p>
        ) : pendingRequests.length === 0 ? (
          <p className="empty-state">درخواست بررسی‌نشده‌ای نیست.</p>
        ) : (
          pendingRequests.slice(0, 6).map((r) => requestRow(r, true))
        )}
      </section>
    ) : roleKind === 'requester' ? (
      <section className="home-section" aria-label="در انتظار تأیید تحویل شما">
        {sectionHead('در انتظار تأیید تحویل شما', 'workorders')}
        {workOrders === null ? (
          <p className="empty-state">در حال دریافت دستور کارها…</p>
        ) : awaitingAcceptance.length === 0 ? (
          <p className="empty-state">
            کاری در انتظار تأیید تحویل شما نیست؛ وقتی تعمیر تمام شود همین‌جا می‌بینیدش.
          </p>
        ) : (
          awaitingAcceptance.map((order) => workOrderRow(order, true))
        )}
      </section>
    ) : (
      stats &&
      (stats.missingSearching > 0 ||
        stats.utlEquipment > 0 ||
        stats.pendingDisposals > 0) && (
        <section
          className="home-section missing-home-alert"
          aria-label="هشدار دستگاه‌های پیدا‌نشده و UTL"
          role="alert"
        >
          <div className="section-head">
            <h2>
              <Icon name="alert" className="coverage-badge-icon" /> هشدار
              دستگاه‌های پیدا‌نشده و UTL
            </h2>
            <button
              type="button"
              className="link-btn"
              onClick={() => onNavigate('missing')}
            >
              پیگیری در صفحه پیدا نشد و UTL
            </button>
          </div>
          <p>
            {toFaDigits(stats.missingSearching)} دستگاه در حال جستجو
            {stats.missingOverdueSearches > 0
              ? ` (${toFaDigits(stats.missingOverdueSearches)} جستجوی معوق)`
              : ''}
            ، {toFaDigits(stats.utlEquipment)} دستگاه UTL و{' '}
            {toFaDigits(stats.pendingDisposals)} درخواست اسقاط در انتظار تأیید
            است.
          </p>
        </section>
      )
    );

  // بخش‌های بعدی هر نقش؛ بعد از جست‌وجوی تجهیز می‌آیند.
  const secondarySections = (
    <>
      {roleKind === 'technician' && (
        <section className="home-section" aria-label="سرویس‌های سررسیدشده">
          {sectionHead('سرویس‌های دوره‌ای سررسیدشده و امروز', 'calendar', 'تقویم نت')}
          {pmPlans === null ? (
            <p className="empty-state">در حال دریافت برنامه‌های سرویس…</p>
          ) : overduePm.length + dueTodayPm.length === 0 ? (
            <p className="empty-state">سرویس معوق یا سررسید امروزی نیست.</p>
          ) : (
            [...overduePm, ...dueTodayPm].slice(0, 6).map(pmRow)
          )}
        </section>
      )}

      {roleKind === 'supervisor' && (
        <>
          <section className="home-section" aria-label="دستور کارهای نیازمند اقدام">
            {sectionHead('دستور کارهای نیازمند اقدام شما', 'workorders')}
            <p className="section-subtitle">
              بدون تکنسین، برگشت‌خورده برای اصلاح و در انتظار تصمیم
            </p>
            {workOrders === null ? (
              <p className="empty-state">در حال دریافت دستور کارها…</p>
            ) : actionOrders.length === 0 ? (
              <p className="empty-state">دستور کاری منتظر اقدام شما نیست.</p>
            ) : (
              actionOrders.slice(0, 6).map((order) => workOrderRow(order, true))
            )}
          </section>
          <section className="home-section" aria-label="سرویس‌های دوره‌ای معوق">
            {sectionHead('سرویس‌های دوره‌ای معوق', 'pm', 'برنامه‌های سرویس دوره‌ای')}
            {pmPlans === null ? (
              <p className="empty-state">در حال دریافت برنامه‌های سرویس…</p>
            ) : overduePm.length === 0 ? (
              <p className="empty-state">سرویس دوره‌ای معوقی نیست.</p>
            ) : (
              overduePm.slice(0, 6).map(pmRow)
            )}
          </section>
          {stats && alertCount > 0 && (
            <section
              className="home-section missing-home-alert"
              aria-label="هشدار دستگاه‌های پیدا‌نشده و UTL"
              role="alert"
            >
              <div className="section-head">
                <h2>
                  <Icon name="alert" className="coverage-badge-icon" /> هشدار
                  پیدا‌نشده، UTL و اسقاط
                </h2>
                <button
                  type="button"
                  className="link-btn"
                  onClick={() => onNavigate('missing')}
                >
                  پیگیری
                </button>
              </div>
              <p>
                {toFaDigits(stats.missingSearching)} دستگاه در حال جستجو،{' '}
                {toFaDigits(stats.utlEquipment)} دستگاه UTL و{' '}
                {toFaDigits(stats.pendingDisposals)} درخواست اسقاط در انتظار
                تأیید شماست.
              </p>
            </section>
          )}
        </>
      )}

      {roleKind === 'requester' && (
        <>
          <section className="home-section" aria-label="درخواست‌های من">
            {sectionHead('درخواست‌های من', 'repair', 'ثبت و پیگیری درخواست')}
            {repairRequests === null ? (
              <p className="empty-state">در حال دریافت درخواست‌های شما…</p>
            ) : myRequests.length === 0 ? (
              <p className="empty-state">
                هنوز درخواستی ثبت نکرده‌اید؛ از «ثبت درخواست» شروع کنید.
              </p>
            ) : (
              myRequests.slice(0, 6).map((r) => requestRow(r))
            )}
          </section>
          <section className="home-section" aria-label="دستور کارهای درخواست‌های من">
            {sectionHead('دستور کارهای باز درخواست‌های من', 'workorders')}
            {workOrders === null ? (
              <p className="empty-state">در حال دریافت دستور کارها…</p>
            ) : myOpenRequesterOrders.length === 0 ? (
              <p className="empty-state">دستور کار بازی برای درخواست‌های شما نیست.</p>
            ) : (
              myOpenRequesterOrders.slice(0, 6).map((order) => workOrderRow(order, true))
            )}
          </section>
        </>
      )}

      {roleKind === 'manager' && (
        <>
          {report && (
            <section className="home-section" aria-label="نمودارهای مدیریتی">
              <h2 className="charts-title">نمودارهای مدیریتی</h2>
              <div className="charts-grid">
                <div
                  className="detail-section chart-card chart-card-clickable"
                  role="button"
                  tabIndex={0}
                  aria-label="مشاهده جزئیات تجهیزات بر اساس وضعیت"
                  onClick={() => setChartModal('equipment')}
                  onKeyDown={(e) => handleChartCardKey(e, 'equipment')}
                >
                  <h3>تجهیزات بر اساس وضعیت</h3>
                  <DonutChart data={equipmentSlices} centerLabel="تجهیز" />
                </div>
                <div
                  className="detail-section chart-card chart-card-clickable"
                  role="button"
                  tabIndex={0}
                  aria-label="مشاهده جزئیات دستور کارهای باز بر اساس وضعیت"
                  onClick={() => setChartModal('workorders')}
                  onKeyDown={(e) => handleChartCardKey(e, 'workorders')}
                >
                  <h3>دستور کارهای باز بر اساس وضعیت</h3>
                  <BarChart data={workOrderSlices} />
                </div>
                <div
                  className="detail-section chart-card chart-card-clickable"
                  role="button"
                  tabIndex={0}
                  aria-label="مشاهده جزئیات انطباق سرویس دوره‌ای"
                  onClick={() => setChartModal('pm')}
                  onKeyDown={(e) => handleChartCardKey(e, 'pm')}
                >
                  <h3>انطباق سرویس دوره‌ای</h3>
                  <RingGauge
                    percent={pmCompliance}
                    centerTop={`${toFaDigits(pmCompliance)}٪`}
                    centerBottom="به‌موقع"
                  />
                  <p className="chart-note">
                    {toFaDigits(report.pmTotal - report.pmOverdue)} از{' '}
                    {toFaDigits(report.pmTotal)} برنامه به‌موقع •{' '}
                    {toFaDigits(report.pmDueIn30Days)} سررسید در ۳۰ روز آینده
                  </p>
                </div>
                <div
                  className="detail-section chart-card chart-card-clickable"
                  role="button"
                  tabIndex={0}
                  aria-label="مشاهده جزئیات نتایج کالیبراسیون"
                  onClick={() => setChartModal('calibration')}
                  onKeyDown={(e) => handleChartCardKey(e, 'calibration')}
                >
                  <h3>نتایج کالیبراسیون</h3>
                  <BarChart data={calibrationSlices} />
                </div>
              </div>
            </section>
          )}

          <ManagerDashboard
            onOpenEquipment={onOpenEquipment}
            onOpenWorkOrder={onOpenWorkOrder}
          />

          <section className="home-section" aria-label="آخرین دستور کارهای باز">
            {sectionHead('آخرین دستور کارهای باز', 'workorders')}
            {workOrders === null ? (
              <p className="empty-state">در حال دریافت دستور کارها…</p>
            ) : recentOpenOrders.length === 0 ? (
              <p className="empty-state">دستور کار بازی نیست.</p>
            ) : (
              recentOpenOrders.map((order) => workOrderRow(order, true))
            )}
          </section>
        </>
      )}
    </>
  );

  return (
    <div>
      <section className="role-hero">
        <div className="role-hero-main">
          <h1>سلام {currentUser.fullName}</h1>
          <p>{ROLE_FOCUS[roleKind]}</p>
          <p className="hero-date">امروز {today}</p>
        </div>
        <div className="role-hero-side">
          {currentUser.roleName && <span className="role-pill">{currentUser.roleName}</span>}
          {isAdmin && (
            <span className="role-quick-links">
              <button type="button" className="link-btn" onClick={() => onNavigate('users')}>
                کاربران
              </button>
              <button type="button" className="link-btn" onClick={() => onNavigate('pilot')}>
                آماده‌سازی پایلوت
              </button>
              <button
                type="button"
                className="link-btn"
                onClick={() => onNavigate('reminders')}
              >
                یادآوری سررسید
              </button>
            </span>
          )}
        </div>
      </section>

      {dataError && (
        <div className="error-box" role="alert">
          <p>بخشی از داده‌های خانه دریافت نشد؛ اتصال به سرور را بررسی کنید.</p>
          <button className="btn" onClick={() => setReloadKey((k) => k + 1)}>
            تلاش دوباره
          </button>
        </div>
      )}

      {kpis.length > 0 && (
        <section className="shortcuts role-kpis" aria-label="خلاصه نقش شما">
          {kpis.map((card) => (
            <button
              key={card.label}
              type="button"
              className={`shortcut-card${card.alert ? ' shortcut-alert' : ''}`}
              onClick={() => onNavigate(card.route)}
            >
              <Icon name={card.icon} className="shortcut-icon" />
              <span className="shortcut-text">
                <span className="shortcut-value">
                  {typeof card.value === 'number'
                    ? toFaDigits(card.value)
                    : card.value}
                </span>
                <span className="shortcut-label">{card.label}</span>
                {card.hint && <span className="shortcut-hint">{card.hint}</span>}
              </span>
            </button>
          ))}
        </section>
      )}
      {kpis.length === 0 && loadingHome && (
        <p className="loading">در حال دریافت خلاصه وضعیت…</p>
      )}

      {primarySection}

      <section className="home-section home-search" aria-label="جست‌وجوی تجهیز">
        <div className="section-head">
          <h2>جست‌وجوی تجهیز</h2>
          <button type="button" className="link-btn" onClick={() => onNavigate('list')}>
            همه تجهیزات
          </button>
        </div>
        <form className="search-form" onSubmit={handleSubmit} role="search">
          <input
            className="search-input"
            type="search"
            value={query}
            onChange={(e) => handleChange(e.target.value)}
            placeholder="کد، نام یا شماره سریال تجهیز را جست‌وجو کنید…"
            aria-label="جست‌وجوی تجهیز"
          />
          <button className="btn" type="submit" disabled={loading}>
            جست‌وجو
          </button>
        </form>
        <p className="sample-hint">
          تجهیزات نمونه:{' '}
          {SAMPLE_DEVICES.map((name, index) => (
            <span key={name}>
              {index > 0 && '، '}
              <button
                type="button"
                onClick={() => {
                  setQuery(name);
                  void runSearch(name);
                }}
              >
                {name}
              </button>
            </span>
          ))}
        </p>
        {loading && <p className="loading">در حال جست‌وجو…</p>}
        {error && (
          <div className="error-box">
            <p>{error}</p>
            <button className="btn" onClick={() => void runSearch(query)}>
              تلاش دوباره
            </button>
          </div>
        )}
        {searched && !loading && !error && results && results.length === 0 && (
          <p className="empty-state">تجهیزی با این مشخصات پیدا نشد.</p>
        )}
        {results && results.length > 0 && (
          <>
            <p className="result-count">{toFaDigits(results.length)} تجهیز پیدا شد.</p>
            <div className="cards-grid">
              {results.map((equipment) => (
                <EquipmentCard
                  key={equipment.id}
                  equipment={equipment}
                  onOpen={onOpenEquipment}
                />
              ))}
            </div>
          </>
        )}
      </section>

      {secondarySections}

      {chartModal === 'equipment' && report && (
        <Modal title="تجهیزات بر اساس وضعیت" onClose={() => setChartModal(null)}>
          <DetailRows data={equipmentSlices} total={report.equipmentTotal} />
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
      {chartModal === 'workorders' && report && (
        <Modal title="دستور کارهای باز بر اساس وضعیت" onClose={() => setChartModal(null)}>
          <DetailRows data={workOrderSlices} total={workOrderTotal} />
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
      {chartModal === 'pm' && report && (
        <Modal title="انطباق سرویس دوره‌ای" onClose={() => setChartModal(null)}>
          <DetailRows
            data={[
              {
                label: 'به‌موقع',
                value: report.pmTotal - report.pmOverdue,
                color: '#2fb344',
              },
              { label: 'سررسید گذشته', value: report.pmOverdue, color: '#d63939' },
            ]}
            total={report.pmTotal}
          />
          <p className="modal-note">
            سررسید در ۳۰ روز آینده: {toFaDigits(report.pmDueIn30Days)} سرویس · انطباق:{' '}
            {toFaDigits(pmCompliance)}٪
          </p>
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
      {chartModal === 'calibration' && report && (
        <Modal title="نتایج کالیبراسیون" onClose={() => setChartModal(null)}>
          <DetailRows data={calibrationSlices} total={calibrationTotal} />
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
    </div>
  );
}
