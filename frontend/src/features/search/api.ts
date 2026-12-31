import { request } from '@/shared/api/client.ts';
import type { GlobalSearchResult } from '@/features/search/types.ts';

/** جست‌وجوی سراسری: دستگاه، دستور کار، درخواست تعمیر و قطعه انبار. */
export function globalSearch(
  query: string,
  signal?: AbortSignal,
): Promise<GlobalSearchResult> {
  const params = new URLSearchParams({ q: query, limit: '6' });
  return request<GlobalSearchResult>(`/api/search?${params.toString()}`, {
    signal,
  });
}
