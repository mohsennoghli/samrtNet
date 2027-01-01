// تست ساخته‌شدن آدرس QR دستگاه با توابع واقعی برنامه (qr-address.ts):
// آدرس عمومی تنظیم‌شده بر آدرس فعلی مرورگر اولویت دارد تا QR چاپ‌شده از
// روی localhost هم روی گوشی باز شود.
import assert from 'node:assert/strict';
import test from 'node:test';
import {
  currentAppBaseUrl,
  equipmentQrPayload,
  isLocalOnlyUrl,
  resolveQrBaseUrl,
} from '../src/shared/lib/qr-address.ts';

test('configured LAN address wins over localhost browser address', () => {
  const base = resolveQrBaseUrl(
    'http://192.168.1.10:5173/',
    currentAppBaseUrl('http://localhost:5173', '/'),
  );
  assert.equal(base, 'http://192.168.1.10:5173');
  assert.equal(
    equipmentQrPayload('MON-0001', base),
    'http://192.168.1.10:5173?equipment=MON-0001',
  );
  assert.equal(isLocalOnlyUrl(base), false);
});

test('current LAN address is used when nothing is configured', () => {
  const base = resolveQrBaseUrl(
    '',
    currentAppBaseUrl('http://192.168.1.10:5173', '/'),
  );
  assert.equal(
    equipmentQrPayload('VENT-0002', base),
    'http://192.168.1.10:5173?equipment=VENT-0002',
  );
});

test('hospital domain is used as configured', () => {
  const base = resolveQrBaseUrl(
    'https://negahdar.hospital.local',
    currentAppBaseUrl('http://localhost:5173', '/'),
  );
  assert.equal(
    equipmentQrPayload('MON-0001', base),
    'https://negahdar.hospital.local?equipment=MON-0001',
  );
});

test('localhost is detected for the print warning', () => {
  assert.equal(isLocalOnlyUrl('http://localhost:5173'), true);
  assert.equal(isLocalOnlyUrl('http://127.0.0.1:5173'), true);
  assert.equal(isLocalOnlyUrl('http://192.168.1.10:5173'), false);
});
