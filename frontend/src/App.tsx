import { useEffect, useState } from 'react';
import HomePage from './pages/HomePage.tsx';
import EquipmentListPage from './pages/EquipmentListPage.tsx';
import EquipmentDetailPage from './pages/EquipmentDetailPage.tsx';
import PmPlanListPage from './pages/PmPlanListPage.tsx';
import RepairRequestPage from './pages/RepairRequestPage.tsx';
import WorkOrderListPage from './pages/WorkOrderListPage.tsx';
import FailureCatalogPage from './pages/FailureCatalogPage.tsx';
import LoginPage from './pages/LoginPage.tsx';
import UsersPage from './pages/UsersPage.tsx';
import ChangePasswordPage from './pages/ChangePasswordPage.tsx';
import PmCalendarPage from './pages/PmCalendarPage.tsx';
import ReportsPage from './pages/ReportsPage.tsx';
import { clearStoredToken } from './api.ts';
import type { AuthUser } from './types.ts';

// مسیریابی ساده بدون کتابخانه: صفحه جاری در state نگه داشته می‌شود.
type Route =
  | { name: 'home' }
  | { name: 'list' }
  | { name: 'detail'; equipmentId: number }
  | { name: 'pm' }
  | { name: 'repair' }
  | { name: 'workorders' }
  | { name: 'catalog' }
  | { name: 'users' }
  | { name: 'calendar' }
  | { name: 'reports' }
  | { name: 'password' };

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

  useEffect(() => {
    if (user) sessionStorage.setItem(SESSION_KEY, JSON.stringify(user));
    else sessionStorage.removeItem(SESSION_KEY);
  }, [user]);

  function openEquipment(id: number) {
    setRoute({ name: 'detail', equipmentId: id });
  }

  function handleLogin(loggedIn: AuthUser) {
    setUser(loggedIn);
    setRoute({ name: 'home' });
  }

  function handleLogout() {
    clearStoredToken();
    setUser(null);
    setRoute({ name: 'home' });
  }

  // بدون ورود، فقط صفحه ورود دیده می‌شود.
  if (!user) {
    return <LoginPage onLogin={handleLogin} />;
  }

  const navItems: { route: Route['name']; label: string }[] = [
    { route: 'home', label: 'خانه' },
    { route: 'list', label: 'تجهیزات' },
    { route: 'pm', label: 'سرویس دوره‌ای' },
    { route: 'calendar', label: 'تقویم نت' },
    { route: 'repair', label: 'درخواست تعمیر' },
    { route: 'workorders', label: 'دستور کار' },
    { route: 'catalog', label: 'کاتالوگ خرابی' },
    { route: 'reports', label: 'گزارش‌ها' },
    { route: 'users', label: 'کاربران' },
  ];

  const isActive = (name: Route['name']) =>
    route.name === name || (name === 'list' && route.name === 'detail');

  return (
    <div>
      <header className="app-header">
        <div className="app-header-inner">
          <span className="app-logo">
            <span className="logo-mark">◆</span> نگهدار سلامت
          </span>
          <nav className="app-nav" aria-label="منوی اصلی">
            {navItems.map((item) => (
              <button
                key={item.route}
                type="button"
                className={isActive(item.route) ? 'active' : ''}
                onClick={() => setRoute({ name: item.route } as Route)}
              >
                {item.label}
              </button>
            ))}
          </nav>
          <div className="header-user">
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

      <main className="container">
        {route.name === 'home' && <HomePage onOpenEquipment={openEquipment} />}
        {route.name === 'list' && <EquipmentListPage onOpenEquipment={openEquipment} />}
        {route.name === 'detail' && (
          <EquipmentDetailPage
            equipmentId={route.equipmentId}
            onBack={() => setRoute({ name: 'list' })}
          />
        )}
        {route.name === 'pm' && <PmPlanListPage onOpenEquipment={openEquipment} />}
        {route.name === 'calendar' && <PmCalendarPage onOpenEquipment={openEquipment} />}
        {route.name === 'reports' && <ReportsPage />}
        {route.name === 'password' && (
          <ChangePasswordPage
            onDone={() => setRoute({ name: 'home' })}
            onCancel={() => setRoute({ name: 'home' })}
          />
        )}
        {route.name === 'repair' && (
          <RepairRequestPage currentUserId={user.id} currentUserName={user.fullName} />
        )}
        {route.name === 'workorders' && <WorkOrderListPage />}
        {route.name === 'catalog' && <FailureCatalogPage />}
        {route.name === 'users' && <UsersPage />}
      </main>
    </div>
  );
}
