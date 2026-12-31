// برچسب ستون برای کارت‌شدن جدول‌ها در موبایل (ظاهر کاربرپسند ۵):
// متن سرستون هر جدول روی سلول‌های همان ستون به‌صورت data-label نوشته
// می‌شود تا CSS موبایل هر ردیف را کارت خوانا کند (برچسب + مقدار) و
// هیچ مقداری بدون معلوم‌بودن ستونش دیده نشود. داده و رفتار عوض نمی‌شود؛
// در دسکتاپ این ویژگی هیچ اثری روی ظاهر ندارد.
import { useEffect } from 'react';

function annotateTables() {
  document
    .querySelectorAll<HTMLTableElement>('.table-wrap table')
    .forEach((table) => {
      const headers = Array.from(
        table.querySelectorAll<HTMLTableCellElement>('thead th'),
      ).map((th) => th.textContent?.trim() ?? '');
      if (headers.length === 0) return;
      table
        .querySelectorAll<HTMLTableRowElement>('tbody tr')
        .forEach((row) => {
          Array.from(row.cells).forEach((cell, index) => {
            // سلول پهن (colspan) یا ستون بدون سرستون برچسب نمی‌گیرد.
            const label = cell.colSpan > 1 ? '' : (headers[index] ?? '');
            if (label) {
              if (cell.dataset.label !== label) cell.dataset.label = label;
            } else if (cell.dataset.label) {
              delete cell.dataset.label;
            }
          });
        });
    });
}

export default function useTableCardLabels() {
  useEffect(() => {
    annotateTables();
    let scheduled = false;
    const observer = new MutationObserver(() => {
      if (scheduled) return;
      scheduled = true;
      requestAnimationFrame(() => {
        scheduled = false;
        annotateTables();
      });
    });
    // فقط افزوده/حذف‌شدن گره‌ها؛ تغییر data-label خودش چرخه نمی‌سازد.
    observer.observe(document.body, { childList: true, subtree: true });
    return () => observer.disconnect();
  }, []);
}
