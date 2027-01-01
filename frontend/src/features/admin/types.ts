// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// کاربر واردشده — پاسخ POST /api/auth/login (بدون هیچ فیلد رمزی)
export interface AuthUser {
  id: number;
  fullName: string;
  username: string;
  roleId?: number;
  roleName?: string;
  // رمز موقت است و در اولین ورود باید عوض شود (گام ۱۸).
  mustChangePassword?: boolean;
  department?: string | null;
}

export interface RoleItem {
  id: number;
  name: string;
}

export interface UserItem {
  id: number;
  fullName: string;
  username: string;
  mobile: string;
  email?: string | null;
  department?: string | null;
  roleId?: number;
  roleName?: string;
  active: boolean;
  mustChangePassword?: boolean;
}

export interface CreateUserData {
  fullName: string;
  username: string;
  mobile: string;
  email?: string;
  department?: string;
  roleId: number;
  password: string;
}

// ویرایش کاربر؛ رمز عبور اینجا نیست (بازنشانی رمز، فراخوانی جداست).
export interface UpdateUserData {
  fullName: string;
  username: string;
  mobile: string;
  email?: string;
  department?: string;
  roleId: number;
}

// یادآوری سررسید برنامه‌های نت (پیامک/ایمیل) — فقط مدیر سیستم
export type ReminderChannel = 'SMS' | 'EMAIL' | 'BOTH';
export type RecipientMode = 'RESPONSIBLE' | 'SUPERVISOR' | 'BOTH';
export type NotificationStatus =
  | 'SENT'
  | 'FAILED'
  | 'NOT_CONFIGURED'
  | 'DRY_RUN'
  | 'SKIPPED';

export interface ReminderSettings {
  enabled: boolean;
  channel: ReminderChannel;
  daysBefore: number[];
  sendTime: string;
  recipientMode: RecipientMode;
  overdueRepeatDays: number;
  messageTemplate: string;
  dryRun: boolean;
  emailConfigured: boolean;
  smsConfigured: boolean;
}

export type ReminderSettingsUpdate = Omit<
  ReminderSettings,
  'emailConfigured' | 'smsConfigured'
>;

export type EmailSecurityMode = 'STARTTLS' | 'SSL' | 'NONE';

// تنظیم سرور ایمیل داخل برنامه؛ رمز در پاسخ برنمی‌گردد، فقط ثبت بودنش.
export interface EmailSettings {
  host: string;
  port: number;
  username: string;
  passwordSet: boolean;
  mailFrom: string;
  securityMode: EmailSecurityMode;
  configured: boolean;
  fromDatabase: boolean;
}

export interface EmailSettingsUpdate {
  host: string;
  port: number;
  username: string;
  // رمز خالی یعنی رمز قبلی بماند.
  password: string;
  mailFrom: string;
  securityMode: EmailSecurityMode;
}

export interface NotificationLogItem {
  id: number;
  pmPlanId: number | null;
  equipmentName: string | null;
  equipmentCode: string | null;
  dueDate: string | null;
  triggerKey: string;
  recipientName: string | null;
  destination: string | null;
  channel: 'SMS' | 'EMAIL';
  status: NotificationStatus;
  message: string | null;
  errorMessage: string | null;
  createdAt: string | null;
}

export interface ReminderRunResult {
  enabled: boolean;
  plansChecked: number;
  remindersCreated: number;
  sent: number;
  dryRun: number;
  notConfigured: number;
  failed: number;
  skipped: number;
  duplicatesSkipped: number;
}

// آماده‌سازی پایلوت (گام ۲۰)
export interface PilotPermission {
  code: string;
  label: string;
  module: string;
}

export interface PilotRole {
  id: number;
  name: string;
  admin: boolean;
  permissions: string[];
  activeUsers: number;
  totalUsers: number;
}

export interface RolesMatrix {
  permissions: PilotPermission[];
  roles: PilotRole[];
}

export interface UserChangeItem {
  id: number;
  actorName?: string | null;
  targetUsername?: string | null;
  action: string;
  actionLabel: string;
  detail?: string | null;
  createdAt: string;
}

export interface PilotChecklistItem {
  key: string;
  group: string;
  title: string;
  description: string;
  route?: string | null;
  autoSatisfied?: boolean | null;
  autoDetail?: string | null;
  manualDone: boolean;
  done: boolean;
  note?: string | null;
  updatedBy?: string | null;
  updatedAt?: string | null;
}

export interface PilotChecklist {
  items: PilotChecklistItem[];
  doneCount: number;
  totalCount: number;
  percent: number;
}

export interface BackupItem {
  name: string;
  kind: string;
  dbType: string;
  createdAt: string;
  createdBy?: string | null;
  attachmentFiles: number;
  sizeBytes: number;
}

export interface BackupHistoryItem {
  id: number;
  backupName: string;
  kind: string;
  status: string;
  dbType?: string | null;
  sizeBytes: number;
  createdBy?: string | null;
  detail?: string | null;
  createdAt: string;
}

export interface BackupsView {
  settings: {
    dbType: string;
    backupDir: string;
    retention: number;
    scheduleEnabled: boolean;
    note: string;
  };
  backups: BackupItem[];
  history: BackupHistoryItem[];
}

export interface RestoreResult {
  restoredBackup: string;
  preRestoreBackup: string;
  message: string;
}

// آدرس عمومی برنامه برای لینک داخل QR برچسب دستگاه؛ خالی یعنی آدرس فعلی مرورگر.
export interface AppSettings {
  publicBaseUrl: string;
}
