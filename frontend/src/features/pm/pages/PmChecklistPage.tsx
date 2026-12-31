import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { getEquipmentFormOptions, listEquipment } from '@/features/equipment/api.ts';
import {
  createPmChecklistTemplate,
  deactivatePmChecklistTemplate,
  listPmChecklistTemplates,
  listPmChecklistTemplatesForEquipment,
  startPmChecklistExecution,
  updatePmChecklistTemplate,
} from '@/features/pm/api.ts';
import { uploadAttachment } from '@/shared/api/attachments.ts';
import type { Equipment, EquipmentFormOptions } from '@/features/equipment/types.ts';
import type {
  PmChecklistExecution,
  PmChecklistTemplate,
  PmStepResultType,
} from '@/features/pm/types.ts';
import { PM_STEP_RESULT_TYPE_LABELS, showAllowedRange } from '@/features/pm/labels.ts';
import { toFaDigits } from '@/shared/lib/format.ts';
import PmChecklistRunner, { PmPhoto } from '@/features/pm/components/PmChecklistRunner.tsx';

interface StepForm {
  id: number | null;
  title: string;
  description: string;
  resultType: PmStepResultType;
  unit: string;
  minValue: string;
  maxValue: string;
  photoRequired: boolean;
  guidePhotoIds: number[];
}

const emptyStep = (): StepForm => ({
  id: null,
  title: '',
  description: '',
  resultType: 'PASS_FAIL',
  unit: '',
  minValue: '',
  maxValue: '',
  photoRequired: false,
  guidePhotoIds: [],
});

/**
 * چک‌لیست PM تصویری مرحله‌ای (گام ۷): قالب برای دسته/مدل دستگاه با
 * مرحله‌های انجام شد/نشد، اندازه‌گیری با محدوده مجاز و متن و عکس راهنمای
 * هر مرحله؛ و شروع اجرای مستقل روی یک دستگاه. اجرای روی دستور کار PM از
 * داخل همان دستور کار هم انجام می‌شود.
 */
