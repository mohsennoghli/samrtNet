// فرمان صوتی چت، دو مسیر:
// ۱) مرورگر: Web Speech API (SpeechRecognition) — متن زنده در ورودی.
// ۲) آفلاین محلی: ضبط با MediaRecorder و تبدیل با مدل محلی ai-service
//    پایتون روی همان سرور، بدون اینترنت هنگام استفاده.
// در هر دو مسیر متن فقط داخل ورودی چت نوشته می‌شود و خودکار ارسال
// نمی‌شود؛ کاربر آن را می‌بیند، اصلاح می‌کند و خودش ارسال را می‌زند.
import { useEffect, useRef, useState } from 'react';
import { transcribeAudio } from '@/features/assistant/api.ts';

// تایپ‌های حداقلی SpeechRecognition؛ این API هنوز در lib استاندارد TypeScript نیست.
interface SpeechAlternativeLike {
  transcript: string;
  confidence: number;
}

interface SpeechResultLike {
  isFinal: boolean;
  length: number;
  [index: number]: SpeechAlternativeLike;
}

interface SpeechResultListLike {
  length: number;
  [index: number]: SpeechResultLike;
}

interface SpeechRecognitionEventLike {
  resultIndex: number;
  results: SpeechResultListLike;
}

interface SpeechRecognitionErrorEventLike {
  error: string;
  message?: string;
}

