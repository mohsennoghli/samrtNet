import { useEffect, useState } from 'react';
import HomePage from '@/features/home/pages/HomePage.tsx';
import AboutPage from '@/features/support/pages/AboutPage.tsx';
import EquipmentListPage from '@/features/equipment/pages/EquipmentListPage.tsx';
import EquipmentDetailPage from '@/features/equipment/pages/EquipmentDetailPage.tsx';
import PmPlanListPage from '@/features/pm/pages/PmPlanListPage.tsx';
import PmChecklistPage from '@/features/pm/pages/PmChecklistPage.tsx';
import RiskAemPage from '@/features/risk/pages/RiskAemPage.tsx';
import RecallPage from '@/features/recall/pages/RecallPage.tsx';
import ContractPage from '@/features/contracts/pages/ContractPage.tsx';
import LoanerPage from '@/features/loaner/pages/LoanerPage.tsx';
import MissingPage from '@/features/missing/pages/MissingPage.tsx';
import SameModelPage from '@/features/same-model/pages/SameModelPage.tsx';
import InventoryPage from '@/features/inventory/pages/InventoryPage.tsx';
import LifecyclePage from '@/features/lifecycle/pages/LifecyclePage.tsx';
import type { SameModelGroupKey } from '@/features/same-model/types.ts';
import RepairRequestPage from '@/features/work-orders/pages/RepairRequestPage.tsx';
import WorkOrderDetailPage from '@/features/work-orders/pages/WorkOrderDetailPage.tsx';
import WorkOrderListPage from '@/features/work-orders/pages/WorkOrderListPage.tsx';
import MyWorkOrdersPage from '@/features/work-orders/pages/MyWorkOrdersPage.tsx';
import SyncStatusBar from '@/shared/components/SyncStatusBar.tsx';
import NotificationBell from '@/shared/components/NotificationBell.tsx';
import FailureCatalogPage from '@/features/work-orders/pages/FailureCatalogPage.tsx';
import LoginPage from '@/features/auth/pages/LoginPage.tsx';
import UsersPage from '@/features/admin/pages/UsersPage.tsx';
import PilotPage from '@/features/admin/pages/PilotPage.tsx';
import HelpPage from '@/features/support/pages/HelpPage.tsx';
import ChangePasswordPage from '@/features/auth/pages/ChangePasswordPage.tsx';
import PmCalendarPage from '@/features/pm/pages/PmCalendarPage.tsx';
import ReportsPage from '@/features/reports/pages/ReportsPage.tsx';
import BugReportPage from '@/features/support/pages/BugReportPage.tsx';
import ContactPage from '@/features/support/pages/ContactPage.tsx';
import PredictionPage from '@/features/prediction/pages/PredictionPage.tsx';
import AssistantPage from '@/features/assistant/pages/AssistantPage.tsx';
import ReminderPage from '@/features/admin/pages/ReminderPage.tsx';
import ScanPage from '@/features/equipment/pages/ScanPage.tsx';
import FieldPage from '@/features/field/pages/FieldPage.tsx';
import Icon, { type IconName } from '@/shared/components/icons.tsx';
import AssistantChat from '@/features/assistant/components/AssistantChat.tsx';
import MobileBottomNav from '@/shared/components/MobileBottomNav.tsx';
import useTableCardLabels from '@/shared/hooks/useTableCardLabels.ts';
import GlobalSearch from '@/features/search/components/GlobalSearch.tsx';
import type { SearchHit } from '@/features/search/types.ts';
import { logout } from '@/features/auth/api.ts';
import { getEquipmentByCode } from '@/features/equipment/api.ts';
import { clearStoredToken } from '@/shared/api/client.ts';
import { normalizeCodeInput } from '@/shared/lib/qr.ts';
import type { AuthUser } from '@/features/admin/types.ts';

// مسیریابی ساده بدون کتابخانه: صفحه جاری در state نگه داشته می‌شود.
type Route =
  | { name: 'home' }
  | { name: 'assistant' }
  | { name: 'list' }
  | { name: 'scan' }
  | { name: 'detail'; equipmentId: number }
  | { name: 'pm' }
  | { name: 'pmchecklist' }
  | { name: 'risk' }
  | { name: 'recalls'; recallId?: number }
  | { name: 'contracts'; contractId?: number }
  | { name: 'loaners'; assignmentId?: number }
  | { name: 'missing'; caseId?: number }
  | { name: 'samemodel'; group?: SameModelGroupKey }
  | { name: 'inventory'; partId?: number }
  | { name: 'lifecycle' }
  | { name: 'repair'; requestId?: number }
  | { name: 'workorders' }
  | { name: 'myworkorders' }
  | { name: 'workorder'; workOrderId: number }
  | { name: 'catalog' }
  | { name: 'users' }
  | { name: 'pilot' }
  | { name: 'help' }
  | { name: 'calendar' }
  | { name: 'reminders' }
  | { name: 'reports' }
  | { name: 'prediction' }
  | { name: 'password' }
  | { name: 'bugreports' }
  | { name: 'contact' }
  | { name: 'about' }
  | { name: 'field' };

