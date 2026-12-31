import { useEffect, useState } from 'react';
import { listFailureCatalog } from '@/features/work-orders/api.ts';
import type { FailureSystem } from '@/features/work-orders/types.ts';

export default function FailureCatalogPage() {
  const [systems, setSystems] = useState<FailureSystem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [openSystemId, setOpenSystemId] = useState<number | null>(null);
  const [openModeId, setOpenModeId] = useState<number | null>(null);

  function load() {
    setLoading(true);
    setError(null);
    listFailureCatalog()
      .then(setSystems)
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت کاتالوگ خرابی رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  const totalModes = systems.reduce((sum, s) => sum + s.modes.length, 0);
  const totalCauses = systems.reduce(
    (sum, s) => sum + s.modes.reduce((m, mode) => m + mode.causes.length, 0),
    0,
  );

  return (
    <div>
      <h1 className="page-title">کاتالوگ خرابی‌ها</h1>
      <p className="page-subtitle">
        اطلاعات پایه خرابی تجهیزات پزشکی — {systems.length} سیستم، {totalModes} حالت خرابی،{' '}
        {totalCauses} علت
      </p>

      {loading && <p className="loading">در حال دریافت کاتالوگ خرابی…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && systems.length === 0 && (
        <p className="empty-state">کاتالوگ خرابی خالی است.</p>
      )}

      {!loading && !error && systems.length > 0 && (
        <div className="catalog">
          {systems.map((system) => {
            const systemOpen = openSystemId === system.id;
            return (
              <section key={system.id} className="catalog-system">
                <button
                  type="button"
                  className="catalog-head"
                  onClick={() => {
                    setOpenSystemId(systemOpen ? null : system.id);
                    setOpenModeId(null);
                  }}
                  aria-expanded={systemOpen}
                >
                  <span className="catalog-code">{system.code}</span>
                  <span className="catalog-name">{system.name}</span>
                  <span className="catalog-count">{system.modes.length} حالت خرابی</span>
                  <span className="catalog-arrow">{systemOpen ? '▾' : '▸'}</span>
                </button>
                {systemOpen && (
                  <div className="catalog-modes">
                    {system.modes.map((mode) => {
                      const modeOpen = openModeId === mode.id;
                      return (
                        <div key={mode.id} className="catalog-mode">
                          <button
                            type="button"
                            className="catalog-head catalog-head-mode"
                            onClick={() => setOpenModeId(modeOpen ? null : mode.id)}
                            aria-expanded={modeOpen}
                          >
                            <span className="catalog-code">{mode.code}</span>
                            <span className="catalog-name">{mode.name}</span>
                            <span className="catalog-count">{mode.causes.length} علت</span>
                            <span className="catalog-arrow">{modeOpen ? '▾' : '▸'}</span>
                          </button>
                          {modeOpen && (
                            <ul className="catalog-causes">
                              {mode.causes.map((cause) => (
                                <li key={cause.id}>
                                  <span className="catalog-code">{cause.code}</span>
                                  {cause.name}
                                </li>
                              ))}
                            </ul>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>
            );
          })}
        </div>
      )}
    </div>
  );
}
