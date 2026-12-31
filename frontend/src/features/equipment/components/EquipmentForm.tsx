import { useEffect, useMemo, useState } from 'react';
import {
  createEquipment,
  getEquipmentFormOptions,
  updateEquipment,
} from '@/features/equipment/api.ts';
import type {
  Equipment,
  EquipmentFormOptions,
  EquipmentStatus,
} from '@/features/equipment/types.ts';
import { EQUIPMENT_STATUS_LABELS } from '@/features/equipment/labels.ts';
import { showJalaliDate } from '@/shared/lib/format.ts';
import ComboBox from '@/shared/components/ComboBox.tsx';
import Modal from '@/shared/components/Modal.tsx';
import FormWizard, { MoreDetails } from '@/shared/components/FormWizard.tsx';

interface EquipmentFormProps {
  // null یعنی ثبت دستگاه جدید؛ وگرنه ویرایش همین دستگاه
  equipment: Equipment | null;
  onClose: () => void;
  onSaved: (saved: Equipment, mode: 'create' | 'edit') => void;
}

const CODE_PATTERN = /^[A-Za-z0-9][A-Za-z0-9_-]*$/;
// وضعیت‌های پیدا نشد، UTL و اسقاط از فرم دستی گذاشته نمی‌شوند؛
// گردش کار گام ۱۲ سابقه‌شان را نگه می‌دارد. وضعیت جاری دستگاهی که
// در یکی از آن‌هاست فقط برای نمایش در فهرست می‌ماند.
const MANUAL_STATUSES: EquipmentStatus[] = [
  'ACTIVE',
  'IN_REPAIR',
  'STOPPED',
  'RESERVED',
];

type FieldErrors = Partial<
  Record<'name' | 'categoryId' | 'code' | 'purchaseDate' | 'warrantyEnd', string>
>;

// مسیر کامل مکان از والدها: «ساختمان اصلی / طبقه ۲ / ICU»
function locationLabel(
  location: EquipmentFormOptions['locations'][number],
  byId: Map<number, EquipmentFormOptions['locations'][number]>,
): string {
  const parts = [location.name];
  let parentId = location.parentId;
  while (parentId != null) {
    const parent = byId.get(parentId);
    if (!parent) break;
    parts.unshift(parent.name);
    parentId = parent.parentId;
  }
  return parts.join(' / ');
}