interface SpeechRecognitionLike {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: ((event: SpeechRecognitionErrorEventLike) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
  abort: () => void;
}

type SpeechRecognitionConstructor = new () => SpeechRecognitionLike;

function recognitionConstructor(): SpeechRecognitionConstructor | null {
  if (typeof window === 'undefined') return null;
  const w = window as Window & {
    SpeechRecognition?: SpeechRecognitionConstructor;
    webkitSpeechRecognition?: SpeechRecognitionConstructor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

const ERROR_MESSAGES: Record<string, string> = {
  'not-allowed':
    'اجازه استفاده از میکروفون داده نشد؛ در تنظیمات مرورگر، دسترسی میکروفون این سایت را فعال کن.',
  'service-not-allowed':
    'مرورگر اجازه تشخیص صدا نداد؛ دسترسی میکروفون این سایت را در تنظیمات مرورگر فعال کن.',
  'no-speech': 'صدایی شنیده نشد؛ دوباره دکمه میکروفون را بزن و صحبت کن.',
  'audio-capture':
    'میکروفونی پیدا نشد یا در دسترس نیست؛ اتصال میکروفون را بررسی کن.',
  network:
    'تشخیص صدا به اینترنت نیاز دارد و ارتباط برقرار نشد؛ اتصال اینترنت را بررسی کن.',
  'language-not-supported':
    'این مرورگر تشخیص صدای فارسی را پشتیبانی نمی‌کند؛ با Chrome یا Edge امتحان کن.',
};

export interface VoiceInput {
  supported: boolean;
  listening: boolean;
  error: string | null;
  /** شروع گوش دادن؛ متن فعلی ورودی حفظ و گفته کاربر به آن اضافه می‌شود. */
  start: (currentText: string) => void;
  stop: () => void;
}

export function useVoiceInput(
  onTranscript: (text: string) => void,
): VoiceInput {
  const [supported] = useState(() => recognitionConstructor() !== null);
  const [listening, setListening] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);
  const baseTextRef = useRef('');
  const finalTextRef = useRef('');
  const onTranscriptRef = useRef(onTranscript);
  onTranscriptRef.current = onTranscript;

  useEffect(
    () => () => {
      recognitionRef.current?.abort();
      recognitionRef.current = null;
    },
    [],
  );

  function joinText(spoken: string): string {
    const base = baseTextRef.current.trim();
    const said = spoken.trim();
    if (!base) return said;
    if (!said) return base;
    return `${base} ${said}`;
  }

  function start(currentText: string) {
    if (listening) return;
    const Recognition = recognitionConstructor();
    if (!Recognition) {
      setError(
        'این مرورگر فرمان صوتی را پشتیبانی نمی‌کند؛ با Chrome یا Edge باز کن، یا فرمان را تایپ کن.',
      );
      return;
    }

    setError(null);
    baseTextRef.current = currentText;
    finalTextRef.current = '';

    const recognition = new Recognition();
    recognition.lang = 'fa-IR';
    recognition.continuous = true;
    recognition.interimResults = true;
    recognition.maxAlternatives = 1;

    recognition.onresult = (event) => {
      let interim = '';
      for (let i = event.resultIndex; i < event.results.length; i += 1) {
        const result = event.results[i];
        const transcript = result[0]?.transcript ?? '';
        if (result.isFinal) {
          finalTextRef.current = `${finalTextRef.current} ${transcript}`.trim();
        } else {
          interim = `${interim} ${transcript}`.trim();
        }
      }
      // متن موقت و نهایی هر دو در ورودی دیده می‌شوند؛ ارسال با خود کاربر است.
      onTranscriptRef.current(
        joinText(`${finalTextRef.current} ${interim}`.trim()),
      );
    };

    recognition.onerror = (event) => {
      if (event.error === 'aborted') return;
      setError(
        ERROR_MESSAGES[event.error] ??
          'تشخیص صدا انجام نشد؛ دوباره تلاش کن یا فرمان را تایپ کن.',
      );
    };

    recognition.onend = () => {
      setListening(false);
      recognitionRef.current = null;
    };

    recognitionRef.current = recognition;
    try {
      recognition.start();
      setListening(true);
    } catch {
      recognitionRef.current = null;
      setListening(false);
      setError('شروع تشخیص صدا ممکن نشد؛ یک بار دیگر تلاش کن.');
    }
  }

  function stop() {
    recognitionRef.current?.stop();
    setListening(false);
  }

  return { supported, listening, error, start, stop };
}

// ---- مسیر آفلاین محلی: ضبط صدا و تبدیل در ai-service ----

export interface OfflineVoiceInput {
  supported: boolean;
  recording: boolean;
  transcribing: boolean;
  error: string | null;
  /** شروع ضبط؛ متن فعلی ورودی حفظ و متن صدا به آن اضافه می‌شود. */
  start: (currentText: string) => void;
  /** توقف ضبط و فرستادن صدا برای تبدیل محلی به متن. */
  stop: () => void;
  /** لغو ضبط بدون تبدیل؛ مثلاً وقتی کاربر متن را خودش ارسال/ویرایش می‌کند. */
  cancel: () => void;
}

const MIME_CANDIDATES: Array<{ mimeType: string; filename: string }> = [
  { mimeType: 'audio/webm;codecs=opus', filename: 'command.webm' },
  { mimeType: 'audio/webm', filename: 'command.webm' },
  { mimeType: 'audio/ogg;codecs=opus', filename: 'command.ogg' },
  { mimeType: 'audio/mp4', filename: 'command.m4a' },
];

const MAX_RECORDING_MS = 60_000;

function recorderSupported(): boolean {
  return (
    typeof window !== 'undefined' &&
    typeof MediaRecorder !== 'undefined' &&
    !!navigator.mediaDevices?.getUserMedia
  );
}

export function useOfflineVoiceInput(
  onTranscript: (text: string) => void,
): OfflineVoiceInput {
  const [supported] = useState(recorderSupported);
  const [recording, setRecording] = useState(false);
  const [transcribing, setTranscribing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const recorderRef = useRef<MediaRecorder | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const chunksRef = useRef<Blob[]>([]);
  const baseTextRef = useRef('');
  const filenameRef = useRef('command.webm');
  const timerRef = useRef<number | null>(null);
  const discardRef = useRef(false);
  const mountedRef = useRef(true);
  const onTranscriptRef = useRef(onTranscript);
  onTranscriptRef.current = onTranscript;

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      if (timerRef.current) window.clearTimeout(timerRef.current);
      recorderRef.current?.stream
        .getTracks()
        .forEach((track) => track.stop());
      streamRef.current?.getTracks().forEach((track) => track.stop());
    };
  }, []);

