import { useEffect, useMemo, useRef, useState } from 'react';
import type { KeyboardEvent } from 'react';
import { globalSearch } from '@/features/search/api.ts';
import type {
  GlobalSearchResult,
  SearchHit,
} from '@/features/search/types.ts';
import Icon, { type IconName } from '@/shared/components/icons.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';

interface GlobalSearchProps {
  onSelect: (hit: SearchHit) => void;
}

const GROUPS: {
  key: 'equipment' | 'workOrders' | 'repairRequests' | 'parts';
  label: string;
  icon: IconName;
}[] = [
  { key: 'equipment', label: 'دستگاه‌ها', icon: 'monitor' },
  { key: 'workOrders', label: 'دستور کارها', icon: 'clipboard' },
  { key: 'repairRequests', label: 'درخواست‌های تعمیر', icon: 'filePlus' },
  { key: 'parts', label: 'قطعات انبار', icon: 'box' },
];

const TYPE_LABELS: Record<SearchHit['type'], string> = {
  EQUIPMENT: 'دستگاه',
  WORK_ORDER: 'دستور کار',
  REPAIR_REQUEST: 'درخواست تعمیر',
  PART: 'قطعه',
};

/**
 * جست‌وجوی سراسری ثابت بالای صفحه (ظاهر کاربرپسند ۲): در همه صفحه‌ها
 * هست، با Ctrl+K (یا /) فوکوس می‌گیرد، نتیجه‌ها گروه‌بندی‌شده با نشان
 * نوع و وضعیت رنگی‌اند و با کلیک یا Enter و کلیدهای جهت‌دار مستقیم به
 * پرونده/جزئیات همان مورد می‌روند. ارقام فارسی و ي/ك را سرور نرمال می‌کند.
 */