// منوی درختی: گروه‌های بازشونده با آیکن مرتبط برای هر مورد.
type MenuLeaf = { route: Route['name']; label: string; icon: IconName };
type MenuEntry =
  | { kind: 'leaf'; route: Route['name']; label: string; icon: IconName }
  | {
      kind: 'group';
      key: string;
      label: string;
      icon: IconName;
      children: MenuLeaf[];
    };

const MENU: MenuEntry[] = [
  { kind: 'leaf', route: 'home', label: 'خانه', icon: 'home' },
  { kind: 'leaf', route: 'assistant', label: 'دستیار چتی', icon: 'chat' },
  { kind: 'leaf', route: 'list', label: 'تجهیزات', icon: 'monitor' },
  { kind: 'leaf', route: 'scan', label: 'اسکن QR دستگاه', icon: 'qr' },
  { kind: 'leaf', route: 'inventory', label: 'انبار قطعات', icon: 'box' },
  { kind: 'leaf', route: 'field', label: 'حالت میدانی (بیمارستان صحرایی)', icon: 'swap' },
  {
    kind: 'group',
    key: 'planned',
    label: 'نت برنامه‌ای',
    icon: 'calendar',
    children: [
      { route: 'pm', label: 'سرویس دوره‌ای', icon: 'calendarCheck' },
      { route: 'pmchecklist', label: 'چک‌لیست PM تصویری', icon: 'clipboard' },
      { route: 'risk', label: 'کلاس خطر و AEM', icon: 'shield' },
      { route: 'recalls', label: 'فراخوان دستگاه و قطعه', icon: 'alert' },
      { route: 'contracts', label: 'قرارداد سرویس و گارانتی', icon: 'shield' },
      { route: 'loaners', label: 'دستگاه جایگزین و جابه‌جایی', icon: 'swap' },
      { route: 'missing', label: 'دستگاه پیدا نشد و UTL', icon: 'alert' },
      { route: 'samemodel', label: 'اقدام گروهی هم‌مدل‌ها', icon: 'layers' },
      { route: 'lifecycle', label: 'تعمیر یا تعویض', icon: 'trend' },
      { route: 'calendar', label: 'تقویم نت', icon: 'calendar' },
      { route: 'reminders', label: 'یادآوری سررسید', icon: 'bell' },
    ],
  },
  {
    kind: 'group',
    key: 'unplanned',
    label: 'نت غیر برنامه‌ای',
    icon: 'wrench',
    children: [
      { route: 'repair', label: 'درخواست تعمیر', icon: 'filePlus' },
      { route: 'workorders', label: 'دستور کار', icon: 'clipboard' },
      { route: 'myworkorders', label: 'کارهای من (موبایل)', icon: 'clipboard' },
    ],
  },
  {
    kind: 'group',
    key: 'master',
    label: 'اطلاعات پایه',
    icon: 'layers',
    children: [{ route: 'catalog', label: 'کاتالوگ خرابی', icon: 'list' }],
  },
  { kind: 'leaf', route: 'reports', label: 'بسته اسناد اعتباربخشی', icon: 'chart' },
  { kind: 'leaf', route: 'prediction', label: 'پیش‌بینی خرابی', icon: 'trend' },
  {
    kind: 'group',
    key: 'admin',
    label: 'مدیریت',
    icon: 'sliders',
    children: [
      { route: 'users', label: 'کاربران', icon: 'users' },
      { route: 'pilot', label: 'آماده‌سازی پایلوت', icon: 'shield' },
    ],
  },
  { kind: 'leaf', route: 'help', label: 'آموزش و راهنما', icon: 'info' },
  { kind: 'leaf', route: 'bugreports', label: 'اعلام اشکالات', icon: 'chat' },
  { kind: 'leaf', route: 'contact', label: 'ارتباط با ما', icon: 'phone' },
  { kind: 'leaf', route: 'about', label: 'درباره', icon: 'info' },
];

