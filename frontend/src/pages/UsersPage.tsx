import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { createUser, listRoles, listUsers, setUserActive } from '../api.ts';
import type { RoleItem, UserItem } from '../types.ts';
import ComboBox from '../components/ComboBox.tsx';

export default function UsersPage() {
  const [users, setUsers] = useState<UserItem[]>([]);
  const [roles, setRoles] = useState<RoleItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [savedNote, setSavedNote] = useState<string | null>(null);

  const [fullName, setFullName] = useState('');
  const [username, setUsername] = useState('');
  const [mobile, setMobile] = useState('');
  const [roleId, setRoleId] = useState('');
  const [password, setPassword] = useState('');

  function load() {
    setLoading(true);
    setError(null);
    Promise.all([listUsers(), listRoles()])
      .then(([u, r]) => {
        setUsers(u);
        setRoles(r);
        if (r.length > 0 && !roleId) setRoleId(String(r[0].id));
      })
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت کاربران رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setSavedNote(null);
    if (!roleId) {
      setFormError('نقش کاربر را انتخاب کنید.');
      return;
    }
    setSaving(true);
    try {
      const created = await createUser({
        fullName: fullName.trim(),
        username: username.trim(),
        mobile: mobile.trim(),
        roleId: Number(roleId),
        password,
      });
      setUsers((prev) => [...prev, created]);
      setSavedNote(`کاربر «${created.fullName}» با موفقیت تعریف شد.`);
      setFullName('');
      setUsername('');
      setMobile('');
      setPassword('');
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطایی در ثبت کاربر رخ داد.');
    } finally {
      setSaving(false);
    }
  }

  async function toggleActive(user: UserItem) {
    try {
      const updated = await setUserActive(user.id, !user.active);
      setUsers((prev) => prev.map((u) => (u.id === user.id ? updated : u)));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'خطایی در تغییر وضعیت کاربر رخ داد.');
    }
  }

  return (
    <div>
      <h1 className="page-title">تعریف کاربران</h1>
      <p className="page-subtitle">ایجاد کاربر جدید، تعیین نقش و فعال یا غیرفعال کردن کاربران</p>

      <section className="detail-section form-section">
        <h2>کاربر جدید</h2>
        <form onSubmit={handleSubmit} className="form form-grid">
          <label className="field">
            <span>نام و نام خانوادگی</span>
            <input
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="مثلاً رضا محمدی"
              required
            />
          </label>
          <label className="field">
            <span>نام کاربری (لاتین، حداقل ۳ کاراکتر)</span>
            <input
              type="text"
              dir="ltr"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="مثلاً reza.mohammadi"
              minLength={3}
              required
            />
          </label>
          <label className="field">
            <span>شماره موبایل</span>
            <input
              type="tel"
              dir="ltr"
              value={mobile}
              onChange={(e) => setMobile(e.target.value)}
              placeholder="09120000005"
              required
            />
          </label>
          <label className="field">
            <span>نقش</span>
            <ComboBox
              value={roleId}
              onChange={setRoleId}
              options={roles.map((role) => ({ value: String(role.id), label: role.name }))}
              allowClear={false}
              ariaLabel="نقش"
            />
          </label>
          <label className="field">
            <span>رمز عبور (حداقل ۶ کاراکتر)</span>
            <input
              type="password"
              dir="ltr"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="رمز عبور"
              minLength={6}
              required
            />
          </label>
          {formError && <p className="form-error form-span">{formError}</p>}
          {savedNote && <p className="form-success form-span">{savedNote}</p>}
          <div className="form-span">
            <button className="btn" type="submit" disabled={saving}>
              {saving ? 'در حال ثبت…' : 'ثبت کاربر'}
            </button>
          </div>
        </form>
      </section>

      {loading && <p className="loading">در حال دریافت فهرست کاربران…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && (
        <section className="detail-section">
          <h2>کاربران ({users.length})</h2>
          {users.length === 0 ? (
            <p className="empty-note">کاربری ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>نام و نام خانوادگی</th>
                    <th>نام کاربری</th>
                    <th>موبایل</th>
                    <th>نقش</th>
                    <th>وضعیت</th>
                    <th>عملیات</th>
                  </tr>
                </thead>
                <tbody>
                  {users.map((user) => (
                    <tr key={user.id}>
                      <td>{user.fullName}</td>
                      <td dir="ltr">{user.username}</td>
                      <td dir="ltr">{user.mobile}</td>
                      <td>{user.roleName ?? '—'}</td>
                      <td>
                        <span className={`status-badge ${user.active ? 'status-ACTIVE' : 'status-SCRAPPED'}`}>
                          {user.active ? 'فعال' : 'غیرفعال'}
                        </span>
                      </td>
                      <td>
                        <button
                          type="button"
                          className="btn btn-small btn-outline"
                          onClick={() => void toggleActive(user)}
                        >
                          {user.active ? 'غیرفعال کردن' : 'فعال کردن'}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </div>
  );
}