export default function GlobalSearch({ onSelect }: GlobalSearchProps) {
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<GlobalSearchResult | null>(null);
  const [activeIndex, setActiveIndex] = useState(0);
  const [retryTick, setRetryTick] = useState(0);
  const rootRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const flatHits = useMemo<SearchHit[]>(
    () =>
      result
        ? [
            ...result.equipment,
            ...result.workOrders,
            ...result.repairRequests,
            ...result.parts,
          ]
        : [],
    [result],
  );

  // میانبر صفحه‌کلید: Ctrl+K یا Cmd+K از هر صفحه؛ «/» وقتی در فیلدی نیستیم.
  useEffect(() => {
    function onKeyDown(event: globalThis.KeyboardEvent) {
      const target = event.target as HTMLElement | null;
      const typing =
        target != null &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.tagName === 'SELECT' ||
          target.isContentEditable);
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        inputRef.current?.focus();
        inputRef.current?.select();
        setOpen(true);
      } else if (event.key === '/' && !typing) {
        event.preventDefault();
        inputRef.current?.focus();
        setOpen(true);
      }
    }
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, []);

  // کلیک بیرون از کادر، فهرست نتیجه را می‌بندد.
  useEffect(() => {
    function onMouseDown(event: MouseEvent) {
      if (rootRef.current && !rootRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    }
    document.addEventListener('mousedown', onMouseDown);
    return () => document.removeEventListener('mousedown', onMouseDown);
  }, []);

  // جست‌وجو با مکث کوتاه بعد از تایپ؛ درخواست قبلی لغو می‌شود تا
  // نتیجه کهنه روی نتیجه تازه ننشیند.
  useEffect(() => {
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      abortRef.current?.abort();
      setResult(null);
      setError(null);
      setLoading(false);
      return;
    }
    setLoading(true);
    const seq = ++seqRef.current;
    const timer = window.setTimeout(() => {
      abortRef.current?.abort();
      const controller = new AbortController();
      abortRef.current = controller;
      globalSearch(trimmed, controller.signal)
        .then((data) => {
          if (seqRef.current !== seq) return;
          setResult(data);
          setError(null);
          setActiveIndex(0);
        })
        .catch((err: unknown) => {
          if (seqRef.current !== seq) return;
          if (err instanceof DOMException && err.name === 'AbortError') return;
          setResult(null);
          setError(
            'جست‌وجو انجام نشد؛ اتصال به سرور را بررسی کنید و دوباره بنویسید.',
          );
        })
        .finally(() => {
          if (seqRef.current === seq) setLoading(false);
        });
    }, 250);
    return () => window.clearTimeout(timer);
  }, [query, retryTick]);

  function choose(hit: SearchHit) {
    setOpen(false);
    setQuery('');
    setResult(null);
    inputRef.current?.blur();
    onSelect(hit);
  }

  function onInputKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    if (event.key === 'Escape') {
      setOpen(false);
      return;
    }
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      setOpen(true);
      if (flatHits.length === 0) return;
      const delta = event.key === 'ArrowDown' ? 1 : -1;
      setActiveIndex(
        (prev) => (prev + delta + flatHits.length) % flatHits.length,
      );
      return;
    }
    if (event.key === 'Enter') {
      const hit = flatHits[activeIndex] ?? flatHits[0];
      if (hit) {
        event.preventDefault();
        choose(hit);
      }
    }
  }

  const trimmed = query.trim();
  const showPanel = open && trimmed.length > 0;
  let flatCursor = -1;

  return (
    <div className="global-search" ref={rootRef}>
      <div className="global-search-box">
        <Icon name="search" className="global-search-icon" />
        <input
          ref={inputRef}
          type="search"
          className="global-search-input"
          value={query}
          onChange={(event) => {
            setQuery(event.target.value);
            setOpen(true);
          }}
          onFocus={() => setOpen(true)}
          onKeyDown={onInputKeyDown}
          placeholder="جست‌وجوی دستگاه، دستور کار، درخواست یا قطعه…"
          aria-label="جست‌وجوی سراسری: نام یا کد دستگاه، دستور کار، درخواست تعمیر یا قطعه"
          role="combobox"
          aria-expanded={showPanel}
          aria-controls="global-search-results"
          aria-activedescendant={
            showPanel && flatHits[activeIndex]
              ? `global-search-hit-${flatHits[activeIndex].type}-${flatHits[activeIndex].id}`
              : undefined
          }
          autoComplete="off"
        />
        {query ? (
          <button
            type="button"
            className="global-search-clear"
            aria-label="پاک کردن جست‌وجو"
            onClick={() => {
              setQuery('');
              inputRef.current?.focus();
            }}
          >
            <Icon name="x" />
          </button>
        ) : (
          <kbd className="global-search-kbd" aria-hidden="true">
            Ctrl+K
          </kbd>
        )}
      </div>

      {showPanel && (
        <div
          className="global-search-panel"
          id="global-search-results"
          role="listbox"
          aria-label="نتیجه‌های جست‌وجو"
        >
          {trimmed.length < 2 && (
            <p className="global-search-note">
              نام یا کد دستگاه، شماره دستور کار یا درخواست، یا کد و نام قطعه را
              بنویسید؛ ارقام فارسی هم قبول است.
            </p>
          )}
          {trimmed.length >= 2 && loading && (
            <p className="global-search-note" aria-live="polite">
              در حال جست‌وجو…
            </p>
          )}
          {trimmed.length >= 2 && !loading && error && (
            <div className="global-search-note global-search-error" role="alert">
              <p>{error}</p>
              <button
                type="button"
                className="btn btn-small"
                onClick={() => setRetryTick((t) => t + 1)}
              >
                تلاش دوباره
              </button>
            </div>
          )}
          {trimmed.length >= 2 && !loading && !error && result &&
            result.total === 0 && (
              <p className="global-search-note" aria-live="polite">
                برای «{trimmed}» چیزی پیدا نشد؛ کد یا نام را بررسی کنید و
                دوباره بنویسید.
              </p>
            )}
          {!loading &&
            !error &&
            result &&
            GROUPS.map((group) => {
              const hits = result[group.key];
              if (hits.length === 0) return null;
              return (
                <section key={group.key} className="global-search-group">
                  <h3 className="global-search-group-title">
                    <Icon name={group.icon} className="nav-icon" />
                    {group.label}
                  </h3>
                  {hits.map((hit) => {
                    flatCursor += 1;
                    const index = flatCursor;
                    return (
                      <button
                        key={`${hit.type}-${hit.id}`}
                        type="button"
                        id={`global-search-hit-${hit.type}-${hit.id}`}
                        role="option"
                        aria-selected={index === activeIndex}
                        className={`global-search-hit${
                          index === activeIndex ? ' active' : ''
                        }`}
                        onMouseEnter={() => setActiveIndex(index)}
                        onClick={() => choose(hit)}
                      >
                        <span className="global-search-hit-main">
                          <span className="global-search-hit-title">
                            {hit.title}
                          </span>
                          <span className="global-search-hit-subtitle">
                            {hit.subtitle}
                          </span>
                        </span>
                        <span className="global-search-hit-side">
                          <span className="global-search-type">
                            {TYPE_LABELS[hit.type]}
                          </span>
                          <span className="global-search-code" dir="ltr">
                            {hit.code}
                          </span>
                          <StatusBadge
                            tone={hit.statusTone}
                            label={hit.statusLabel}
                          />
                        </span>
                      </button>
                    );
                  })}
                </section>
              );
            })}
          {result && result.total > 0 && (
            <p className="global-search-foot">
              با کلیدهای جهت‌دار انتخاب کنید و Enter بزنید؛ Esc می‌بندد.
            </p>
          )}
        </div>
      )}
    </div>
  );
}
