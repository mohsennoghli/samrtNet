import { useEffect, useRef, useState } from 'react';
import jsQR from 'jsqr';
import { getEquipmentByCode } from '@/features/equipment/api.ts';
import type { Equipment } from '@/features/equipment/types.ts';
import { extractEquipmentCode, normalizeCodeInput } from '@/shared/lib/qr.ts';

// اسکن QR/بارکد برچسب دستگاه با دوربین موبایل/مرورگر (getUserMedia + jsQR؛
// اگر مرورگر BarcodeDetector داشته باشد بارکد خطی هم خوانده می‌شود).
// اگر دوربین نبود یا اجازه داده نشد، ورود دستی کد همیشه در دسترس است.

interface BarcodeDetectorLike {
  detect: (source: HTMLVideoElement) => Promise<{ rawValue: string }[]>;
}

function createBarcodeDetector(): BarcodeDetectorLike | null {
  const ctor = (window as unknown as { BarcodeDetector?: new (options: { formats: string[] }) => BarcodeDetectorLike })
    .BarcodeDetector;
  if (!ctor) return null;
  try {
    return new ctor({ formats: ['qr_code', 'code_128', 'code_39'] });
  } catch {
    return null;
  }
}

type CameraState = 'idle' | 'starting' | 'running' | 'error';

interface QrScannerProps {
  onFound: (equipment: Equipment) => void;
}

