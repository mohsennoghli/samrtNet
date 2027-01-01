import { useEffect, useState } from 'react';
import type { Equipment } from '@/features/equipment/types.ts';
import Modal from '@/shared/components/Modal.tsx';
import { EquipmentBarcode, EquipmentQr } from '@/features/equipment/components/EquipmentQr.tsx';
import { isLocalOnlyUrl, useQrBaseUrl } from '@/shared/lib/qr.ts';

// چاپ برچسب دستگاه‌ها (تکی یا دسته‌ای): نام، کد، محل استقرار، QR و بارکد.
// پیش‌نمایش همان چیزی است که چاپ می‌شود؛ در چاپ فقط برگه برچسب‌ها می‌آید
// (قانون @media print در index.css بقیه صفحه را پنهان می‌کند).
type LabelSize = 'small' | 'medium' | 'large';

const SIZE_LABELS: Record<LabelSize, string> = {
  small: 'کوچک (۳ ستون)',
  medium: 'متوسط (۲ ستون)',
  large: 'بزرگ (۱ ستون)',
};

interface LabelPrintModalProps {
  equipment: Equipment[];
  onClose: () => void;
}

export default function LabelPrintModal({ equipment, onClose }: LabelPrintModalProps) {
  const [size, setSize] = useState<LabelSize>('medium');
  const qrBaseUrl = useQrBaseUrl();

  // تا وقتی مودال برچسب باز است، چاپ (Ctrl+P یا دکمه چاپ) فقط برچسب‌ها را بیاورد.
  useEffect(() => {
    document.body.classList.add('label-print-open');
    return () => document.body.classList.remove('label-print-open');
  }, []);

  return (
    <Modal
      title={`چاپ برچسب دستگاه (${equipment.length.toLocaleString('fa-IR')} برچسب)`}
      onClose={onClose}
      wide
    >
      <div className="label-print-controls">
        <label className="field">
          <span>اندازه برچسب</span>
          <select value={size} onChange={(e) => setSize(e.target.value as LabelSize)}>
            {(Object.keys(SIZE_LABELS) as LabelSize[]).map((key) => (
              <option key={key} value={key}>
                {SIZE_LABELS[key]}
              </option>
            ))}
          </select>
        </label>
        <p className="field-hint">
          QR روی برچسب لینک پرونده دستگاه است؛ با دوربین موبایل یا صفحه «اسکن QR»
          اسکنش کنید تا پرونده همان دستگاه باز شود. خط‌چین دور برچسب جای برش است.
        </p>
        {isLocalOnlyUrl(qrBaseUrl) ? (
          <p className="form-error">
            هشدار: QR این برچسب‌ها آدرس localhost دارد و روی گوشی باز نمی‌شود.
            قبل از چاپ، برنامه را با آی‌پی شبکه محلی کامپیوتر باز کنید یا مدیر
            سیستم «آدرس عمومی برنامه» را در صفحه یادآوری سررسید تنظیم کند.
          </p>
        ) : (
          <p className="field-hint">
            آدرس داخل QR: <span dir="ltr">{qrBaseUrl}</span>
          </p>
        )}
        <button type="button" className="btn" onClick={() => window.print()}>
          چاپ برچسب‌ها
        </button>
      </div>

      <div className={`label-print-sheet label-size-${size}`}>
        {equipment.map((item) => (
          <div key={item.id} className="equipment-label">
            <div className="equipment-label-main">
              <div className="equipment-label-brand">نگهدار سلامت</div>
              <div className="equipment-label-name">{item.name}</div>
              <div className="equipment-label-code" dir="ltr">
                {item.code}
              </div>
              <div className="equipment-label-location">
                محل: {item.locationName ?? '—'}
              </div>
              {item.serialNo && (
                <div className="equipment-label-location">
                  سریال: <span dir="ltr">{item.serialNo}</span>
                </div>
              )}
              <EquipmentBarcode code={item.code} height={size === 'small' ? 28 : 36} />
            </div>
            <EquipmentQr code={item.code} size={size === 'small' ? 84 : size === 'large' ? 150 : 110} />
          </div>
        ))}
      </div>
    </Modal>
  );
}
