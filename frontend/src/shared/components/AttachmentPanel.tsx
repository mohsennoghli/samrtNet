import { useCallback, useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import {
  attachmentPreviewUrl,
  deleteAttachment,
  downloadAttachment,
  listAttachments,
  uploadAttachment,
} from '@/shared/api/attachments.ts';
import { isNetworkError } from '@/shared/api/client.ts';
import {
  QUEUE_CHANGED_EVENT,
  enqueueOperation,
  listQueue,
} from '@/shared/lib/offline.ts';
import type { QueuedOperation } from '@/shared/lib/offline.ts';
import type {
  AttachmentDocType,
  AttachmentItem,
  AttachmentListing,
  AttachmentOwnerType,
} from '@/features/equipment/types.ts';
import { ATTACHMENT_DOC_TYPE_LABELS } from '@/features/equipment/labels.ts';
import { showFileSize, showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';
import Modal from '@/shared/components/Modal.tsx';

// نوع سندهای پیشنهادی برای هر مالک؛ بک‌اند همه نوع‌ها را می‌پذیرد.
const DOC_TYPES_BY_OWNER: Record<AttachmentOwnerType, AttachmentDocType[]> = {
  EQUIPMENT: [
    'EQUIPMENT_PHOTO',
    'MANUAL',
    'WARRANTY',
    'INVOICE',
    'CERTIFICATE',
    'CONTRACT',
    'MINUTES',
    'OTHER',
  ],
  WORK_ORDER: [
    'BEFORE_PHOTO',
    'AFTER_PHOTO',
    'WORK_PHOTO',
    'SERVICE_REPORT',
    'MINUTES',
    'INVOICE',
    'OTHER',
  ],
  PM_TEMPLATE_STEP: ['PM_GUIDE_PHOTO'],
  PM_EXECUTION_STEP: ['PM_RESULT_PHOTO'],
};

const ACCEPT =
  '.jpg,.jpeg,.png,.webp,.gif,.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,image/*,application/pdf';

function extensionOf(name: string): string {
  const dot = name.lastIndexOf('.');
  return dot >= 0 ? name.slice(dot + 1).toLowerCase() : '';
}

/**
 * عکس و سند دستگاه یا دستور کار: آپلود با نوع سند و توضیح، پیش‌نمایش عکس،
 * دانلود سند و حذف با تأیید (فقط نقش مجاز؛ دسترسی را سرور مشخص می‌کند).
 */
export default function AttachmentPanel({
  ownerType,
  ownerId,
  ownerLabel,
}: {
  ownerType: AttachmentOwnerType;
  ownerId: number;
  /** شماره دستور کار برای پیام‌های صف آفلاین عکس. */
  ownerLabel?: string;
}) {
  const [listing, setListing] = useState<AttachmentListing | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);
  const [previews, setPreviews] = useState<Record<number, string>>({});
  const [lightbox, setLightbox] = useState<AttachmentItem | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<AttachmentItem | null>(null);
  const [deleting, setDeleting] = useState(false);
  // عکس‌های دستور کار که آفلاین روی گوشی مانده‌اند (گام ۵)
  const [queuedPhotos, setQueuedPhotos] = useState<QueuedOperation[]>([]);

  const [docType, setDocType] = useState<AttachmentDocType>(
    DOC_TYPES_BY_OWNER[ownerType][0],
  );
  const [description, setDescription] = useState('');
  const [expiryDate, setExpiryDate] = useState('');
  const fileRef = useRef<HTMLInputElement>(null);

  const load = useCallback(() => {
    setLoading(true);
    setError(null);
    listAttachments(ownerType, ownerId)
      .then(setListing)
      .catch((err: unknown) => {
        setError(
          err instanceof Error ? err.message : 'خطایی در دریافت عکس‌ها و اسناد رخ داد.',
        );
      })
      .finally(() => setLoading(false));
  }, [ownerType, ownerId]);

  useEffect(load, [load]);

  useEffect(() => {
    if (ownerType !== 'WORK_ORDER') return;
    const refresh = () => {
      listQueue().then((q) =>
        setQueuedPhotos(
          q.filter((o) => o.kind === 'PHOTO' && o.workOrderId === ownerId),
        ),
      );
    };
    refresh();
    window.addEventListener(QUEUE_CHANGED_EVENT, refresh);
    return () => window.removeEventListener(QUEUE_CHANGED_EVENT, refresh);
  }, [ownerType, ownerId]);

  // پیش‌نمایش عکس‌ها با توکن خوانده می‌شود؛ نشانی‌های موقت بعداً آزاد می‌شوند.
  useEffect(() => {
    if (!listing) return;
    let cancelled = false;
    const urls: string[] = [];
    const images = listing.items.filter((item) => item.image);
    Promise.all(
      images.map(async (item) => {
        try {
          const url = await attachmentPreviewUrl(item.id);
          urls.push(url);
          return [item.id, url] as const;
        } catch {
          return null;
        }
      }),
    ).then((pairs) => {
      if (cancelled) return;
      const map: Record<number, string> = {};
      for (const pair of pairs) {
        if (pair) map[pair[0]] = pair[1];
      }
      setPreviews(map);
    });
    return () => {
      cancelled = true;
      urls.forEach((url) => URL.revokeObjectURL(url));
    };
  }, [listing]);

  async function handleUpload(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setNotice(null);
    const file = fileRef.current?.files?.[0];
    if (!file) {
      setFormError('اول یک عکس یا سند انتخاب کنید.');
      return;
    }
    if (listing && file.size > listing.maxSizeBytes) {
      setFormError(
        `حجم فایل بیشتر از سقف مجاز است؛ حداکثر حجم هر فایل ${showFileSize(listing.maxSizeBytes)} است.`,
      );
      return;
    }
    if (listing && !listing.allowedExtensions.includes(extensionOf(file.name))) {
      setFormError(
        'نوع فایل مجاز نیست؛ فقط عکس (jpg، png، webp، gif) و سند (pdf، doc، docx، xls، xlsx، ppt، pptx، txt، csv) می‌توانید بارگذاری کنید.',
      );
      return;
    }
    // آفلاین: عکس دستور کار روی گوشی می‌ماند و با برگشت اتصال آپلود می‌شود.
    if (ownerType === 'WORK_ORDER' && !navigator.onLine) {
      await enqueueOperation({
        kind: 'PHOTO',
        workOrderId: ownerId,
        woNo: ownerLabel ?? String(ownerId),
        photo: { blob: file, name: file.name, docType, description: description.trim() },
      });
      setNotice(
        `«${file.name}» روی گوشی ذخیره شد و با برگشت اتصال خودکار آپلود می‌شود.`,
      );
      setDescription('');
      setExpiryDate('');
      if (fileRef.current) fileRef.current.value = '';
      return;
    }
    setUploading(true);
    try {
      const saved = await uploadAttachment(
        ownerType,
        ownerId,
        docType,
        description,
        expiryDate,
        file,
      );
      setNotice(
        `«${saved.originalName}» با نوع «${ATTACHMENT_DOC_TYPE_LABELS[saved.docType]}» بارگذاری شد.`,
      );
      setDescription('');
      setExpiryDate('');
      if (fileRef.current) fileRef.current.value = '';
      load();
    } catch (err) {
      if (ownerType === 'WORK_ORDER' && isNetworkError(err)) {
        // اتصال وسط آپلود قطع شد؛ عکس گم نمی‌شود و در صف گوشی می‌ماند.
        await enqueueOperation({
          kind: 'PHOTO',
          workOrderId: ownerId,
          woNo: ownerLabel ?? String(ownerId),
          photo: { blob: file, name: file.name, docType, description: description.trim() },
        });
        setNotice(
          `اتصال قطع شد؛ «${file.name}» روی گوشی ذخیره شد و با برگشت اتصال آپلود می‌شود.`,
        );
        if (fileRef.current) fileRef.current.value = '';
      } else {
        setFormError(err instanceof Error ? err.message : 'خطایی در آپلود رخ داد.');
      }
    } finally {
      setUploading(false);
    }
  }

  async function handleDownload(item: AttachmentItem) {
    setFormError(null);
    try {
      await downloadAttachment(item);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطایی در دانلود رخ داد.');
    }
  }

  async function handlePreviewPdf(item: AttachmentItem) {
    setFormError(null);
    try {
      const url = await attachmentPreviewUrl(item.id);
      window.open(url, '_blank', 'noopener');
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطایی در پیش‌نمایش رخ داد.');
    }
  }

  async function handleDelete() {
    if (!confirmDelete) return;
    setDeleting(true);
    setFormError(null);
    try {
      await deleteAttachment(confirmDelete.id);
      setNotice(`«${confirmDelete.originalName}» حذف شد.`);
      setConfirmDelete(null);
      load();
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطایی در حذف رخ داد.');
    } finally {
      setDeleting(false);
    }
  }

  if (loading && !listing) {
    return <p className="loading">در حال دریافت عکس‌ها و اسناد…</p>;
  }
  if (error && !listing && ownerType !== 'WORK_ORDER') {
    return (
      <div className="error-box">
        <p>{error}</p>
        <button type="button" className="btn" onClick={load}>
          تلاش دوباره
        </button>
      </div>
    );
  }

  const items = listing?.items ?? [];
  // آفلاین که فهرست سرور نیامده، فرم عکس دستور کار همچنان کار می‌کند
  // (عکس در صف گوشی می‌ماند)؛ سقف پیش‌فرض همان ۱۰ مگابایت سرور است.
  const canUpload = listing?.canUpload ?? ownerType === 'WORK_ORDER';
  const maxSizeBytes = listing?.maxSizeBytes ?? 10 * 1024 * 1024;

  return (
    <div>
      {notice && (
        <p className="form-success" role="status">
          {notice}
        </p>
      )}
      {formError && (
        <p className="form-error attachment-form-error" role="alert">
          {formError}
        </p>
      )}

      {error && !listing && (
        <p className="form-note">
          اتصال به سرور نیست؛ عکس‌های قبلی دیده نمی‌شوند ولی عکس تازه روی گوشی
          ذخیره و با برگشت اتصال آپلود می‌شود.
        </p>
      )}
      {queuedPhotos.length > 0 && (
        <p className="form-note">
          {queuedPhotos.filter((o) => o.state === 'pending').length > 0 &&
            `${queuedPhotos.filter((o) => o.state === 'pending').length} عکس در انتظار همگام‌سازی روی گوشی است. `}
          {queuedPhotos.some((o) => o.state === 'conflict') &&
            'عکس در تعارض دارید؛ از نوار وضعیت بالای صفحه ببینید.'}
        </p>
      )}
      {items.length === 0 && !error ? (
        <p className="empty-note">
          هنوز عکس یا سندی ثبت نشده است.
          {canUpload ? ' با فرم زیر اولین عکس یا سند را اضافه کنید.' : ''}
        </p>
      ) : (
        <div className="attachment-grid">
          {items.map((item) => (
            <article key={item.id} className="attachment-card">
              {item.image ? (
                <button
                  type="button"
                  className="attachment-thumb"
                  onClick={() => setLightbox(item)}
                  aria-label={`بزرگ‌نمایی ${item.originalName}`}
                >
                  {previews[item.id] ? (
                    <img src={previews[item.id]} alt={item.description || item.originalName} />
                  ) : (
                    <span className="attachment-thumb-loading">در حال بارگذاری عکس…</span>
                  )}
                </button>
              ) : (
                <div className="attachment-file-icon" aria-hidden="true">
                  {extensionOf(item.originalName).toUpperCase() || 'فایل'}
                </div>
              )}
              <div className="attachment-meta">
                <span className="attachment-doc-type">
                  {ATTACHMENT_DOC_TYPE_LABELS[item.docType] ?? item.docType}
                </span>
                <span className="attachment-name" dir="auto" title={item.originalName}>
                  {item.originalName}
                </span>
                {item.description && (
                  <span className="attachment-description">{item.description}</span>
                )}
                <span className="attachment-sub">
                  {showFileSize(item.sizeBytes)}
                  {item.uploadedByName ? ` · ${item.uploadedByName}` : ''}
                  {` · ${showJalaliDate(item.uploadedAt.slice(0, 10))}`}
                </span>
                {item.expiryDate && (
                  <span className="attachment-sub">
                    انقضا: {showJalaliDate(item.expiryDate)}
                  </span>
                )}
              </div>
              <div className="attachment-actions">
                {item.contentType.startsWith('application/pdf') && (
                  <button
                    type="button"
                    className="btn btn-outline btn-small"
                    onClick={() => handlePreviewPdf(item)}
                  >
                    پیش‌نمایش
                  </button>
                )}
                <button
                  type="button"
                  className="btn btn-outline btn-small"
                  onClick={() => handleDownload(item)}
                >
                  دانلود
                </button>
                {item.canDelete && (
                  <button
                    type="button"
                    className="btn btn-outline btn-small btn-danger-outline"
                    onClick={() => setConfirmDelete(item)}
                  >
                    حذف
                  </button>
                )}
              </div>
            </article>
          ))}
        </div>
      )}

      {listing && !canUpload && (
        <p className="empty-note">نقش شما اجازه آپلود عکس و سند ندارد.</p>
      )}

      {canUpload && (
        <form onSubmit={handleUpload} className="form form-grid attachment-form">
          <label className="field">
            <span>فایل عکس یا سند</span>
            <input ref={fileRef} type="file" accept={ACCEPT} required />
            <small className="field-hint">
              عکس jpg/png/webp/gif و سند pdf/doc/docx/xls/xlsx/ppt/pptx/txt/csv — حداکثر{' '}
              {showFileSize(maxSizeBytes)}
            </small>
          </label>
          <label className="field">
            <span>نوع سند</span>
            <select
              value={docType}
              onChange={(e) => setDocType(e.target.value as AttachmentDocType)}
            >
              {DOC_TYPES_BY_OWNER[ownerType].map((type) => (
                <option key={type} value={type}>
                  {ATTACHMENT_DOC_TYPE_LABELS[type]}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>توضیح (اختیاری)</span>
            <input
              type="text"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder={
                ownerType === 'EQUIPMENT'
                  ? 'مثلاً عکس پلاک دستگاه'
                  : 'مثلاً عکس بعد از تعویض قطعه'
              }
              maxLength={1000}
            />
          </label>
          <label className="field">
            <span>تاریخ انقضای سند (اختیاری)</span>
            <input
              type="date"
              dir="ltr"
              value={expiryDate}
              onChange={(e) => setExpiryDate(e.target.value)}
            />
            <small className="field-hint">برای گارانتی و گواهی؛ تاریخ میلادی انتخاب می‌شود و شمسی نمایش داده می‌شود.</small>
          </label>
          <div className="form-span">
            <button className="btn" type="submit" disabled={uploading}>
              {uploading ? 'در حال بارگذاری…' : 'بارگذاری عکس / سند'}
            </button>
            <span className="field-hint attachment-count">
              {toFaDigits(items.length)} پیوست ثبت شده است.
            </span>
          </div>
        </form>
      )}

      {lightbox && previews[lightbox.id] && (
        <Modal
          title={`${ATTACHMENT_DOC_TYPE_LABELS[lightbox.docType]} — ${lightbox.originalName}`}
          onClose={() => setLightbox(null)}
          wide
        >
          <img
            className="attachment-lightbox-img"
            src={previews[lightbox.id]}
            alt={lightbox.description || lightbox.originalName}
          />
          {lightbox.description && <p className="modal-note">{lightbox.description}</p>}
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => handleDownload(lightbox)}
          >
            دانلود عکس
          </button>
        </Modal>
      )}

      {confirmDelete && (
        <Modal title="حذف عکس / سند" onClose={() => setConfirmDelete(null)}>
          <p>
            «{confirmDelete.originalName}» (
            {ATTACHMENT_DOC_TYPE_LABELS[confirmDelete.docType]}) برای همیشه حذف شود؟ فایل
            از روی سرور هم پاک می‌شود و برگشت‌پذیر نیست.
          </p>
          <div className="attachment-confirm-actions">
            <button
              type="button"
              className="btn btn-danger"
              onClick={handleDelete}
              disabled={deleting}
            >
              {deleting ? 'در حال حذف…' : 'بله، حذف شود'}
            </button>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => setConfirmDelete(null)}
              disabled={deleting}
            >
              انصراف
            </button>
          </div>
        </Modal>
      )}
    </div>
  );
}