export default function PmChecklistPage({
  canManageTemplates,
  onOpenWorkOrder,
}: {
  canManageTemplates: boolean;
  onOpenWorkOrder: (id: number) => void;
}) {
  const [templates, setTemplates] = useState<PmChecklistTemplate[]>([]);
  const [equipment, setEquipment] = useState<Equipment[]>([]);
  const [options, setOptions] = useState<EquipmentFormOptions | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  // شروع اجرای مستقل
  const [equipmentId, setEquipmentId] = useState('');
  const [equipmentTemplates, setEquipmentTemplates] = useState<
    PmChecklistTemplate[]
  >([]);
  const [templateId, setTemplateId] = useState('');
  const [execution, setExecution] = useState<PmChecklistExecution | null>(null);

  // فرم قالب
  const [editingId, setEditingId] = useState<number | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [name, setName] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [model, setModel] = useState('');
  const [description, setDescription] = useState('');
  const [active, setActive] = useState(true);
  const [steps, setSteps] = useState<StepForm[]>([emptyStep()]);

  function load() {
    setLoading(true);
    Promise.all([
      listPmChecklistTemplates(),
      listEquipment(),
      getEquipmentFormOptions(),
    ])
      .then(([temps, eqs, opts]) => {
        setTemplates(temps);
        setEquipment(eqs);
        setOptions(opts);
      })
      .catch((err: unknown) =>
        setError(
          err instanceof Error ? err.message : 'دریافت قالب‌های چک‌لیست PM انجام نشد.',
        ),
      )
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  useEffect(() => {
    if (!equipmentId) {
      setEquipmentTemplates([]);
      setTemplateId('');
      return;
    }
    listPmChecklistTemplatesForEquipment(Number(equipmentId))
      .then((temps) => {
        setEquipmentTemplates(temps);
        setTemplateId(temps.length > 0 ? String(temps[0].id) : '');
      })
      .catch(() => setEquipmentTemplates([]));
  }, [equipmentId]);

  async function handleStart() {
    if (!equipmentId || !templateId) return;
    setSaving(true);
    setError(null);
    try {
      setExecution(
        await startPmChecklistExecution({
          templateId: Number(templateId),
          equipmentId: Number(equipmentId),
        }),
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'شروع چک‌لیست انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  function openCreateForm() {
    setEditingId(null);
    setName('');
    setCategoryId('');
    setModel('');
    setDescription('');
    setActive(true);
    setSteps([emptyStep()]);
    setShowForm(true);
  }

  function openEditForm(template: PmChecklistTemplate) {
    setEditingId(template.id);
    setName(template.name);
    setCategoryId(template.categoryId ? String(template.categoryId) : '');
    setModel(template.model ?? '');
    setDescription(template.description ?? '');
    setActive(template.active);
    setSteps(
      template.steps.map((s) => ({
        id: s.id,
        title: s.title,
        description: s.description ?? '',
        resultType: s.resultType,
        unit: s.unit ?? '',
        minValue: s.minValue != null ? String(s.minValue) : '',
        maxValue: s.maxValue != null ? String(s.maxValue) : '',
        photoRequired: s.photoRequired,
        guidePhotoIds: s.guidePhotoIds,
      })),
    );
    setShowForm(true);
  }

  function setStep(index: number, patch: Partial<StepForm>) {
    setSteps((prev) =>
      prev.map((s, i) => (i === index ? { ...s, ...patch } : s)),
    );
  }

  function moveStep(index: number, delta: number) {
    setSteps((prev) => {
      const next = [...prev];
      const target = index + delta;
      if (target < 0 || target >= next.length) return prev;
      [next[index], next[target]] = [next[target], next[index]];
      return next;
    });
  }

  async function handleSaveTemplate(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const data = {
        name,
        categoryId: categoryId ? Number(categoryId) : null,
        model: model || null,
        description: description || null,
        active,
        steps: steps.map((s) => ({
          id: s.id,
          title: s.title,
          description: s.description || null,
          resultType: s.resultType,
          unit: s.resultType === 'MEASUREMENT' ? s.unit || null : null,
          minValue:
            s.resultType === 'MEASUREMENT' && s.minValue.trim() !== ''
              ? Number(s.minValue)
              : null,
          maxValue:
            s.resultType === 'MEASUREMENT' && s.maxValue.trim() !== ''
              ? Number(s.maxValue)
              : null,
          photoRequired: s.photoRequired,
        })),
      };
      const saved =
        editingId === null
          ? await createPmChecklistTemplate(data)
          : await updatePmChecklistTemplate(editingId, data);
      setNotice(
        `قالب «${saved.name}» ذخیره شد؛ حالا برای هر مرحله می‌توانید عکس راهنما بگذارید.`,
      );
      // فرم روی همان قالب ذخیره‌شده باز بماند تا عکس راهنما آپلود شود.
      openEditForm(saved);
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ذخیره قالب انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  async function handleGuidePhoto(index: number, file: File | null) {
    const step = steps[index];
    if (!file || step.id === null) return;
    setSaving(true);
    setError(null);
    try {
      const uploaded = await uploadAttachment(
        'PM_TEMPLATE_STEP',
        step.id,
        'PM_GUIDE_PHOTO',
        `عکس راهنمای مرحله «${step.title}»`,
        '',
        file,
      );
      setStep(index, { guidePhotoIds: [...step.guidePhotoIds, uploaded.id] });
      setNotice(`عکس راهنمای مرحله «${step.title}» ثبت شد.`);
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'آپلود عکس راهنما انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  async function handleDeactivate(template: PmChecklistTemplate) {
    if (
      !window.confirm(
        `قالب «${template.name}» غیرفعال شود؟ سابقه اجراهای قبلی می‌ماند.`,
      )
    ) {
      return;
    }
    setSaving(true);
    setError(null);
    try {
      await deactivatePmChecklistTemplate(template.id);
      setNotice(`قالب «${template.name}» غیرفعال شد.`);
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'غیرفعال‌کردن قالب انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div>
      <h1 className="page-title">چک‌لیست PM تصویری</h1>
      <p className="page-subtitle">
        قالب مرحله‌ای برای دسته/مدل دستگاه با عکس راهنما؛ تکنسین هنگام سرویس
        دوره‌ای مرحله‌به‌مرحله نتیجه و عکس ثبت می‌کند و مرحله ناموفق یا خارج
        از محدوده هشدار و دستور کار اصلاحی می‌گیرد.
      </p>

      {notice && <p className="form-success">{notice}</p>}
      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}
      {loading && <p className="loading">در حال دریافت قالب‌های چک‌لیست PM…</p>}

      <section className="detail-section">
        <h2>شروع اجرای چک‌لیست روی دستگاه</h2>
        <div className="form form-grid">
          <label className="field">
            <span>دستگاه</span>
            <select
              value={equipmentId}
              onChange={(e) => setEquipmentId(e.target.value)}
            >
              <option value="">انتخاب کنید</option>
              {equipment.map((e) => (
                <option key={e.id} value={e.id}>
                  {e.name} ({e.code}){e.model ? ` — ${e.model}` : ''}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>قالب متناسب دسته/مدل</span>
            <select
              value={templateId}
              onChange={(e) => setTemplateId(e.target.value)}
              disabled={!equipmentId}
            >
              {equipmentTemplates.length === 0 && (
                <option value="">
                  {equipmentId
                    ? 'قالب فعالی برای این دستگاه نیست'
                    : 'اول دستگاه را انتخاب کنید'}
                </option>
              )}
              {equipmentTemplates.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name}
                </option>
              ))}
            </select>
          </label>
          <div className="field">
            <span>&nbsp;</span>
            <button
              type="button"
              className="btn"
              disabled={saving || !equipmentId || !templateId}
              onClick={() => void handleStart()}
            >
              {saving ? 'در حال شروع…' : 'شروع اجرا'}
            </button>
          </div>
        </div>
        {execution && (
          <PmChecklistRunner
            execution={execution}
            onChange={setExecution}
            onOpenWorkOrder={onOpenWorkOrder}
          />
        )}
      </section>

      <section className="detail-section">
        <h2>قالب‌های چک‌لیست PM ({toFaDigits(templates.length)})</h2>
        {canManageTemplates && !showForm && (
          <p>
            <button type="button" className="btn" onClick={openCreateForm}>
              ساخت قالب تازه
            </button>
          </p>
        )}
        {!loading && templates.length === 0 && (
          <p className="empty-state">هنوز قالب چک‌لیست PM ساخته نشده است.</p>
        )}
        {templates.map((template) => (
          <article key={template.id} className="pm-template-card">
            <div className="pm-runner-head">
              <div>
                <strong>{template.name}</strong>
                <div className="pm-runner-meta">
                  {template.categoryName && `دسته: ${template.categoryName}`}
                  {template.model && ` · مدل: ${template.model}`}
                  {` · ${toFaDigits(template.steps.length)} مرحله`}
                  {!template.active && ' · غیرفعال'}
                </div>
                {template.description && <p>{template.description}</p>}
              </div>
              {template.canManage && (
                <div className="pm-step-actions">
                  <button
                    type="button"
                    className="btn btn-outline btn-small"
                    onClick={() => openEditForm(template)}
                  >
                    ویرایش و عکس راهنما
                  </button>
                  {template.active && (
                    <button
                      type="button"
                      className="btn btn-outline btn-small"
                      disabled={saving}
                      onClick={() => void handleDeactivate(template)}
                    >
                      غیرفعال‌کردن
                    </button>
                  )}
                </div>
              )}
            </div>
            <ol className="pm-history-steps">
              {template.steps.map((step) => (
                <li key={step.id}>
                  <div>
                    <strong>{step.title}</strong> —{' '}
                    {PM_STEP_RESULT_TYPE_LABELS[step.resultType]}
                    {step.resultType === 'MEASUREMENT' &&
                      ` (${showAllowedRange(step)})`}
                    {step.photoRequired && ' · عکس نتیجه الزامی'}
                    {step.description && <div>{step.description}</div>}
                  </div>
                  {step.guidePhotoIds.length > 0 && (
                    <div className="pm-photo-row">
                      {step.guidePhotoIds.map((id) => (
                        <figure key={id} className="pm-photo-figure">
                          <PmPhoto
                            id={id}
                            alt={`عکس راهنمای مرحله ${step.title}`}
                          />
                          <figcaption>عکس راهنما</figcaption>
                        </figure>
                      ))}
                    </div>
                  )}
                </li>
              ))}
            </ol>
          </article>
        ))}
      </section>

      {canManageTemplates && showForm && (
        <section className="detail-section form-section">
          <h2>{editingId === null ? 'ساخت قالب چک‌لیست PM' : 'ویرایش قالب چک‌لیست PM'}</h2>
          <form onSubmit={handleSaveTemplate} className="form form-grid">
            <label className="field">
              <span>نام قالب</span>
              <input
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="مثلاً چک‌لیست PM ونتیلاتور"
                required
              />
            </label>
            <label className="field">
              <span>دسته دستگاه</span>
              <select
                value={categoryId}
                onChange={(e) => setCategoryId(e.target.value)}
              >
                <option value="">انتخاب کنید</option>
                {(options?.categories ?? []).map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name} ({c.code})
                  </option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>مدل خاص (اختیاری؛ خالی یعنی همه مدل‌های دسته)</span>
              <input
                type="text"
                value={model}
                onChange={(e) => setModel(e.target.value)}
                placeholder="مثلاً Hamilton C1"
              />
            </label>
            <label className="field">
              <span>فعال است</span>
              <select
                value={active ? 'yes' : 'no'}
                onChange={(e) => setActive(e.target.value === 'yes')}
              >
                <option value="yes">بله</option>
                <option value="no">خیر</option>
              </select>
            </label>
            <label className="field form-span">
              <span>توضیح قالب</span>
              <textarea
                rows={2}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="شرایط اجرای سرویس دوره‌ای"
              />
            </label>

            {steps.map((step, index) => (
              <fieldset key={index} className="pm-step-form form-span">
                <legend>مرحله {toFaDigits(index + 1)}</legend>
                <div className="form form-grid">
                  <label className="field">
                    <span>عنوان مرحله</span>
                    <input
                      type="text"
                      value={step.title}
                      onChange={(e) => setStep(index, { title: e.target.value })}
                      required
                    />
                  </label>
                  <label className="field">
                    <span>نوع نتیجه</span>
                    <select
                      value={step.resultType}
                      onChange={(e) =>
                        setStep(index, {
                          resultType: e.target.value as PmStepResultType,
                        })
                      }
                    >
                      <option value="PASS_FAIL">انجام شد / نشد</option>
                      <option value="MEASUREMENT">
                        عدد اندازه‌گیری با محدوده مجاز
                      </option>
                      <option value="TEXT">متن مشاهده</option>
                    </select>
                  </label>
                  {step.resultType === 'MEASUREMENT' && (
                    <>
                      <label className="field">
                        <span>واحد اندازه‌گیری</span>
                        <input
                          type="text"
                          value={step.unit}
                          onChange={(e) => setStep(index, { unit: e.target.value })}
                          placeholder="مثلاً ml یا mmHg"
                          required
                        />
                      </label>
                      <label className="field">
                        <span>حداقل مجاز</span>
                        <input
                          type="number"
                          dir="ltr"
                          step="any"
                          value={step.minValue}
                          onChange={(e) =>
                            setStep(index, { minValue: e.target.value })
                          }
                        />
                      </label>
                      <label className="field">
                        <span>حداکثر مجاز</span>
                        <input
                          type="number"
                          dir="ltr"
                          step="any"
                          value={step.maxValue}
                          onChange={(e) =>
                            setStep(index, { maxValue: e.target.value })
                          }
                        />
                      </label>
                    </>
                  )}
                  <label className="field">
                    <span>عکس نتیجه الزامی است</span>
                    <select
                      value={step.photoRequired ? 'yes' : 'no'}
                      onChange={(e) =>
                        setStep(index, { photoRequired: e.target.value === 'yes' })
                      }
                    >
                      <option value="no">خیر</option>
                      <option value="yes">بله</option>
                    </select>
                  </label>
                  <label className="field form-span">
                    <span>توضیح مرحله (راهنمای تکنسین)</span>
                    <textarea
                      rows={2}
                      value={step.description}
                      onChange={(e) =>
                        setStep(index, { description: e.target.value })
                      }
                    />
                  </label>
                </div>
                {step.guidePhotoIds.length > 0 && (
                  <div className="pm-photo-row">
                    {step.guidePhotoIds.map((id) => (
                      <figure key={id} className="pm-photo-figure">
                        <PmPhoto id={id} alt={`عکس راهنمای مرحله ${step.title}`} />
                        <figcaption>عکس راهنما</figcaption>
                      </figure>
                    ))}
                  </div>
                )}
                <div className="pm-step-actions">
                  {step.id !== null ? (
                    <label className="btn btn-outline btn-small pm-photo-upload">
                      افزودن عکس راهنما
                      <input
                        type="file"
                        accept="image/*"
                        hidden
                        disabled={saving}
                        onChange={(e) => {
                          void handleGuidePhoto(index, e.target.files?.[0] ?? null);
                          e.target.value = '';
                        }}
                      />
                    </label>
                  ) : (
                    <span className="form-note">
                      عکس راهنما بعد از ذخیره قالب برای این مرحله گذاشته می‌شود.
                    </span>
                  )}
                  <button
                    type="button"
                    className="btn btn-outline btn-small"
                    disabled={index === 0}
                    onClick={() => moveStep(index, -1)}
                  >
                    بالا
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline btn-small"
                    disabled={index === steps.length - 1}
                    onClick={() => moveStep(index, 1)}
                  >
                    پایین
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline btn-small"
                    disabled={steps.length === 1}
                    onClick={() =>
                      setSteps((prev) => prev.filter((_, i) => i !== index))
                    }
                  >
                    حذف مرحله
                  </button>
                </div>
              </fieldset>
            ))}

            <div className="form-span pm-step-actions">
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setSteps((prev) => [...prev, emptyStep()])}
              >
                افزودن مرحله
              </button>
              <button type="submit" className="btn" disabled={saving}>
                {saving ? 'در حال ذخیره…' : 'ذخیره قالب'}
              </button>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setShowForm(false)}
              >
                بستن فرم
              </button>
            </div>
          </form>
        </section>
      )}
    </div>
  );
}
