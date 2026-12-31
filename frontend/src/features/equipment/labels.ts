// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

import type { AttachmentDocType, EquipmentStatus } from '@/features/equipment/types.ts';
export const ATTACHMENT_DOC_TYPE_LABELS: Record<AttachmentDocType, string> = {
  EQUIPMENT_PHOTO: 'عکس دستگاه',
  WORK_PHOTO: 'عکس کار',
  BEFORE_PHOTO: 'عکس قبل از تعمیر',
  AFTER_PHOTO: 'عکس بعد از تعمیر',
  MANUAL: 'دفترچه راهنما',
  WARRANTY: 'گارانتی',
  INVOICE: 'فاکتور',
  MINUTES: 'صورت‌جلسه',
  CERTIFICATE: 'گواهی / مجوز',
  SERVICE_REPORT: 'گزارش سرویس / تعمیر',
  CONTRACT: 'قرارداد',
  PM_GUIDE_PHOTO: 'عکس راهنمای مرحله PM',
  PM_RESULT_PHOTO: 'عکس نتیجه مرحله PM',
  OTHER: 'سایر',
};

export const EQUIPMENT_STATUS_LABELS: Record<EquipmentStatus, string> = {
  ACTIVE: 'فعال',
  IN_REPAIR: 'در حال تعمیر',
  STOPPED: 'متوقف',
  RESERVED: 'رزرو شده',
  MISSING: 'پیدا نشد',
  UNABLE_TO_LOCATE: 'UTL — پیدا نشد',
  SCRAPPED: 'اسقاط شده',
};
