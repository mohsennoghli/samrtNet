import { useEffect, useMemo, useRef } from 'react';
import QRCode from 'qrcode';
import JsBarcode from 'jsbarcode';
import { equipmentQrPayload, useQrBaseUrl } from '@/shared/lib/qr.ts';

// نمایش QR دستگاه به‌صورت SVG برداری (برای چاپ برچسب تمیز و بدون پیکسلی‌شدن).
// محتوای QR لینک پرونده دستگاه است؛ با دوربین موبایل هم باز می‌شود.
export function EquipmentQr({
  code,
  size = 96,
}: {
  code: string;
  size?: number;
}) {
  const qrBaseUrl = useQrBaseUrl();
  const path = useMemo(() => {
    try {
      const qr = QRCode.create(equipmentQrPayload(code, qrBaseUrl), {
        errorCorrectionLevel: 'M',
      });
      const { size: modules, data } = qr.modules;
      const quiet = 2; // حاشیه سفید دور QR برای خوانایی اسکنر
      let d = '';
      for (let y = 0; y < modules; y++) {
        for (let x = 0; x < modules; x++) {
          if (data[y * modules + x]) {
            d += `M${x + quiet} ${y + quiet}h1v1h-1z`;
          }
        }
      }
      return { d, view: modules + quiet * 2 };
    } catch {
      return null;
    }
  }, [code, qrBaseUrl]);

  if (!path) return null;
  return (
    <svg
      className="equipment-qr"
      width={size}
      height={size}
      viewBox={`0 0 ${path.view} ${path.view}`}
      role="img"
      aria-label={`QR دستگاه ${code}`}
      shapeRendering="crispEdges"
    >
      <rect width={path.view} height={path.view} fill="#fff" />
      <path d={path.d} fill="#000" />
    </svg>
  );
}

// بارکد خطی Code128 از کد دستگاه؛ برای اسکنرهای بارکدخوان و دوربین‌هایی
// که BarcodeDetector دارند. اگر کد نویسه غیرقابل‌بارکد داشته باشد چیزی نشان نمی‌دهد.
export function EquipmentBarcode({
  code,
  height = 40,
}: {
  code: string;
  height?: number;
}) {
  const ref = useRef<SVGSVGElement>(null);

  useEffect(() => {
    if (!ref.current) return;
    try {
      JsBarcode(ref.current, code, {
        format: 'CODE128',
        displayValue: false,
        height,
        width: 1.6,
        margin: 0,
        background: '#ffffff',
        lineColor: '#000000',
      });
    } catch {
      ref.current.innerHTML = '';
    }
  }, [code, height]);

  return (
    <svg
      ref={ref}
      className="equipment-barcode"
      role="img"
      aria-label={`بارکد دستگاه ${code}`}
    />
  );
}