export default function QrScanner({ onFound }: QrScannerProps) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const timerRef = useRef<number | null>(null);
  const busyRef = useRef(false);
  const lastTextRef = useRef('');

  const [camera, setCamera] = useState<CameraState>('idle');
  const [cameraError, setCameraError] = useState<string | null>(null);
  const [scanError, setScanError] = useState<string | null>(null);
  const [manualCode, setManualCode] = useState('');
  const [lookingUp, setLookingUp] = useState(false);

  function stopCamera() {
    if (timerRef.current !== null) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
    streamRef.current?.getTracks().forEach((track) => track.stop());
    streamRef.current = null;
    if (videoRef.current) videoRef.current.srcObject = null;
  }

  // با بستن صفحه/کامپوننت دوربین خاموش شود.
  useEffect(() => stopCamera, []);

  async function lookup(code: string) {
    if (busyRef.current) return;
    busyRef.current = true;
    setLookingUp(true);
    setScanError(null);
    try {
      const equipment = await getEquipmentByCode(code);
      stopCamera();
      setCamera('idle');
      onFound(equipment);
    } catch (err) {
      setScanError(
        err instanceof Error
          ? err.message
          : 'دستگاهی با این کد پیدا نشد؛ کد روی برچسب را بررسی کنید.',
      );
    } finally {
      busyRef.current = false;
      setLookingUp(false);
    }
  }

  function handleScannedText(text: string) {
    if (!text || text === lastTextRef.current || busyRef.current) return;
    lastTextRef.current = text;
    const code = extractEquipmentCode(text);
    if (!code) {
      setScanError('این QR یا بارکد مربوط به دستگاه‌های نگهدار سلامت نیست.');
      return;
    }
    void lookup(code);
  }

  async function startCamera() {
    setCameraError(null);
    setScanError(null);
    lastTextRef.current = '';

    if (!navigator.mediaDevices?.getUserMedia) {
      setCamera('error');
      setCameraError(
        'دوربین در این مرورگر در دسترس نیست. اسکن دوربین فقط روی نشانی امن (HTTPS) یا localhost کار می‌کند؛ کد دستگاه را دستی وارد کنید.',
      );
      return;
    }

    setCamera('starting');
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: { ideal: 'environment' } },
        audio: false,
      });
      streamRef.current = stream;
      const video = videoRef.current;
      if (!video) {
        stopCamera();
        return;
      }
      video.srcObject = stream;
      await video.play();
      setCamera('running');
      startDecoding(video);
    } catch (err) {
      stopCamera();
      setCamera('error');
      const name = err instanceof DOMException ? err.name : '';
      if (name === 'NotAllowedError' || name === 'SecurityError') {
        setCameraError(
          'اجازه دسترسی به دوربین داده نشد. از تنظیمات مرورگر اجازه دوربین را برای این سایت فعال کنید، یا کد دستگاه را دستی وارد کنید.',
        );
      } else if (name === 'NotFoundError' || name === 'OverconstrainedError') {
        setCameraError('دوربینی روی این دستگاه پیدا نشد؛ کد دستگاه را دستی وارد کنید.');
      } else if (name === 'NotReadableError') {
        setCameraError(
          'دوربین در حال استفاده برنامه دیگری است؛ آن را ببندید و دوباره تلاش کنید، یا کد را دستی وارد کنید.',
        );
      } else {
        setCameraError('دوربین باز نشد؛ دوباره تلاش کنید یا کد دستگاه را دستی وارد کنید.');
      }
    }
  }

  function startDecoding(video: HTMLVideoElement) {
    const canvas = document.createElement('canvas');
    const ctx = canvas.getContext('2d', { willReadFrequently: true });
    const detector = createBarcodeDetector();
    let detecting = false;

    timerRef.current = window.setInterval(() => {
      if (video.readyState < HTMLMediaElement.HAVE_CURRENT_DATA || busyRef.current) return;

      // بارکد خطی و QR با BarcodeDetector بومی مرورگر (کروم اندروید)
      if (detector && !detecting) {
        detecting = true;
        detector
          .detect(video)
          .then((results) => {
            if (results.length > 0) handleScannedText(results[0].rawValue);
          })
          .catch(() => undefined)
          .finally(() => {
            detecting = false;
          });
      }

      // QR با jsQR روی فریم دوربین (همه مرورگرها)
      if (!ctx || video.videoWidth === 0) return;
      const scale = Math.min(1, 640 / video.videoWidth);
      canvas.width = Math.round(video.videoWidth * scale);
      canvas.height = Math.round(video.videoHeight * scale);
      ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
      const image = ctx.getImageData(0, 0, canvas.width, canvas.height);
      const result = jsQR(image.data, image.width, image.height, {
        inversionAttempts: 'dontInvert',
      });
      if (result) handleScannedText(result.data);
    }, 200);
  }

  function submitManual() {
    const code = normalizeCodeInput(manualCode);
    if (!code) {
      setScanError('کد دستگاه را وارد کنید؛ همان کدی که روی برچسب چاپ شده است.');
      return;
    }
    lastTextRef.current = '';
    void lookup(code);
  }

  return (
    <div className="qr-scanner">
      <div className="qr-scanner-view">
        <video ref={videoRef} playsInline muted aria-label="تصویر دوربین برای اسکن QR" />
        {camera !== 'running' && (
          <div className="qr-scanner-placeholder">
            {camera === 'starting'
              ? 'در حال باز کردن دوربین…'
              : 'برای اسکن برچسب دستگاه، دوربین را روشن کنید و QR را جلوی آن بگیرید.'}
          </div>
        )}
        {camera === 'running' && <div className="qr-scanner-frame" aria-hidden="true" />}
      </div>

      {cameraError && (
        <p className="field-error" role="alert">
          {cameraError}
        </p>
      )}
      {scanError && (
        <p className="field-error" role="alert">
          {scanError}
        </p>
      )}
      {lookingUp && <p className="loading">در حال پیدا کردن دستگاه…</p>}

      <div className="qr-scanner-actions">
        {camera === 'running' ? (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => {
              stopCamera();
              setCamera('idle');
            }}
          >
            خاموش کردن دوربین
          </button>
        ) : (
          <button
            type="button"
            className="btn"
            onClick={() => void startCamera()}
            disabled={camera === 'starting'}
          >
            روشن کردن دوربین و اسکن
          </button>
        )}
      </div>

      <div className="qr-manual">
        <label className="field">
          <span>یا کد دستگاه را دستی وارد کنید</span>
          <input
            value={manualCode}
            onChange={(e) => setManualCode(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') submitManual();
            }}
            placeholder="مثلاً MON-0001"
            dir="ltr"
            autoComplete="off"
          />
        </label>
        <button type="button" className="btn btn-outline" onClick={submitManual} disabled={lookingUp}>
          باز کردن پرونده دستگاه
        </button>
      </div>
    </div>
  );
}
