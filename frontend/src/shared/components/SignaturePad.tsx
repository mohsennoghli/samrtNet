import { useEffect, useRef, useState } from 'react';

/**
 * کادر امضای دستی روی canvas (گام ۶): با انگشت روی صفحه لمسی یا با ماوس
 * امضا می‌شود و تصویر PNG (data URL) به فرم داده می‌شود. دکمه «پاک کردن
 * امضا» کادر را خالی می‌کند تا دوباره امضا شود.
 */
export default function SignaturePad({
  onChange,
}: {
  onChange: (signatureImage: string | null) => void;
}) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const drawingRef = useRef(false);
  const lastPointRef = useRef<{ x: number; y: number } | null>(null);
  const [hasSignature, setHasSignature] = useState(false);
  const hasSignatureRef = useRef(false);

  // اندازه واقعی canvas با تراکم پیکسل صفحه تنظیم می‌شود تا امضا تار نشود؛
  // پس‌زمینه سفید است تا تصویر ذخیره‌شده روی هر زمینه‌ای خوانا باشد.
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const ratio = window.devicePixelRatio || 1;
    canvas.width = Math.max(300, Math.round(rect.width * ratio));
    canvas.height = Math.round(160 * ratio);
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.strokeStyle = '#1a2a6c';
    ctx.lineWidth = 2.4 * ratio;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
  }, []);

  function point(event: React.PointerEvent<HTMLCanvasElement>) {
    const canvas = canvasRef.current;
    if (!canvas) return { x: 0, y: 0 };
    const rect = canvas.getBoundingClientRect();
    return {
      x: ((event.clientX - rect.left) / rect.width) * canvas.width,
      y: ((event.clientY - rect.top) / rect.height) * canvas.height,
    };
  }

  function start(event: React.PointerEvent<HTMLCanvasElement>) {
    event.preventDefault();
    canvasRef.current?.setPointerCapture(event.pointerId);
    drawingRef.current = true;
    lastPointRef.current = point(event);
  }

  function move(event: React.PointerEvent<HTMLCanvasElement>) {
    if (!drawingRef.current) return;
    event.preventDefault();
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    const last = lastPointRef.current;
    if (!canvas || !ctx || !last) return;
    const current = point(event);
    ctx.beginPath();
    ctx.moveTo(last.x, last.y);
    ctx.lineTo(current.x, current.y);
    ctx.stroke();
    lastPointRef.current = current;
    if (!hasSignatureRef.current) {
      hasSignatureRef.current = true;
      setHasSignature(true);
    }
  }

  function end() {
    if (!drawingRef.current) return;
    drawingRef.current = false;
    lastPointRef.current = null;
    const canvas = canvasRef.current;
    if (canvas && hasSignatureRef.current) {
      onChange(canvas.toDataURL('image/png'));
    }
  }

  function clear() {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    hasSignatureRef.current = false;
    setHasSignature(false);
    onChange(null);
  }

  return (
    <div className="signature-pad">
      <canvas
        ref={canvasRef}
        className="signature-canvas"
        aria-label="کادر امضای دستی"
        onPointerDown={start}
        onPointerMove={move}
        onPointerUp={end}
        onPointerCancel={end}
        onPointerLeave={end}
      />
      <div className="signature-pad-actions">
        <span className="field-hint">
          {hasSignature
            ? 'امضا ثبت شد؛ اگر لازم است پاک کنید و دوباره امضا کنید.'
            : 'اینجا با انگشت یا ماوس امضا کنید.'}
        </span>
        <button
          type="button"
          className="btn btn-outline btn-small"
          onClick={clear}
          disabled={!hasSignature}
        >
          پاک کردن امضا
        </button>
      </div>
    </div>
  );
}
