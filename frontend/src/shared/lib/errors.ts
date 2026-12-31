// پیام خطای خوانا برای نمایش به کاربر؛ خطای ناشناخته با متن پیش‌فرض جایگزین می‌شود.
export function errorText(err: unknown, fallback: string): string {
  return err instanceof Error ? err.message : fallback;
}