  function releaseStream() {
    streamRef.current?.getTracks().forEach((track) => track.stop());
    streamRef.current = null;
    recorderRef.current = null;
    if (timerRef.current) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  }

  async function finishRecording() {
    const blob = new Blob(chunksRef.current, {
      type: chunksRef.current[0]?.type || 'audio/webm',
    });
    chunksRef.current = [];
    releaseStream();
    if (!mountedRef.current) return;
    setRecording(false);
    if (discardRef.current) {
      discardRef.current = false;
      return;
    }
    if (blob.size === 0) {
      setError('صدایی ضبط نشد؛ دوباره دکمه میکروفون را بزن و صحبت کن.');
      return;
    }
    setTranscribing(true);
    try {
      const res = await transcribeAudio(blob, filenameRef.current);
      if (!mountedRef.current) return;
      const base = baseTextRef.current.trim();
      onTranscriptRef.current(
        base ? `${base} ${res.text.trim()}` : res.text.trim(),
      );
    } catch (err) {
      if (!mountedRef.current) return;
      setError(
        err instanceof TypeError
          ? 'سرویس تبدیل صدای آفلاین (ai-service) در دسترس نیست؛ آن را بالا بیاور یا از فرمان صوتی مرورگر/تایپ استفاده کن.'
          : err instanceof Error
            ? err.message
            : 'تبدیل صدا به متن انجام نشد؛ دوباره تلاش کن.',
      );
    } finally {
      if (mountedRef.current) setTranscribing(false);
    }
  }

  async function start(currentText: string) {
    if (recording || transcribing) return;
    if (!supported) {
      setError(
        'این مرورگر ضبط صدا را پشتیبانی نمی‌کند؛ با Chrome یا Edge باز کن، یا فرمان را تایپ کن.',
      );
      return;
    }
    setError(null);
    discardRef.current = false;
    baseTextRef.current = currentText;
    let stream: MediaStream;
    try {
      stream = await navigator.mediaDevices.getUserMedia({ audio: true });
    } catch (err) {
      const name = err instanceof DOMException ? err.name : '';
      setError(
        name === 'NotAllowedError'
          ? 'اجازه استفاده از میکروفون داده نشد؛ در تنظیمات مرورگر، دسترسی میکروفون این سایت را فعال کن.'
          : name === 'NotFoundError'
            ? 'میکروفونی پیدا نشد؛ اتصال میکروفون را بررسی کن.'
            : 'دسترسی به میکروفون ممکن نشد؛ دوباره تلاش کن.',
      );
      return;
    }
    if (!mountedRef.current) {
      stream.getTracks().forEach((track) => track.stop());
      return;
    }
    const chosen = MIME_CANDIDATES.find((c) =>
      MediaRecorder.isTypeSupported(c.mimeType),
    );
    filenameRef.current = chosen?.filename ?? 'command.webm';
    const recorder = new MediaRecorder(
      stream,
      chosen ? { mimeType: chosen.mimeType } : undefined,
    );
    chunksRef.current = [];
    recorder.ondataavailable = (event) => {
      if (event.data.size > 0) chunksRef.current.push(event.data);
    };
    recorder.onstop = () => {
      void finishRecording();
    };
    streamRef.current = stream;
    recorderRef.current = recorder;
    recorder.start();
    setRecording(true);
    // فرمان صوتی کوتاه است؛ ضبط طولانی خودکار تمام و تبدیل می‌شود.
    timerRef.current = window.setTimeout(() => stop(), MAX_RECORDING_MS);
  }

  function stop() {
    if (recorderRef.current?.state === 'recording') {
      recorderRef.current.stop();
    }
  }

  function cancel() {
    discardRef.current = true;
    stop();
  }

  return {
    supported,
    recording,
    transcribing,
    error,
    start: (currentText) => void start(currentText),
    stop,
    cancel,
  };
}
