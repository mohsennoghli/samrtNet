import { useState } from 'react';
import HomePage from './pages/HomePage.tsx';
import EquipmentListPage from './pages/EquipmentListPage.tsx';
import EquipmentDetailPage from './pages/EquipmentDetailPage.tsx';

// مسیریابی ساده بدون کتابخانه: صفحه جاری در state نگه داشته می‌شود.
type Route =
  | { name: 'home' }
  | { name: 'list' }
  | { name: 'detail'; equipmentId: number };

export default function App() {
  const [route, setRoute] = useState<Route>({ name: 'home' });

  function openEquipment(id: number) {
    setRoute({ name: 'detail', equipmentId: id });
  }

  return (
    <div>
      <header className="app-header">
        <div className="app-header-inner">
          <span className="app-logo">
            <span className="logo-mark">◆</span> نگهدار سلامت
          </span>
          <nav className="app-nav" aria-label="منوی اصلی">
            <button
              type="button"
              className={route.name === 'home' ? 'active' : ''}
              onClick={() => setRoute({ name: 'home' })}
            >
              خانه
            </button>
            <button
              type="button"
              className={route.name === 'list' || route.name === 'detail' ? 'active' : ''}
              onClick={() => setRoute({ name: 'list' })}
            >
              تجهیزات
            </button>
          </nav>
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
      </main>
    </div>
  );
}
