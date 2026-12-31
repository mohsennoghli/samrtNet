import { useEffect, useState } from 'react';
import {
  createBackup,
  downloadBackup,
  getBackups,
  getPilotChecklist,
  getRolesMatrix,
  getUserChanges,
  listUsers,
  restoreBackup,
  updatePilotChecklistItem,
  updateUser,
} from '@/features/admin/api.ts';
import type {
  BackupsView,
  PilotChecklist,
  RolesMatrix,
  UserChangeItem,
  UserItem,
} from '@/features/admin/types.ts';
import { showJalaliDateTime } from '@/shared/lib/format.ts';
import Modal from '@/shared/components/Modal.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';

// آماده‌سازی پایلوت بیمارستان (گام ۲۰) — فقط مدیر سیستم:
// چک‌لیست راه‌اندازی با وضعیت خودکار از داده واقعی، ماتریس نقش‌ها
// و مجوزها و تخصیص نقش، سابقه تغییر کاربر/نقش و پشتیبان‌گیری و
// بازیابی با تأیید صریح. هیچ رمزی در این صفحه دیده نمی‌شود.

type Tab = 'checklist' | 'roles' | 'backup';

const KIND_LABELS: Record<string, string> = {
  MANUAL: 'دستی',
  SCHEDULED: 'زمان‌بندی‌شده',
  PRE_RESTORE: 'پیش از بازیابی',
  RESTORE: 'بازیابی',
};

function faNumber(value: number): string {
  return value.toLocaleString('fa-IR');
}

function faSize(bytes: number): string {
  if (bytes < 1024) return `${faNumber(bytes)} بایت`;
  if (bytes < 1024 * 1024) return `${faNumber(Math.round(bytes / 1024))} کیلوبایت`;
  return `${(bytes / (1024 * 1024)).toLocaleString('fa-IR', {
    maximumFractionDigits: 1,
  })} مگابایت`;
}

