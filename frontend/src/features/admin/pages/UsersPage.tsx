import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import {
  createUser,
  deleteUser,
  listRoles,
  listUsers,
  resetUserPassword,
  setUserActive,
  updateUser,
} from '@/features/admin/api.ts';
import type { RoleItem, UserItem } from '@/features/admin/types.ts';
import ComboBox from '@/shared/components/ComboBox.tsx';
import Icon from '@/shared/components/icons.tsx';
import Modal from '@/shared/components/Modal.tsx';
import FormWizard, { MoreDetails } from '@/shared/components/FormWizard.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { activeTone } from '@/shared/lib/status.ts';

// رنگ آواتار از پالت Tabler، بر اساس شناسه کاربر
const AVATAR_COLORS = ['#206bc4', '#2fb344', '#f59f00', '#d6336c', '#0ca678', '#4263eb', '#f76707'];

function avatarColor(id: number): string {
  return AVATAR_COLORS[Math.abs(id) % AVATAR_COLORS.length];
}

function initials(fullName: string): string {
  const parts = fullName.trim().split(/\s+/);
  const first = parts[0]?.[0] ?? '';
  const last = parts.length > 1 ? (parts[parts.length - 1]?.[0] ?? '') : '';
  return `${first}${last}`;
}

export default function UsersPage() {
  const [users, setUsers] = useState<UserItem[]>([]);
  const [roles, setRoles] = useState<RoleItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [savedNote, setSavedNote] = useState<string | null>(null);
  const [formRound, setFormRound] = useState(0);

  const [fullName, setFullName] = useState('');
  const [username, setUsername] = useState('');
  const [mobile, setMobile] = useState('');
  const [email, setEmail] = useState('');
  const [department, setDepartment] = useState('');
  const [roleId, setRoleId] = useState('');
  const [password, setPassword] = useState('');

  // مودال ویرایش
  const [editingUser, setEditingUser] = useState<UserItem | null>(null);
  const [editFullName, setEditFullName] = useState('');
  const [editUsername, setEditUsername] = useState('');
  const [editMobile, setEditMobile] = useState('');
  const [editEmail, setEditEmail] = useState('');
  const [editDepartment, setEditDepartment] = useState('');
  const [editRoleId, setEditRoleId] = useState('');
  // مودال بازنشانی رمز
  const [resetUser, setResetUser] = useState<UserItem | null>(null);
  const [resetPassword, setResetPassword] = useState('');
  const [resetConfirm, setResetConfirm] = useState('');
  // مودال حذف
  const [deleteTarget, setDeleteTarget] = useState<UserItem | null>(null);
  const [modalError, setModalError] = useState<string | null>(null);
  const [modalSaving, setModalSaving] = useState(false);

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

  function validateCreateStep(step: number): string | null {
    if (step === 0) {
      if (!fullName.trim()) return 'نام و نام خانوادگی را وارد کنید.';
      if (username.trim().length < 3) return 'نام کاربری لاتین و حداقل ۳ کاراکتر باشد.';
      if (!mobile.trim()) return 'شماره موبایل را وارد کنید.';
      if (email.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim()))
        return 'ایمیل واردشده درست نیست.';
    }
    if (step === 1) {
      if (!roleId) return 'نقش کاربر را انتخاب کنید.';
      if (password.length < 6) return 'رمز موقت اولیه حداقل ۶ کاراکتر باشد.';
    }
    return null;
  }

  function validateEditStep(step: number): string | null {
    if (step === 0) {
      if (!editFullName.trim()) return 'نام و نام خانوادگی را وارد کنید.';
      if (editUsername.trim().length < 3) return 'نام کاربری لاتین و حداقل ۳ کاراکتر باشد.';
      if (!editMobile.trim()) return 'شماره موبایل را وارد کنید.';
      if (editEmail.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(editEmail.trim()))
        return 'ایمیل واردشده درست نیست.';
    }
    if (step === 1 && !editRoleId) return 'نقش کاربر را انتخاب کنید.';
    return null;
  }

  async function handleSubmit() {
    setFormError(null);
    setSavedNote(null);
    setSaving(true);
    try {
      const created = await createUser({
        fullName: fullName.trim(),
        username: username.trim(),
        mobile: mobile.trim(),
        email: email.trim() || undefined,
        department: department.trim() || undefined,
        roleId: Number(roleId),
        password,
      });
      setUsers((prev) => [...prev, created]);
      setSavedNote(
        `کاربر «${created.fullName}» با موفقیت تعریف شد؛ رمز اولیه موقت است و در اولین ورود باید عوض شود.`,
      );
      setFullName('');
      setUsername('');
      setMobile('');
      setEmail('');
      setDepartment('');
      setPassword('');
      setFormRound((r) => r + 1);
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

  function openEdit(user: UserItem) {
    setEditingUser(user);
    setEditFullName(user.fullName);
    setEditUsername(user.username);
    setEditMobile(user.mobile);
    setEditEmail(user.email ?? '');
    setEditDepartment(user.department ?? '');
    setEditRoleId(user.roleId ? String(user.roleId) : '');
    setModalError(null);
  }

  async function handleEditSubmit() {
    if (!editingUser) return;
    setModalError(null);
    setModalSaving(true);
    try {
      const updated = await updateUser(editingUser.id, {
        fullName: editFullName.trim(),
        username: editUsername.trim(),
        mobile: editMobile.trim(),
        email: editEmail.trim() || undefined,
        department: editDepartment.trim() || undefined,
        roleId: Number(editRoleId),
      });
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      setSavedNote(`مشخصات «${updated.fullName}» به‌روز شد.`);
      setEditingUser(null);
    } catch (err) {
      setModalError(err instanceof Error ? err.message : 'خطایی در ویرایش کاربر رخ داد.');
    } finally {
      setModalSaving(false);
    }
  }

  function openReset(user: UserItem) {
    setResetUser(user);
    setResetPassword('');
    setResetConfirm('');
    setModalError(null);
  }

  async function handleResetSubmit(event: FormEvent) {
    event.preventDefault();
    if (!resetUser) return;
    if (resetPassword !== resetConfirm) {
      setModalError('تکرار رمز عبور با رمز جدید مطابقت ندارد.');
      return;
    }
    setModalError(null);
    setModalSaving(true);
    try {
      await resetUserPassword(resetUser.id, resetPassword);
      setSavedNote(
        `رمز عبور «${resetUser.fullName}» بازنشانی شد؛ رمز موقت را امن به او برسانید، در اولین ورود مجبور به تغییر آن است.`,
      );
      setResetUser(null);
    } catch (err) {
      setModalError(err instanceof Error ? err.message : 'خطایی در بازنشانی رمز عبور رخ داد.');
    } finally {
      setModalSaving(false);
    }
  }

  async function handleDeleteConfirm() {
    if (!deleteTarget) return;
    setModalError(null);
    setModalSaving(true);
    try {
      await deleteUser(deleteTarget.id);
      setUsers((prev) => prev.filter((u) => u.id !== deleteTarget.id));
      setSavedNote(`کاربر «${deleteTarget.fullName}» حذف شد.`);
      setDeleteTarget(null);
    } catch (err) {
      setModalError(err instanceof Error ? err.message : 'خطایی در حذف کاربر رخ داد.');
    } finally {
      setModalSaving(false);
    }
  }

  return (
    <div>
      <h1 className="page-title">تعریف کاربران</h1>
      <p className="page-subtitle">ایجاد کاربر جدید، ویرایش مشخصات، بازنشانی رمز عبور، فعال یا غیرفعال کردن و حذف کاربران</p>

      <section className="detail-section form-section">
        <h2>کاربر جدید</h2>
        <FormWizard
          key={formRound}
          ariaLabel="فرم ساخت کاربر جدید"
          error={formError}
          success={savedNote}
          saving={saving}
          savingLabel="در حال ثبت…"
          submitLabel="ثبت کاربر"
          validateStep={validateCreateStep}
          onSubmit={handleSubmit}
          summary={[
            { label: 'نام و نام خانوادگی', value: fullName },
            { label: 'نام کاربری', value: username },
            { label: 'شماره موبایل', value: mobile },
            { label: 'ایمیل', value: email },
            { label: 'بخش', value: department },
            {
              label: 'نقش',
              value: roles.find((r) => String(r.id) === roleId)?.name ?? '',
            },
            { label: 'رمز موقت اولیه', value: password ? '••••••' : '' },
          ]}
          steps={[
            {
              title: 'مشخصات کاربر',
              hint: 'نام، نام کاربری و موبایل الزامی است؛ ایمیل و بخش در «جزئیات بیشتر» است.',
              content: (
                <>
                  <label className="field">
                    <span>نام و نام خانوادگی *</span>
                    <input
                      type="text"
                      value={fullName}
                      onChange={(e) => setFullName(e.target.value)}
                      placeholder="مثلاً رضا محمدی"
                    />
                  </label>
                  <label className="field">
                    <span>نام کاربری (لاتین، حداقل ۳ کاراکتر) *</span>
                    <input
                      type="text"
                      dir="ltr"
                      value={username}
                      onChange={(e) => setUsername(e.target.value)}
                      placeholder="مثلاً reza.mohammadi"
                    />
                  </label>
                  <label className="field">
                    <span>شماره موبایل *</span>
                    <input
                      type="tel"
                      dir="ltr"
                      value={mobile}
                      onChange={(e) => setMobile(e.target.value)}
                      placeholder="09120000005"
                    />
                  </label>
                  <MoreDetails defaultOpen={Boolean(email || department)}>
                    <label className="field">
                      <span>ایمیل (برای یادآوری سررسید؛ اختیاری)</span>
                      <input
                        type="email"
                        dir="ltr"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        placeholder="name@hospital.ir"
                      />
                    </label>
                    <label className="field">
                      <span>بخش (اختیاری)</span>
                      <input
                        type="text"
                        value={department}
                        onChange={(e) => setDepartment(e.target.value)}
                        placeholder="مثلاً ICU یا مهندسی پزشکی"
                      />
                    </label>
                  </MoreDetails>
                </>
              ),
            },
            {
              title: 'نقش و رمز موقت',
              hint: 'رمز اولیه موقت است و کاربر در اولین ورود باید آن را عوض کند.',
              content: (
                <>
                  <label className="field">
                    <span>نقش *</span>
                    <ComboBox
                      value={roleId}
                      onChange={setRoleId}
                      options={roles.map((role) => ({ value: String(role.id), label: role.name }))}
                      allowClear={false}
                      ariaLabel="نقش"
                    />
                  </label>
                  <label className="field">
                    <span>رمز موقت اولیه (حداقل ۶ کاراکتر؛ در اولین ورود عوض می‌شود) *</span>
                    <input
                      type="password"
                      dir="ltr"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      placeholder="رمز عبور"
                    />
                  </label>
                </>
              ),
            },
          ]}
        />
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
                    <th>کاربر</th>
                    <th>موبایل</th>
                    <th>ایمیل</th>
                    <th>بخش</th>
                    <th>نقش</th>
                    <th>وضعیت</th>
                    <th>عملیات</th>
                  </tr>
                </thead>
                <tbody>
                  {users.map((user) => (
                    <tr key={user.id}>
                      <td>
                        <div className="user-cell">
                          <span
                            className="avatar"
                            style={{ backgroundColor: avatarColor(user.id) }}
                          >
                            {initials(user.fullName)}
                          </span>
                          <span>
                            <span className="user-cell-name">{user.fullName}</span>
                            <br />
                            <span className="user-cell-sub" dir="ltr">
                              {user.username}
                            </span>
                          </span>
                        </div>
                      </td>
                      <td dir="ltr">{user.mobile}</td>
                      <td dir="ltr">{user.email ?? '—'}</td>
                      <td>{user.department ?? '—'}</td>
                      <td>{user.roleName ?? '—'}</td>
                      <td>
                        <StatusBadge
                          tone={activeTone(user.active)}
                          label={user.active ? 'فعال' : 'غیرفعال'}
                        />{' '}
                        {user.mustChangePassword && (
                          <StatusBadge
                            tone="warning"
                            icon="key"
                            label="رمز موقت — تغییر در ورود اول"
                          />
                        )}
                      </td>
                      <td>
                        <div className="row-actions">
                          <button
                            type="button"
                            className="btn-icon"
                            title="ویرایش"
                            aria-label={`ویرایش ${user.fullName}`}
                            onClick={() => openEdit(user)}
                          >
                            <Icon name="edit" />
                          </button>
                          <button
                            type="button"
                            className="btn-icon"
                            title="تغییر رمز"
                            aria-label={`تغییر رمز ${user.fullName}`}
                            onClick={() => openReset(user)}
                          >
                            <Icon name="key" />
                          </button>
                          <button
                            type="button"
                            className="btn-icon"
                            title={user.active ? 'غیرفعال کردن' : 'فعال کردن'}
                            aria-label={`${user.active ? 'غیرفعال کردن' : 'فعال کردن'} ${user.fullName}`}
                            onClick={() => void toggleActive(user)}
                          >
                            <Icon name="power" />
                          </button>
                          <button
                            type="button"
                            className="btn-icon btn-icon-danger"
                            title="حذف"
                            aria-label={`حذف ${user.fullName}`}
                            onClick={() => {
                              setDeleteTarget(user);
                              setModalError(null);
                            }}
                          >
                            <Icon name="trash" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}

      {editingUser && (
        <Modal title={`ویرایش کاربر — ${editingUser.fullName}`} onClose={() => setEditingUser(null)}>
          <FormWizard
            ariaLabel="فرم ویرایش کاربر"
            error={modalError}
            saving={modalSaving}
            savingLabel="در حال ذخیره…"
            submitLabel="ذخیره تغییرات"
            onCancel={() => setEditingUser(null)}
            validateStep={validateEditStep}
            onSubmit={handleEditSubmit}
            summary={[
              { label: 'نام و نام خانوادگی', value: editFullName },
              { label: 'نام کاربری', value: editUsername },
              { label: 'شماره موبایل', value: editMobile },
              { label: 'ایمیل', value: editEmail },
              { label: 'بخش', value: editDepartment },
              {
                label: 'نقش',
                value: roles.find((r) => String(r.id) === editRoleId)?.name ?? '',
              },
            ]}
            steps={[
              {
                title: 'مشخصات کاربر',
                hint: 'مشخصات فعلی پر شده است؛ فقط مورد لازم را عوض کنید.',
                content: (
                  <>
                    <label className="field">
                      <span>نام و نام خانوادگی *</span>
                      <input
                        type="text"
                        value={editFullName}
                        onChange={(e) => setEditFullName(e.target.value)}
                      />
                    </label>
                    <label className="field">
                      <span>نام کاربری (لاتین، حداقل ۳ کاراکتر) *</span>
                      <input
                        type="text"
                        dir="ltr"
                        value={editUsername}
                        onChange={(e) => setEditUsername(e.target.value)}
                      />
                    </label>
                    <label className="field">
                      <span>شماره موبایل *</span>
                      <input
                        type="tel"
                        dir="ltr"
                        value={editMobile}
                        onChange={(e) => setEditMobile(e.target.value)}
                      />
                    </label>
                    <MoreDetails defaultOpen={Boolean(editEmail || editDepartment)}>
                      <label className="field">
                        <span>ایمیل (برای یادآوری سررسید؛ اختیاری)</span>
                        <input
                          type="email"
                          dir="ltr"
                          value={editEmail}
                          onChange={(e) => setEditEmail(e.target.value)}
                          placeholder="name@hospital.ir"
                        />
                      </label>
                      <label className="field">
                        <span>بخش (اختیاری)</span>
                        <input
                          type="text"
                          value={editDepartment}
                          onChange={(e) => setEditDepartment(e.target.value)}
                          placeholder="مثلاً ICU یا مهندسی پزشکی"
                        />
                      </label>
                    </MoreDetails>
                  </>
                ),
              },
              {
                title: 'نقش کاربر',
                content: (
                  <label className="field">
                    <span>نقش *</span>
                    <ComboBox
                      value={editRoleId}
                      onChange={setEditRoleId}
                      options={roles.map((role) => ({ value: String(role.id), label: role.name }))}
                      allowClear={false}
                      ariaLabel="نقش"
                    />
                  </label>
                ),
              },
            ]}
          />
        </Modal>
      )}

      {resetUser && (
        <Modal title={`تغییر رمز عبور — ${resetUser.fullName}`} onClose={() => setResetUser(null)}>
          <form onSubmit={handleResetSubmit} className="form">
            <p className="modal-note">
              رمز قدیمی کاربر لازم نیست. این رمز موقت است: امن به «{resetUser.fullName}»
              برسانید؛ نشست‌های قبلی او باطل می‌شود و در اولین ورود مجبور به تغییر رمز است.
            </p>
            <label className="field">
              <span>رمز عبور جدید (حداقل ۶ کاراکتر)</span>
              <input
                type="password"
                dir="ltr"
                value={resetPassword}
                onChange={(e) => setResetPassword(e.target.value)}
                minLength={6}
                required
              />
            </label>
            <label className="field">
              <span>تکرار رمز عبور جدید</span>
              <input
                type="password"
                dir="ltr"
                value={resetConfirm}
                onChange={(e) => setResetConfirm(e.target.value)}
                minLength={6}
                required
              />
            </label>
            {modalError && <p className="form-error">{modalError}</p>}
            <button className="btn modal-action" type="submit" disabled={modalSaving}>
              {modalSaving ? 'در حال بازنشانی…' : 'بازنشانی رمز عبور'}
            </button>
          </form>
        </Modal>
      )}

      {deleteTarget && (
        <Modal title={`حذف کاربر — ${deleteTarget.fullName}`} onClose={() => setDeleteTarget(null)}>
          <p>
            آیا از حذف «{deleteTarget.fullName}» ({deleteTarget.username}) مطمئن هستید؟
          </p>
          <p className="modal-note">
            اگر این کاربر در سوابق (دستور کار، درخواست تعمیر یا تجهیز) استفاده شده باشد، حذف
            ممکن نیست و باید به‌جای آن غیرفعال شود.
          </p>
          {modalError && <p className="form-error">{modalError}</p>}
          <div className="row-actions">
            <button
              className="btn"
              type="button"
              onClick={() => void handleDeleteConfirm()}
              disabled={modalSaving}
            >
              {modalSaving ? 'در حال حذف…' : 'بله، حذف شود'}
            </button>
            <button
              className="btn btn-outline"
              type="button"
              onClick={() => setDeleteTarget(null)}
            >
              انصراف
            </button>
          </div>
        </Modal>
      )}
    </div>
  );
}
