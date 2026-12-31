// منوی پایین صفحه در موبایل (ظاهر کاربرپسند ۵): بخش‌های اصلی هر نقش
// همیشه زیر انگشت‌اند و «بیشتر» همان منوی کامل کناری را باز می‌کند.
// در دسکتاپ با CSS پنهان است و ظاهر فعلی دست نمی‌خورد.
import Icon, { type IconName } from '@/shared/components/icons.tsx';

export type MobileNavRoute =
  | 'home'
  | 'myworkorders'
  | 'workorders'
  | 'scan'
  | 'repair'
  | 'list'
  | 'reports';

interface MobileNavItem {
  route: MobileNavRoute;
  label: string;
  icon: IconName;
}

// چهار بخش اصلی متناسب هر نقش؛ پنجمی همیشه «بیشتر» است.
function itemsForRole(roleName?: string): MobileNavItem[] {
  const home: MobileNavItem = { route: 'home', label: 'خانه', icon: 'home' };
  const scan: MobileNavItem = { route: 'scan', label: 'اسکن QR', icon: 'qr' };
  const repair: MobileNavItem = {
    route: 'repair',
    label: 'درخواست تعمیر',
    icon: 'filePlus',
  };
  const workOrders: MobileNavItem = {
    route: 'workorders',
    label: 'دستور کار',
    icon: 'clipboard',
  };

  if (roleName === 'تکنسین') {
    return [
      home,
      { route: 'myworkorders', label: 'کارهای من', icon: 'clipboard' },
      scan,
      repair,
    ];
  }
  if (roleName === 'درخواست‌کننده') {
    return [
      home,
      repair,
      scan,
      { route: 'list', label: 'تجهیزات', icon: 'monitor' },
    ];
  }
  if (roleName === 'مدیر بیمارستان') {
    return [
      home,
      workOrders,
      { route: 'list', label: 'تجهیزات', icon: 'monitor' },
      { route: 'reports', label: 'گزارش‌ها', icon: 'chart' },
    ];
  }
  // سرپرست نت، مدیر سیستم و نقش نامشخص: دستور کارها مرکز کار روزانه‌اند.
  return [home, workOrders, scan, repair];
}

// صفحه‌های جزئیات، بخش اصلی خودشان را در منوی پایین روشن نگه می‌دارند.
function activeRouteFor(currentRoute: string, roleName?: string): string {
  if (currentRoute === 'detail') return 'list';
  if (currentRoute === 'workorder') {
    return roleName === 'تکنسین' ? 'myworkorders' : 'workorders';
  }
  return currentRoute;
}

export default function MobileBottomNav({
  roleName,
  currentRoute,
  moreOpen,
  onNavigate,
  onMore,
}: {
  roleName?: string;
  currentRoute: string;
  moreOpen: boolean;
  onNavigate: (route: MobileNavRoute) => void;
  onMore: () => void;
}) {
  const items = itemsForRole(roleName);
  const activeRoute = activeRouteFor(currentRoute, roleName);
  const moreActive =
    moreOpen || !items.some((item) => item.route === activeRoute);

  return (
    <nav className="mobile-bottom-nav" aria-label="منوی پایین موبایل">
      {items.map((item) => {
        const active = !moreOpen && item.route === activeRoute;
        return (
          <button
            key={item.route}
            type="button"
            className={`mobile-nav-item${active ? ' active' : ''}${
              item.route === 'scan' ? ' is-scan' : ''
            }`}
            aria-current={active ? 'page' : undefined}
            onClick={() => onNavigate(item.route)}
          >
            <span className="mobile-nav-icon">
              <Icon name={item.icon} />
            </span>
            <span className="mobile-nav-label">{item.label}</span>
          </button>
        );
      })}
      <button
        type="button"
        className={`mobile-nav-item${moreActive ? ' active' : ''}`}
        aria-expanded={moreOpen}
        aria-label="بیشتر: باز کردن منوی کامل"
        onClick={onMore}
      >
        <span className="mobile-nav-icon">
          <Icon name="menu" />
        </span>
        <span className="mobile-nav-label">بیشتر</span>
      </button>
    </nav>
  );
}