export default function PilotPage({
  onNavigate,
}: {
  onNavigate: (name: string) => void;
}) {
  const [tab, setTab] = useState<Tab>('checklist');
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const [checklist, setChecklist] = useState<PilotChecklist | null>(null);
  const [matrix, setMatrix] = useState<RolesMatrix | null>(null);
  const [users, setUsers] = useState<UserItem[]>([]);
  const [changes, setChanges] = useState<UserChangeItem[]>([]);
  const [backups, setBackups] = useState<BackupsView | null>(null);

  const [restoreTarget, setRestoreTarget] = useState<string | null>(null);
  const [restoreConfirm, setRestoreConfirm] = useState('');

  function fail(err: unknown, fallback: string) {
    setError(err instanceof Error ? err.message : fallback);
  }

  function loadAll() {
    setError(null);
    getPilotChecklist().then(setChecklist).catch((e) => fail(e, 'چک‌لیست خوانده نشد.'));
    getRolesMatrix().then(setMatrix).catch((e) => fail(e, 'ماتریس نقش‌ها خوانده نشد.'));
    listUsers().then(setUsers).catch(() => undefined);
    getUserChanges().then(setChanges).catch(() => undefined);
    getBackups().then(setBackups).catch((e) => fail(e, 'فهرست پشتیبان‌ها خوانده نشد.'));
  }

  useEffect(loadAll, []);

  async function toggleItem(key: string, done: boolean, note?: string | null) {
    setBusy(true);
    setError(null);
    try {
      setChecklist(await updatePilotChecklistItem(key, done, note ?? undefined));
    } catch (err) {
      fail(err, 'ثبت وضعیت چک‌لیست انجام نشد.');
    } finally {
      setBusy(false);
    }
  }

  async function assignRole(user: UserItem, roleId: number) {
    if (roleId === user.roleId) return;
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await updateUser(user.id, {
        fullName: user.fullName,
        username: user.username,
        mobile: user.mobile,
        email: user.email ?? undefined,
        department: user.department ?? undefined,
        roleId,
      });
      setUsers((prev) => prev.map((u) => (u.id === user.id ? updated : u)));
      setNotice(
        `نقش «${updated.fullName}» به «${updated.roleName ?? ''}» تغییر کرد و در سابقه ثبت شد.`,
      );
      getRolesMatrix().then(setMatrix).catch(() => undefined);
      getUserChanges().then(setChanges).catch(() => undefined);
      getPilotChecklist().then(setChecklist).catch(() => undefined);
    } catch (err) {
      fail(err, 'تغییر نقش انجام نشد.');
    } finally {
      setBusy(false);
    }
  }

  async function handleCreateBackup() {
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      const created = await createBackup();
      setNotice(
        `پشتیبان «${created.name}» ساخته شد (${faSize(created.sizeBytes)}، ${faNumber(created.attachmentFiles)} فایل پیوست). یک نسخه را دانلود و بیرون سرور نگه دارید.`,
      );
      setBackups(await getBackups());
      getPilotChecklist().then(setChecklist).catch(() => undefined);
    } catch (err) {
      fail(err, 'پشتیبان‌گیری انجام نشد.');
    } finally {
      setBusy(false);
    }
  }

  async function handleRestore() {
    if (!restoreTarget) return;
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      const result = await restoreBackup(restoreTarget, restoreConfirm);
      setNotice(result.message);
      setRestoreTarget(null);
      setRestoreConfirm('');
      setBackups(await getBackups());
      loadAll();
    } catch (err) {
      fail(err, 'بازیابی انجام نشد.');
    } finally {
      setBusy(false);
    }
  }

  const groups: string[] = [];
  checklist?.items.forEach((item) => {
    if (!groups.includes(item.group)) groups.push(item.group);
  });

  return (
    <div>
      <div className="page-head">
        <div>
          <h1 className="page-title">آماده‌سازی پایلوت بیمارستان</h1>
          <p className="page-subtitle">
            چک‌لیست راه‌اندازی، نقش‌ها و مجوزها و پشتیبان‌گیری — فقط مدیر سیستم
          </p>
        </div>
      </div>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
          <button className="btn" onClick={() => setError(null)}>بستن</button>
        </div>
      )}
      {notice && (
        <div className="form-success" role="status">
          <p>{notice}</p>
        </div>
      )}

      <div className="chip-row pilot-tabs" role="tablist">
        <button
          type="button"
          className={`chip${tab === 'checklist' ? ' chip-active' : ''}`}
          onClick={() => setTab('checklist')}
        >
          چک‌لیست راه‌اندازی
          {checklist ? ` (${faNumber(checklist.percent)}٪)` : ''}
        </button>
        <button
          type="button"
          className={`chip${tab === 'roles' ? ' chip-active' : ''}`}
          onClick={() => setTab('roles')}
        >
          نقش‌ها و مجوزها
        </button>
        <button
          type="button"
          className={`chip${tab === 'backup' ? ' chip-active' : ''}`}
          onClick={() => setTab('backup')}
        >
          پشتیبان‌گیری و بازیابی
        </button>
      </div>

      {tab === 'checklist' && (
        <section className="pilot-section">
          {!checklist && <p>در حال خواندن چک‌لیست…</p>}
          {checklist && (
            <>
              <div className="pilot-progress" aria-label="پیشرفت راه‌اندازی">
                <div
                  className="pilot-progress-bar"
                  style={{ width: `${checklist.percent}%` }}
                />
              </div>
              <p className="form-note">
                {faNumber(checklist.doneCount)} از {faNumber(checklist.totalCount)}{' '}
                مورد انجام شده است. وضعیت بعضی موردها خودکار از داده واقعی
                خوانده می‌شود؛ بقیه را بعد از انجام، دستی تیک بزنید.
              </p>
              {groups.map((group) => (
                <div key={group} className="pilot-group">
                  <h2 className="pilot-group-title">{group}</h2>
                  {checklist.items
                    .filter((item) => item.group === group)
                    .map((item) => (
                      <div
                        key={item.key}
                        className={`pilot-item${item.done ? ' pilot-item-done' : ''}`}
                      >
                        <label className="pilot-item-check">
                          <input
                            type="checkbox"
                            checked={item.manualDone}
                            disabled={busy}
                            onChange={(e) =>
                              toggleItem(item.key, e.target.checked, item.note)
                            }
                          />
                          <span className="pilot-item-title">{item.title}</span>
                          {item.done && (
                            <StatusBadge tone="success" label="انجام شده" />
                          )}
                          {item.autoSatisfied === true && !item.manualDone && (
                            <StatusBadge tone="info" label="خودکار بررسی شد" />
                          )}
                          {item.autoSatisfied === false && (
                            <StatusBadge tone="warning" label="هنوز آماده نیست" />
                          )}
                        </label>
                        <p className="pilot-item-desc">{item.description}</p>
                        {item.autoDetail && (
                          <p className="pilot-item-auto">{item.autoDetail}</p>
                        )}
                        <div className="pilot-item-actions">
                          {item.route && item.route !== 'pilot' && (
                            <button
                              type="button"
                              className="btn"
                              onClick={() => onNavigate(item.route as string)}
                            >
                              رفتن به صفحه مربوط
                            </button>
                          )}
                          {item.updatedBy && (
                            <span className="form-note">
                              آخرین ثبت: {item.updatedBy}
                              {item.updatedAt
                                ? ` — ${showJalaliDateTime(item.updatedAt)}`
                                : ''}
                            </span>
                          )}
                        </div>
                      </div>
                    ))}
                </div>
              ))}
            </>
          )}
        </section>
      )}

      {tab === 'roles' && (
        <section className="pilot-section">
          {!matrix && <p>در حال خواندن نقش‌ها…</p>}
          {matrix && (
            <>
              <p className="form-note">
                ماتریس از مجوزهای واقعی ذخیره‌شده هر نقش ساخته می‌شود. مدیر
                سیستم همه مجوزها را دارد. آخرین مدیر سیستم فعال را نمی‌توان
                حذف، غیرفعال یا از نقش مدیر خارج کرد.
              </p>
              <div className="pilot-table-wrap">
                <table className="pilot-table">
                  <thead>
                    <tr>
                      <th>مجوز</th>
                      {matrix.roles.map((role) => (
                        <th key={role.id}>
                          {role.name}
                          <span className="pilot-role-count">
                            {faNumber(role.activeUsers)} کاربر فعال
                          </span>
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {matrix.permissions.map((permission) => (
                      <tr key={permission.code}>
                        <td>
                          {permission.label}
                          <span className="pilot-perm-module">
                            {permission.module} — <span dir="ltr">{permission.code}</span>
                          </span>
                        </td>
                        {matrix.roles.map((role) => (
                          <td key={role.id} className="pilot-cell-center">
                            {role.admin || role.permissions.includes(permission.code)
                              ? '✓'
                              : '—'}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <h2 className="pilot-group-title">تخصیص نقش کاربر</h2>
              <div className="pilot-table-wrap">
                <table className="pilot-table">
                  <thead>
                    <tr>
                      <th>کاربر</th>
                      <th>نام کاربری</th>
                      <th>وضعیت</th>
                      <th>نقش</th>
                    </tr>
                  </thead>
                  <tbody>
                    {users.map((user) => (
                      <tr key={user.id}>
                        <td>{user.fullName}</td>
                        <td dir="ltr">{user.username}</td>
                        <td>{user.active ? 'فعال' : 'غیرفعال'}</td>
                        <td>
                          <select
                            className="pilot-role-select"
                            value={user.roleId ?? ''}
                            disabled={busy}
                            onChange={(e) => assignRole(user, Number(e.target.value))}
                            aria-label={`نقش ${user.fullName}`}
                          >
                            {matrix.roles.map((role) => (
                              <option key={role.id} value={role.id}>
                                {role.name}
                              </option>
                            ))}
                          </select>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <h2 className="pilot-group-title">سابقه تغییر کاربر و نقش</h2>
              {changes.length === 0 && (
                <p className="form-note">
                  هنوز تغییری ثبت نشده است؛ ساخت کاربر، تغییر نقش، فعال/غیرفعال،
                  بازنشانی رمز و حذف از این پس اینجا ثبت می‌شود.
                </p>
              )}
              {changes.length > 0 && (
                <div className="pilot-table-wrap">
                  <table className="pilot-table">
                    <thead>
                      <tr>
                        <th>زمان</th>
                        <th>انجام‌دهنده</th>
                        <th>کاربر</th>
                        <th>تغییر</th>
                        <th>توضیح</th>
                      </tr>
                    </thead>
                    <tbody>
                      {changes.map((change) => (
                        <tr key={change.id}>
                          <td>{showJalaliDateTime(change.createdAt)}</td>
                          <td dir="ltr">{change.actorName ?? '-'}</td>
                          <td dir="ltr">{change.targetUsername ?? '-'}</td>
                          <td>{change.actionLabel}</td>
                          <td>{change.detail ?? '-'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
        </section>
      )}

      {tab === 'backup' && (
        <section className="pilot-section">
          {!backups && <p>در حال خواندن پشتیبان‌ها…</p>}
          {backups && (
            <>
              <div className="pilot-backup-settings">
                <p>
                  دیتابیس: <strong>{backups.settings.dbType}</strong> —{' '}
                  {backups.settings.note}
                </p>
                <p>
                  پوشه پشتیبان روی سرور:{' '}
                  <span dir="ltr">{backups.settings.backupDir}</span> —{' '}
                  {faNumber(backups.settings.retention)} نسخه آخر نگه داشته
                  می‌شود؛ پشتیبان روزانه خودکار{' '}
                  {backups.settings.scheduleEnabled ? 'روشن' : 'خاموش'} است.
                </p>
                <button
                  type="button"
                  className="btn"
                  disabled={busy}
                  onClick={handleCreateBackup}
                >
                  {busy ? 'در حال پشتیبان‌گیری…' : 'گرفتن پشتیبان همین حالا'}
                </button>
              </div>

              {backups.backups.length === 0 && (
                <p className="form-note">
                  هنوز پشتیبانی روی سرور نیست. پیش از شروع پایلوت اولین
                  پشتیبان را بگیرید و دانلود کنید.
                </p>
              )}
              {backups.backups.length > 0 && (
                <div className="pilot-table-wrap">
                  <table className="pilot-table">
                    <thead>
                      <tr>
                        <th>پشتیبان</th>
                        <th>نوع</th>
                        <th>زمان ساخت</th>
                        <th>سازنده</th>
                        <th>پیوست‌ها</th>
                        <th>حجم</th>
                        <th>عملیات</th>
                      </tr>
                    </thead>
                    <tbody>
                      {backups.backups.map((backup) => (
                        <tr key={backup.name}>
                          <td dir="ltr">{backup.name}</td>
                          <td>{KIND_LABELS[backup.kind] ?? backup.kind}</td>
                          <td>{showJalaliDateTime(backup.createdAt)}</td>
                          <td>{backup.createdBy ?? '-'}</td>
                          <td>{faNumber(backup.attachmentFiles)} فایل</td>
                          <td>{faSize(backup.sizeBytes)}</td>
                          <td>
                            <button
                              type="button"
                              className="btn"
                              disabled={busy}
                              onClick={() =>
                                downloadBackup(backup.name).catch((e) =>
                                  fail(e, 'دانلود پشتیبان انجام نشد.'),
                                )
                              }
                            >
                              دانلود
                            </button>{' '}
                            <button
                              type="button"
                              className="btn btn-danger"
                              disabled={busy}
                              onClick={() => {
                                setRestoreTarget(backup.name);
                                setRestoreConfirm('');
                              }}
                            >
                              بازیابی
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              <h2 className="pilot-group-title">سابقه پشتیبان‌گیری و بازیابی</h2>
              {backups.history.length === 0 && (
                <p className="form-note">هنوز رویدادی ثبت نشده است.</p>
              )}
              {backups.history.length > 0 && (
                <div className="pilot-table-wrap">
                  <table className="pilot-table">
                    <thead>
                      <tr>
                        <th>زمان</th>
                        <th>رویداد</th>
                        <th>پشتیبان</th>
                        <th>وضعیت</th>
                        <th>توضیح</th>
                      </tr>
                    </thead>
                    <tbody>
                      {backups.history.map((row) => (
                        <tr key={row.id}>
                          <td>{showJalaliDateTime(row.createdAt)}</td>
                          <td>{KIND_LABELS[row.kind] ?? row.kind}</td>
                          <td dir="ltr">{row.backupName}</td>
                          <td>{row.status === 'SUCCESS' ? 'موفق' : 'ناموفق'}</td>
                          <td>{row.detail ?? '-'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
        </section>
      )}

      {restoreTarget && (
        <Modal
          title="بازیابی پشتیبان"
          onClose={() => setRestoreTarget(null)}
        >
          <p>
            داده فعلی سامانه با داده پشتیبان{' '}
            <span dir="ltr">{restoreTarget}</span> جایگزین می‌شود. پیش از
            بازیابی، خودکار از وضعیت فعلی پشتیبان گرفته می‌شود تا برگشت
            ممکن باشد. بعد از بازیابی همه کاربران باید دوباره وارد شوند.
          </p>
          <label className="field">
            <span>برای تأیید، کلمه «بازیابی» را بنویسید</span>
            <input
              value={restoreConfirm}
              onChange={(e) => setRestoreConfirm(e.target.value)}
              autoFocus
            />
          </label>
          <div className="form-actions">
            <button
              type="button"
              className="btn"
              onClick={() => setRestoreTarget(null)}
              disabled={busy}
            >
              انصراف
            </button>
            <button
              type="button"
              className="btn btn-danger"
              disabled={busy || restoreConfirm.trim() !== 'بازیابی'}
              onClick={handleRestore}
            >
              {busy ? 'در حال بازیابی…' : 'بازیابی کن'}
            </button>
          </div>
        </Modal>
      )}
    </div>
  );
}