// فرم ثبت و ویرایش دستگاه: کوتاه و مرحله‌ای (ظاهر ۳)، فارسی و راست‌چین.
// کد در ثبت اختیاری است و خالی ماندنش یعنی کد خودکار یکتا در بک‌اند ساخته شود.
export default function EquipmentForm({
  equipment,
  onClose,
  onSaved,
}: EquipmentFormProps) {
  const isEdit = equipment !== null;

  const [options, setOptions] = useState<EquipmentFormOptions | null>(null);
  const [optionsError, setOptionsError] = useState<string | null>(null);

  const [name, setName] = useState(equipment?.name ?? '');
  const [code, setCode] = useState(equipment?.code ?? '');
  const [categoryId, setCategoryId] = useState(
    equipment ? String(equipment.categoryId) : '',
  );
  const [manufacturerId, setManufacturerId] = useState(
    equipment?.manufacturerId != null ? String(equipment.manufacturerId) : '',
  );
  const [model, setModel] = useState(equipment?.model ?? '');
  const [serialNo, setSerialNo] = useState(equipment?.serialNo ?? '');
  const [udi, setUdi] = useState(equipment?.udi ?? '');
  const [locationId, setLocationId] = useState(
    equipment?.locationId != null ? String(equipment.locationId) : '',
  );
  const [responsibleUserId, setResponsibleUserId] = useState(
    equipment?.responsibleUserId != null
      ? String(equipment.responsibleUserId)
      : '',
  );
  const [status, setStatus] = useState<EquipmentStatus>(
    equipment?.status ?? 'ACTIVE',
  );
  const [purchaseDate, setPurchaseDate] = useState(equipment?.purchaseDate ?? '');
  const [warrantyEnd, setWarrantyEnd] = useState(equipment?.warrantyEnd ?? '');

  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  function loadOptions() {
    setOptionsError(null);
    getEquipmentFormOptions()
      .then(setOptions)
      .catch((err: unknown) => {
        setOptionsError(
          err instanceof Error
            ? err.message
            : 'خطایی در دریافت گزینه‌های فرم رخ داد.',
        );
      });
  }

  useEffect(loadOptions, []);

  const categoryOptions = useMemo(() => {
    if (!options) return [];
    const byId = new Map(options.categories.map((c) => [c.id, c]));
    return options.categories.map((c) => {
      const parent = c.parentId != null ? byId.get(c.parentId) : undefined;
      return {
        value: String(c.id),
        label: parent
          ? `${parent.name} / ${c.name} (${c.code})`
          : `${c.name} (${c.code})`,
      };
    });
  }, [options]);

  const manufacturerOptions = useMemo(
    () =>
      (options?.manufacturers ?? []).map((m) => ({
        value: String(m.id),
        label: m.country ? `${m.name} — ${m.country}` : m.name,
      })),
    [options],
  );

  const locationOptions = useMemo(() => {
    if (!options) return [];
    const byId = new Map(options.locations.map((l) => [l.id, l]));
    return options.locations.map((l) => ({
      value: String(l.id),
      label: locationLabel(l, byId),
    }));
  }, [options]);

  const userOptions = useMemo(
    () =>
      (options?.responsibleUsers ?? []).map((u) => ({
        value: String(u.id),
        label: u.roleName ? `${u.fullName} — ${u.roleName}` : u.fullName,
      })),
    [options],
  );

  function clearFieldError(field: keyof FieldErrors) {
    setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
  }

  // اعتبارسنجی همان مرحله پیش از رفتن به بعد؛ پیام فارسی برمی‌گردد.
  function validateStep(step: number): string | null {
    const errors: FieldErrors = { ...fieldErrors };
    let message: string | null = null;
    if (step === 0) {
      if (!name.trim()) errors.name = 'نام دستگاه الزامی است.';
      else errors.name = undefined;
      if (!categoryId) errors.categoryId = 'دسته‌بندی دستگاه را انتخاب کنید.';
      else errors.categoryId = undefined;
      const trimmedCode = code.trim();
      if (isEdit && !trimmedCode) errors.code = 'کد دستگاه الزامی است.';
      else if (trimmedCode && !CODE_PATTERN.test(trimmedCode))
        errors.code =
          'کد فقط می‌تواند شامل حروف و عدد لاتین، خط تیره و زیرخط باشد و نباید فاصله داشته باشد.';
      else errors.code = undefined;
      message = errors.name ?? errors.categoryId ?? errors.code ?? null;
    }
    if (step === 2) {
      const today = new Date().toISOString().slice(0, 10);
      if (purchaseDate && purchaseDate > today)
        errors.purchaseDate = 'تاریخ خرید نمی‌تواند در آینده باشد.';
      else errors.purchaseDate = undefined;
      if (purchaseDate && warrantyEnd && warrantyEnd < purchaseDate)
        errors.warrantyEnd = 'پایان گارانتی نمی‌تواند قبل از تاریخ خرید باشد.';
      else errors.warrantyEnd = undefined;
      message = errors.purchaseDate ?? errors.warrantyEnd ?? null;
    }
    setFieldErrors(errors);
    return message;
  }

  function optionLabel(
    optionsList: { value: string; label: string }[],
    value: string,
  ): string {
    return optionsList.find((o) => o.value === value)?.label ?? '';
  }

  async function handleSubmit() {
    setFormError(null);
    setSaving(true);
    const data = {
      code: code.trim() || undefined,
      name: name.trim(),
      categoryId: Number(categoryId),
      manufacturerId: manufacturerId ? Number(manufacturerId) : null,
      model: model.trim() || null,
      serialNo: serialNo.trim() || null,
      udi: udi.trim() || null,
      locationId: locationId ? Number(locationId) : null,
      responsibleUserId: responsibleUserId ? Number(responsibleUserId) : null,
      status,
      purchaseDate: purchaseDate || null,
      warrantyEnd: warrantyEnd || null,
    };
    try {
      const saved = isEdit
        ? await updateEquipment(equipment.id, data)
        : await createEquipment(data);
      onSaved(saved, isEdit ? 'edit' : 'create');
    } catch (err) {
      setFormError(
        err instanceof Error
          ? err.message
          : 'خطایی در ذخیره دستگاه رخ داد؛ دوباره تلاش کنید.',
      );
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal
      title={isEdit ? `ویرایش دستگاه — ${equipment.name}` : 'ثبت دستگاه جدید'}
      onClose={onClose}
      wide
    >
      {!options && !optionsError && (
        <p className="loading">در حال دریافت گزینه‌های فرم…</p>
      )}

      {optionsError && (
        <div className="error-box">
          <p>{optionsError}</p>
          <button type="button" className="btn" onClick={loadOptions}>
            تلاش دوباره
          </button>
        </div>
      )}

      {options && (
        <FormWizard
          ariaLabel={isEdit ? 'فرم ویرایش دستگاه' : 'فرم ثبت دستگاه جدید'}
          error={formError}
          saving={saving}
          savingLabel="در حال ذخیره…"
          submitLabel={isEdit ? 'ذخیره تغییرات' : 'ثبت دستگاه'}
          onCancel={onClose}
          validateStep={validateStep}
          onSubmit={handleSubmit}
          summary={[
            { label: 'نام دستگاه', value: name },
            { label: 'دسته‌بندی', value: optionLabel(categoryOptions, categoryId) },
            {
              label: 'کد دستگاه',
              value: code.trim() || (isEdit ? '' : 'کد خودکار ساخته می‌شود'),
            },
            { label: 'سازنده', value: optionLabel(manufacturerOptions, manufacturerId) },
            { label: 'مدل', value: model },
            { label: 'شماره سریال', value: serialNo },
            { label: 'UDI', value: udi },
            { label: 'محل استقرار', value: optionLabel(locationOptions, locationId) },
            { label: 'مسئول دستگاه', value: optionLabel(userOptions, responsibleUserId) },
            { label: 'وضعیت', value: EQUIPMENT_STATUS_LABELS[status] },
            {
              label: 'تاریخ خرید',
              value: purchaseDate ? showJalaliDate(purchaseDate) : '',
            },
            {
              label: 'پایان گارانتی',
              value: warrantyEnd ? showJalaliDate(warrantyEnd) : '',
            },
          ]}
          steps={[
            {
              title: 'مشخصات اصلی',
              hint: 'فقط نام و دسته‌بندی الزامی است؛ کد اگر خالی بماند خودکار ساخته می‌شود.',
              content: (
                <>
                  <label className={`field form-span${fieldErrors.name ? ' has-error' : ''}`}>
                    <span>
                      نام دستگاه <span className="required-mark">*</span>
                    </span>
                    <input
                      type="text"
                      value={name}
                      maxLength={300}
                      placeholder="مثلاً ونتیلاتور ICU"
                      onChange={(e) => {
                        setName(e.target.value);
                        clearFieldError('name');
                      }}
                    />
                    {fieldErrors.name && (
                      <span className="field-error">{fieldErrors.name}</span>
                    )}
                  </label>

                  <div className={`field${fieldErrors.categoryId ? ' has-error' : ''}`}>
                    <span>
                      دسته‌بندی <span className="required-mark">*</span>
                    </span>
                    <ComboBox
                      value={categoryId}
                      onChange={(value) => {
                        setCategoryId(value);
                        clearFieldError('categoryId');
                      }}
                      options={categoryOptions}
                      placeholder="دسته را انتخاب کنید…"
                      ariaLabel="دسته‌بندی دستگاه"
                    />
                    {fieldErrors.categoryId && (
                      <span className="field-error">{fieldErrors.categoryId}</span>
                    )}
                  </div>

                  <label className={`field${fieldErrors.code ? ' has-error' : ''}`}>
                    <span>
                      کد دستگاه{isEdit && <span className="required-mark"> *</span>}
                    </span>
                    <input
                      type="text"
                      dir="ltr"
                      value={code}
                      maxLength={50}
                      placeholder={isEdit ? '' : 'خالی = کد خودکار'}
                      onChange={(e) => {
                        setCode(e.target.value);
                        clearFieldError('code');
                      }}
                    />
                    {fieldErrors.code ? (
                      <span className="field-error">{fieldErrors.code}</span>
                    ) : (
                      <span className="field-hint">
                        {isEdit
                          ? 'تکراری بودن کد با دستگاه‌های دیگر بررسی می‌شود.'
                          : 'اگر خالی بماند، کد خودکار یکتا ساخته می‌شود.'}
                      </span>
                    )}
                  </label>
                </>
              ),
            },
            {
              title: 'سازنده و شناسه',
              hint: 'همه این مرحله اختیاری است؛ هرچه را می‌دانید وارد کنید.',
              content: (
                <>
                  <div className="field">
                    <span>سازنده</span>
                    <ComboBox
                      value={manufacturerId}
                      onChange={setManufacturerId}
                      options={manufacturerOptions}
                      placeholder="سازنده را انتخاب کنید…"
                      ariaLabel="سازنده دستگاه"
                    />
                  </div>

                  <label className="field">
                    <span>مدل</span>
                    <input
                      type="text"
                      value={model}
                      maxLength={200}
                      placeholder="مثلاً Hamilton C1"
                      onChange={(e) => setModel(e.target.value)}
                    />
                  </label>

                  <label className="field">
                    <span>شماره سریال</span>
                    <input
                      type="text"
                      dir="ltr"
                      value={serialNo}
                      maxLength={200}
                      placeholder="سریال یکتای دستگاه"
                      onChange={(e) => setSerialNo(e.target.value)}
                    />
                    <span className="field-hint">اگر پر شود، نباید تکراری باشد.</span>
                  </label>

                  <MoreDetails defaultOpen={Boolean(udi)}>
                    <label className="field">
                      <span>UDI</span>
                      <input
                        type="text"
                        dir="ltr"
                        value={udi}
                        maxLength={200}
                        placeholder="شناسه یکتای وسیله پزشکی"
                        onChange={(e) => setUdi(e.target.value)}
                      />
                    </label>
                  </MoreDetails>
                </>
              ),
            },
            {
              title: 'محل، مسئول و وضعیت',
              hint: 'محل استقرار و مسئول دستگاه را مشخص کنید؛ تاریخ‌ها در «جزئیات بیشتر» است.',
              content: (
                <>
                  <div className="field">
                    <span>محل استقرار</span>
                    <ComboBox
                      value={locationId}
                      onChange={setLocationId}
                      options={locationOptions}
                      placeholder="بخش یا مکان را انتخاب کنید…"
                      ariaLabel="محل استقرار دستگاه"
                    />
                  </div>

                  <div className="field">
                    <span>مسئول دستگاه</span>
                    <ComboBox
                      value={responsibleUserId}
                      onChange={setResponsibleUserId}
                      options={userOptions}
                      placeholder="کاربر مسئول را انتخاب کنید…"
                      ariaLabel="مسئول دستگاه"
                    />
                  </div>

                  <label className="field">
                    <span>وضعیت</span>
                    <select
                      value={status}
                      onChange={(e) => setStatus(e.target.value as EquipmentStatus)}
                    >
                      {(MANUAL_STATUSES.includes(status)
                        ? MANUAL_STATUSES
                        : [status, ...MANUAL_STATUSES]
                      ).map((s) => (
                        <option key={s} value={s}>
                          {EQUIPMENT_STATUS_LABELS[s]}
                        </option>
                      ))}
                    </select>
                  </label>

                  <MoreDetails defaultOpen={Boolean(purchaseDate || warrantyEnd)}>
                    <label
                      className={`field${fieldErrors.purchaseDate ? ' has-error' : ''}`}
                    >
                      <span>تاریخ خرید</span>
                      <input
                        type="date"
                        value={purchaseDate}
                        onChange={(e) => {
                          setPurchaseDate(e.target.value);
                          clearFieldError('purchaseDate');
                          clearFieldError('warrantyEnd');
                        }}
                      />
                      {fieldErrors.purchaseDate ? (
                        <span className="field-error">{fieldErrors.purchaseDate}</span>
                      ) : (
                        purchaseDate && (
                          <span className="field-hint">{showJalaliDate(purchaseDate)}</span>
                        )
                      )}
                    </label>

                    <label
                      className={`field${fieldErrors.warrantyEnd ? ' has-error' : ''}`}
                    >
                      <span>پایان گارانتی</span>
                      <input
                        type="date"
                        value={warrantyEnd}
                        onChange={(e) => {
                          setWarrantyEnd(e.target.value);
                          clearFieldError('warrantyEnd');
                        }}
                      />
                      {fieldErrors.warrantyEnd ? (
                        <span className="field-error">{fieldErrors.warrantyEnd}</span>
                      ) : (
                        warrantyEnd && (
                          <span className="field-hint">{showJalaliDate(warrantyEnd)}</span>
                        )
                      )}
                    </label>
                  </MoreDetails>
                </>
              ),
            },
          ]}
        />
      )}
    </Modal>
  );
}
