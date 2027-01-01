// گرید مشترک مدرن نگهدار سلامت: سرستون چسبان، مرتب‌سازی، جستجو،
// صفحه‌بندی، حالت خالی زیبا و کارت موبایل؛ همه فهرست‌های اصلی از همین
// کامپوننت استفاده می‌کنند تا ظاهر کل برنامه یکدست و به‌روز باشد.
import { useMemo, useState, type ReactNode } from 'react';

export interface GridColumn<T> {
  key: string;
  title: string;
  render: (row: T) => ReactNode;
  /** مقدار مرتب‌سازی؛ اگر نباشد ستون مرتب نمی‌شود. */
  sortValue?: (row: T) => string | number | null | undefined;
  /** متن جستجو؛ پیش‌فرض از sortValue گرفته می‌شود. */
  searchText?: (row: T) => string;
  className?: string;
}

interface Props<T> {
  columns: GridColumn<T>[];
  rows: T[];
  rowKey: (row: T) => string | number;
  searchPlaceholder?: string;
  emptyText?: string;
  pageSize?: number;
  onRowClick?: (row: T) => void;
  rowClassName?: (row: T) => string;
  ariaLabel?: string;
}

export default function DataGrid<T>({
  columns,
  rows,
  rowKey,
  searchPlaceholder = 'جستجو در این فهرست…',
  emptyText = 'موردی ثبت نشده است.',
  pageSize = 15,
  onRowClick,
  rowClassName,
  ariaLabel,
}: Props<T>) {
  const [query, setQuery] = useState('');
  const [sortKey, setSortKey] = useState<string | null>(null);
  const [sortDir, setSortDir] = useState<1 | -1>(1);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(pageSize);
  const [selected, setSelected] = useState<string | number | null>(null);

  const filtered = useMemo(() => {
    const q = query.trim();
    let list = rows;
    if (q) {
      list = rows.filter((row) =>
        columns.some((col) => {
          const text =
            col.searchText?.(row) ??
            (col.sortValue ? String(col.sortValue(row) ?? '') : '');
          return text.includes(q);
        }),
      );
    }
    if (sortKey) {
      const col = columns.find((c) => c.key === sortKey);
      if (col?.sortValue) {
        list = [...list].sort((a, b) => {
          const va = col.sortValue!(a);
          const vb = col.sortValue!(b);
          if (va == null && vb == null) return 0;
          if (va == null) return 1;
          if (vb == null) return -1;
          return (
            (typeof va === 'number' && typeof vb === 'number'
              ? va - vb
              : String(va).localeCompare(String(vb), 'fa')) * sortDir
          );
        });
      }
    }
    return list;
  }, [rows, query, sortKey, sortDir, columns]);

  const pageCount = Math.max(1, Math.ceil(filtered.length / size));
  const safePage = Math.min(page, pageCount);
  const pageRows = filtered.slice((safePage - 1) * size, safePage * size);

  function toggleSort(col: GridColumn<T>) {
    if (!col.sortValue) return;
    if (sortKey === col.key) setSortDir((d) => (d === 1 ? -1 : 1));
    else {
      setSortKey(col.key);
      setSortDir(1);
    }
  }

  return (
    <div className="ng-grid">
      <div className="ng-grid-toolbar">
        <label className="ng-grid-search">
          <span aria-hidden="true">⌕</span>
          <input
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setPage(1);
            }}
            placeholder={searchPlaceholder}
            aria-label={searchPlaceholder}
          />
          {query && (
            <button type="button" onClick={() => setQuery('')} aria-label="پاک‌کردن جستجو">
              ×
            </button>
          )}
        </label>
        <span className="ng-grid-count">
          {filtered.length.toLocaleString('fa-IR')} مورد
          {query ? ' (پالایش‌شده)' : ''}
        </span>
        <label className="ng-grid-size">
          در هر صفحه
          <select
            value={size}
            onChange={(e) => {
              setSize(Number(e.target.value));
              setPage(1);
            }}
            aria-label="تعداد ردیف در هر صفحه"
          >
            {[10, 15, 25, 50, 100].map((n) => (
              <option key={n} value={n}>
                {n.toLocaleString('fa-IR')}
              </option>
            ))}
          </select>
        </label>
      </div>

      <div className="table-wrap ng-grid-wrap">
        <table aria-label={ariaLabel}>
          <thead>
            <tr>
              {columns.map((col) => (
                <th
                  key={col.key}
                  className={`${col.sortValue ? 'ng-sortable' : ''} ${
                    sortKey === col.key ? 'ng-sorted' : ''
                  }`}
                  onClick={() => toggleSort(col)}
                  aria-sort={
                    sortKey === col.key
                      ? sortDir === 1
                        ? 'ascending'
                        : 'descending'
                      : undefined
                  }
                  title={col.sortValue ? 'مرتب‌سازی' : undefined}
                >
                  {col.title}
                  {col.sortValue && (
                    <span className="ng-sort-arrow" aria-hidden="true">
                      {sortKey === col.key ? (sortDir === 1 ? '▲' : '▼') : '↕'}
                    </span>
                  )}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {pageRows.map((row) => {
              const key = rowKey(row);
              return (
                <tr
                  key={key}
                  className={`${onRowClick ? 'row-clickable' : ''} ${
                    selected === key ? 'ng-row-selected' : ''
                  } ${rowClassName?.(row) ?? ''}`}
                  onClick={() => {
                    setSelected(key);
                    onRowClick?.(row);
                  }}
                >
                  {columns.map((col) => (
                    <td key={col.key} data-label={col.title} className={col.className}>
                      {col.render(row)}
                    </td>
                  ))}
                </tr>
              );
            })}
            {pageRows.length === 0 && (
              <tr className="ng-empty-row">
                <td colSpan={columns.length}>
                  <div className="ng-empty">
                    <span className="ng-empty-icon" aria-hidden="true">▦</span>
                    <p>{query ? 'موردی با این جستجو پیدا نشد.' : emptyText}</p>
                    {query && (
                      <button type="button" className="btn btn-small" onClick={() => setQuery('')}>
                        پاک‌کردن جستجو
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {pageCount > 1 && (
        <div className="ng-grid-pager" aria-label="صفحه‌بندی">
          <button
            type="button"
            className="btn btn-small"
            disabled={safePage <= 1}
            onClick={() => setPage(safePage - 1)}
          >
            قبلی
          </button>
          <span>
            صفحه {safePage.toLocaleString('fa-IR')} از {pageCount.toLocaleString('fa-IR')}
          </span>
          <button
            type="button"
            className="btn btn-small"
            disabled={safePage >= pageCount}
            onClick={() => setPage(safePage + 1)}
          >
            بعدی
          </button>
        </div>
      )}
    </div>
  );
}