const SESSION_KEY = 'negahdar-user';

function loadStoredUser(): AuthUser | null {
  try {
    const raw = sessionStorage.getItem(SESSION_KEY);
    return raw ? (JSON.parse(raw) as AuthUser) : null;
  } catch {
    return null;
  }
}

export default function App() {
  const [route, setRoute] = useState<Route>({ name: 'home' });
  const [user, setUser] = useState<AuthUser | null>(() => loadStoredUser());
  const [openGroups, setOpenGroups] = useState<Record<string, boolean>>({
    planned: true,
    unplanned: true,
    master: true,
    admin: true,
  });
  const [sidebarOpen, setSidebarOpen] = useState(false);
  // کد دستگاه از لینک QR برچسب (?equipment=کد): اگر کاربر وارد نشده باشد
  // بعد از ورود پرونده همان دستگاه باز می‌شود.
  const [pendingEquipmentCode, setPendingEquipmentCode] = useState<string | null>(
    () => {
      const code = new URLSearchParams(window.location.search).get('equipment');
      return code ? normalizeCodeInput(code) || null : null;
    },
  );
  const [qrLinkError, setQrLinkError] = useState<string | null>(null);
  // حالت میدانی آفلاین بدون ورود و بدون شبکه (بیمارستان صحرایی روی تبلت/پی‌سی).
  const [offlineField, setOfflineField] = useState(false);

  // برچسب ستون جدول‌ها برای کارت‌شدن در موبایل (ظاهر ۵).
  useTableCardLabels();

  useEffect(() => {
    if (!user || !pendingEquipmentCode) return;
    const code = pendingEquipmentCode;
    setPendingEquipmentCode(null);
    // پارامتر کد از نشانی پاک شود تا با رفرش دوباره باز نشود.
    const url = new URL(window.location.href);
    url.searchParams.delete('equipment');
    window.history.replaceState(null, '', url.toString());
    getEquipmentByCode(code)
      .then((equipment) => setRoute({ name: 'detail', equipmentId: equipment.id }))
      .catch((err: unknown) =>
        setQrLinkError(
          err instanceof Error
            ? err.message
            : `دستگاهی با کد «${code}» پیدا نشد؛ کد روی برچسب را بررسی کنید.`,
        ),
      );
  }, [user, pendingEquipmentCode]);

  useEffect(() => {
    if (user) sessionStorage.setItem(SESSION_KEY, JSON.stringify(user));
    else sessionStorage.removeItem(SESSION_KEY);
  }, [user]);

  // وقتی به صفحه‌ای از یک گروه بسته می‌رویم، گروهش خودبه‌خود باز شود.
  useEffect(() => {
    const entry = MENU.find(
      (e) =>
        e.kind === 'group' &&
        e.children.some((c) => c.route === route.name),
    );
    if (entry && entry.kind === 'group' && !openGroups[entry.key]) {
      setOpenGroups((prev) => ({ ...prev, [entry.key]: true }));
    }
  }, [route.name]); // eslint-disable-line react-hooks/exhaustive-deps

  function openEquipment(id: number) {
    setRoute({ name: 'detail', equipmentId: id });
  }

  // انتخاب نتیجه جست‌وجوی سراسری: مستقیم به پرونده/جزئیات همان مورد.
  function openSearchHit(hit: SearchHit) {
    setSidebarOpen(false);
    if (hit.type === 'EQUIPMENT') openEquipment(hit.id);
    else if (hit.type === 'WORK_ORDER')
      setRoute({ name: 'workorder', workOrderId: hit.id });
    else if (hit.type === 'REPAIR_REQUEST')
      setRoute({ name: 'repair', requestId: hit.id });
    else setRoute({ name: 'inventory', partId: hit.id });
  }

  function handleLogin(loggedIn: AuthUser) {
    setUser(loggedIn);
    setRoute({ name: 'home' });
  }

  function handleLogout() {
    void logout();
    clearStoredToken();
    setUser(null);
    setRoute({ name: 'home' });
  }

  function go(name: Route['name']) {
    setRoute({ name } as Route);
    setSidebarOpen(false);
    // در موبایل صفحه تازه از بالا شروع شود، نه از جای اسکرول صفحه قبلی.
    if (window.innerWidth <= 820) window.scrollTo({ top: 0 });
  }

  // بدون ورود، صفحه ورود دیده می‌شود؛ حالت میدانی آفلاین بدون ورود و
  // بدون شبکه هم از همان صفحه باز می‌شود تا در بیمارستان صحرایی کار کند.
  if (!user) {
    if (offlineField) {
      return (
        <div className="app-shell">
          <main className="app-main">
            <FieldPage offlineOnly onExitOffline={() => setOfflineField(false)} />
          </main>
        </div>
      );
    }
    return <LoginPage onLogin={handleLogin} onOpenFieldOffline={() => setOfflineField(true)} />;
  }

  // رمز موقت (کاربر تازه یا بازنشانی مدیر): اول رمز باید عوض شود؛
  // بک‌اند هم تا آن موقع بقیه مسیرها را می‌بندد. بعد از تغییر، نشست
  // باطل است و کاربر با رمز تازه وارد می‌شود.
  if (user.mustChangePassword) {
    return (
      <div className="app-shell">
        <main className="app-main">
          <ChangePasswordPage
            forced
            onDone={handleLogout}
            onCancel={handleLogout}
          />
        </main>
      </div>
    );
  }

  const isActive = (name: Route['name']) =>
    route.name === name || (name === 'list' && route.name === 'detail');

  // ناوبری دکمه‌های «مشاهده» در چت دستیار (شناور و صفحه اختصاصی).
  const assistantNavigation = {
    onOpenWorkOrder: (id: number) =>
      setRoute({ name: 'workorder', workOrderId: id }),
    onOpenWorkOrders: () => setRoute({ name: 'workorders' }),
    onOpenRepairRequests: () => setRoute({ name: 'repair' }),
    onOpenEquipment: openEquipment,
    onOpenEquipmentList: () => setRoute({ name: 'list' }),
    onOpenReports: () => setRoute({ name: 'reports' }),
    onOpenPrediction: () => setRoute({ name: 'prediction' }),
    onOpenUsers: () => setRoute({ name: 'users' }),
  };

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-header-inner">
          <button
            type="button"
            className="sidebar-toggle"
            onClick={() => setSidebarOpen((v) => !v)}
            aria-label="باز و بسته کردن منو"
          >
            <Icon name="menu" />
          </button>
          <span className="app-logo">
            <span className="logo-mark">◆</span> نگهدار سلامت
          </span>
          <GlobalSearch onSelect={openSearchHit} />
          <div className="header-user">
            <NotificationBell
              onOpenWorkOrder={(id) =>
                setRoute({ name: 'workorder', workOrderId: id })
              }
              onOpenRecall={(id) =>
                setRoute({ name: 'recalls', recallId: id })
              }
              onOpenContract={(id) =>
                setRoute({ name: 'contracts', contractId: id })
              }
              onOpenLoaner={(id) =>
                setRoute({ name: 'loaners', assignmentId: id })
              }
              onOpenMissing={(id) =>
                setRoute({ name: 'missing', caseId: id })
              }
              onOpenSameModel={() => setRoute({ name: 'samemodel' })}
              onOpenInventory={(id) =>
                setRoute({ name: 'inventory', partId: id })
              }
              onOpenEquipment={openEquipment}
            />
            <span className="header-user-name">
              {user.fullName}
              {user.roleName ? ` — ${user.roleName}` : ''}
            </span>
            <button
              type="button"
              className="logout-btn"
              onClick={() => setRoute({ name: 'password' })}
            >
              تغییر رمز
            </button>
            <button type="button" className="logout-btn" onClick={handleLogout}>
              خروج
            </button>
          </div>
        </div>
      </header>

      <SyncStatusBar />
      <div className="app-body">
        {sidebarOpen && (
          <div
            className="sidebar-backdrop"
            onClick={() => setSidebarOpen(false)}
          />
        )}
        <aside className={`app-sidebar${sidebarOpen ? ' open' : ''}`}>
          {/* در موبایل نام کاربر و خروج از هدر به بالای کشوی «بیشتر» می‌آیند
              تا هدر جا برای جست‌وجو داشته باشد؛ در دسکتاپ پنهان است. */}
          <div className="sidebar-mobile-head">
            <div className="sidebar-mobile-user">
              <span className="sidebar-mobile-name">
                {user.fullName}
                {user.roleName ? ` — ${user.roleName}` : ''}
              </span>
              <button
                type="button"
                className="sidebar-mobile-close"
                aria-label="بستن منو"
                onClick={() => setSidebarOpen(false)}
              >
                <Icon name="x" />
              </button>
            </div>
            <div className="sidebar-mobile-actions">
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => go('password')}
              >
                تغییر رمز
              </button>
              <button
                type="button"
                className="btn btn-outline"
                onClick={handleLogout}
              >
                خروج
              </button>
            </div>
          </div>
          <nav className="side-nav" aria-label="منوی اصلی">
            {MENU.map((entry) => {
              if (entry.kind === 'leaf') {
                return (
                  <button
                    key={entry.route}
                    type="button"
                    className={`side-nav-item${isActive(entry.route) ? ' active' : ''}`}
                    onClick={() => go(entry.route)}
                  >
                    <Icon name={entry.icon} className="nav-icon" />
                    <span>{entry.label}</span>
                  </button>
                );
              }
              const open = !!openGroups[entry.key];
              const groupActive = entry.children.some((c) =>
                isActive(c.route),
              );
              return (
                <div key={entry.key} className="side-nav-group">
                  <button
                    type="button"
                    className={`side-nav-item side-nav-group-head${groupActive ? ' group-active' : ''}`}
                    onClick={() =>
                      setOpenGroups((prev) => ({
                        ...prev,
                        [entry.key]: !prev[entry.key],
                      }))
                    }
                    aria-expanded={open}
                  >
                    <Icon name={entry.icon} className="nav-icon" />
                    <span>{entry.label}</span>
                    <Icon
                      name="chevron"
                      className={`side-nav-chevron${open ? ' open' : ''}`}
                    />
                  </button>
                  {open && (
                    <div className="side-nav-children">
                      {entry.children.map((child) => (
                        <button
                          key={child.route}
                          type="button"
                          className={`side-nav-item${isActive(child.route) ? ' active' : ''}`}
                          onClick={() => go(child.route)}
                        >
                          <Icon name={child.icon} className="nav-icon" />
                          <span>{child.label}</span>
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              );
            })}
          </nav>
        </aside>

        <main className="container app-main">
          {qrLinkError && (
            <div className="error-box" role="alert">
              <p>{qrLinkError}</p>
              <button className="btn" onClick={() => setQrLinkError(null)}>
                بستن
              </button>
            </div>
          )}
          {route.name === 'home' && (
            <HomePage
              onOpenEquipment={openEquipment}
              onNavigate={go}
              currentUser={user}
              onOpenWorkOrder={(id) =>
                setRoute({ name: 'workorder', workOrderId: id })
              }
            />
          )}
          {route.name === 'assistant' && (
            <AssistantPage navigation={assistantNavigation} />
          )}
          {route.name === 'list' && (
            <EquipmentListPage
              onOpenEquipment={openEquipment}
              onOpenScanner={() => setRoute({ name: 'scan' })}
            />
          )}
          {route.name === 'scan' && <ScanPage onOpenEquipment={openEquipment} />}
          {route.name === 'detail' && (
            <EquipmentDetailPage
              equipmentId={route.equipmentId}
              onBack={() => setRoute({ name: 'list' })}
              onOpenRecalls={() => setRoute({ name: 'recalls' })}
              onOpenContracts={() => setRoute({ name: 'contracts' })}
              onOpenLoaners={() => setRoute({ name: 'loaners' })}
              onOpenMissing={() => setRoute({ name: 'missing' })}
              onOpenSameModel={(group) =>
                setRoute({ name: 'samemodel', group })
              }
              onOpenInventory={(partId) =>
                setRoute({ name: 'inventory', partId })
              }
              canManageLifecycle={
                user.roleName === 'مدیر سیستم' ||
                user.roleName === 'سرپرست نت' ||
                user.roleName === 'مدیر بیمارستان'
              }
              onOpenWorkOrder={(id) =>
                setRoute({ name: 'workorder', workOrderId: id })
              }
              onOpenEquipment={openEquipment}
              onNavigate={(name) => go(name as Route['name'])}
            />
          )}
          {route.name === 'pm' && <PmPlanListPage onOpenEquipment={openEquipment} />}
          {route.name === 'pmchecklist' && (
            <PmChecklistPage
              canManageTemplates={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              onOpenWorkOrder={(id) =>
                setRoute({ name: 'workorder', workOrderId: id })
              }
            />
          )}
          {route.name === 'risk' && (
            <RiskAemPage
              canEdit={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'recalls' && (
            <RecallPage
              canManage={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              currentUserId={user.id}
              focusRecallId={route.recallId ?? null}
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'contracts' && (
            <ContractPage
              canManage={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              focusContractId={route.contractId ?? null}
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'loaners' && (
            <LoanerPage
              canManage={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              canOperate={
                user.roleName === 'مدیر سیستم' ||
                user.roleName === 'سرپرست نت' ||
                user.roleName === 'تکنسین'
              }
              focusAssignmentId={route.assignmentId ?? null}
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'missing' && (
            <MissingPage
              canManage={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              canOperate={
                user.roleName === 'مدیر سیستم' ||
                user.roleName === 'سرپرست نت' ||
                user.roleName === 'تکنسین'
              }
              canReport={user.roleName !== 'مدیر بیمارستان'}
              currentUserId={user.id}
              focusCaseId={route.caseId ?? null}
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'samemodel' && (
            <SameModelPage
              canManage={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              focusGroup={route.group ?? null}
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'inventory' && (
            <InventoryPage
              canManage={
                user.roleName === 'مدیر سیستم' || user.roleName === 'سرپرست نت'
              }
              focusPartId={route.partId ?? null}
              onOpenEquipment={openEquipment}
              onOpenWorkOrder={(id) =>
                setRoute({ name: 'workorder', workOrderId: id })
              }
            />
          )}
          {route.name === 'lifecycle' && (
            <LifecyclePage
              canManage={
                user.roleName === 'مدیر سیستم' ||
                user.roleName === 'سرپرست نت' ||
                user.roleName === 'مدیر بیمارستان'
              }
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'calendar' && (
            <PmCalendarPage onOpenEquipment={openEquipment} />
          )}
          {route.name === 'reminders' && <ReminderPage />}
          {route.name === 'reports' && (
            <ReportsPage
              onNavigate={(name) => go(name as Route['name'])}
              onOpenEquipment={openEquipment}
            />
          )}
          {route.name === 'prediction' && (
            <PredictionPage
              canManage={
                user.roleName === 'مدیر سیستم' ||
                user.roleName === 'سرپرست نت' ||
                user.roleName === 'مدیر بیمارستان'
              }
              onOpenEquipment={openEquipment}
              onNavigate={(name) => go(name as Route['name'])}
            />
          )}
          {route.name === 'bugreports' && (
            <BugReportPage
              currentUserId={user.id}
              canReply={
                user.roleName === 'مدیر سیستم' ||
                user.roleName === 'سرپرست نت'
              }
            />
          )}
          {route.name === 'contact' && <ContactPage />}
          {route.name === 'about' && <AboutPage />}
          {route.name === 'field' && <FieldPage />}
          {route.name === 'password' && (
            <ChangePasswordPage
              onDone={() => setRoute({ name: 'home' })}
              onCancel={() => setRoute({ name: 'home' })}
            />
          )}
          {route.name === 'repair' && (
            <RepairRequestPage
              currentUserId={user.id}
              currentUserName={user.fullName}
              focusRequestId={route.requestId ?? null}
            />
          )}
          {route.name === 'myworkorders' && (
            <MyWorkOrdersPage
              currentUserId={user.id}
              onOpenWorkOrder={(id) => setRoute({ name: 'workorder', workOrderId: id })}
            />
          )}
          {route.name === 'workorders' && (
            <WorkOrderListPage
              onOpenWorkOrder={(id) => setRoute({ name: 'workorder', workOrderId: id })}
            />
          )}
          {route.name === 'workorder' && (
            <WorkOrderDetailPage
              workOrderId={route.workOrderId}
              currentUser={user}
              onBack={() => setRoute({ name: 'workorders' })}
              onOpenEquipment={openEquipment}
              onOpenWorkOrder={(id) =>
                setRoute({ name: 'workorder', workOrderId: id })
              }
            />
          )}
          {route.name === 'catalog' && <FailureCatalogPage />}
          {route.name === 'users' && <UsersPage />}
          {route.name === 'pilot' && (
            <PilotPage onNavigate={(name) => go(name as Route['name'])} />
          )}
          {route.name === 'help' && (
            <HelpPage
              currentRole={user.roleName}
              onNavigate={(name) => go(name as Route['name'])}
            />
          )}
        </main>
      </div>
      {/* منوی پایین موبایل: بخش‌های اصلی هر نقش + «بیشتر» (منوی کامل) */}
      <MobileBottomNav
        roleName={user.roleName}
        currentRoute={route.name}
        moreOpen={sidebarOpen}
        onNavigate={go}
        onMore={() => setSidebarOpen((v) => !v)}
      />
      {/* چت شناور در صفحه اختصاصی دستیار چتی تکراری است؛ آنجا نشان داده نمی‌شود. */}
      {route.name !== 'assistant' && (
        <AssistantChat navigation={assistantNavigation} />
      )}
    </div>
  );
}
