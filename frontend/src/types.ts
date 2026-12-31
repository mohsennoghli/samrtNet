// تایپ‌های مطابق قرارداد API بک‌اند
// نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است (مثلاً active نه isActive).

// وضعیت تجهیز
export type EquipmentStatus =
  | 'ACTIVE'
  | 'IN_REPAIR'
  | 'STOPPED'
  | 'RESERVED'
  | 'MISSING'
  | 'UNABLE_TO_LOCATE'
  | 'SCRAPPED';

// نتیجه کالیبراسیون: سبز = قبول، زرد = مشروط، قرمز = رد
export type CalibrationResult = 'GREEN' | 'YELLOW' | 'RED';

export interface EquipmentDocument {
  id: number;
  docType: string;
  filePath: string;
  expiryDate?: string;
}

// عکس و سند پیوست دستگاه یا دستور کار (گام ۴)
export type AttachmentOwnerType =
  | 'EQUIPMENT'
  | 'WORK_ORDER'
  | 'PM_TEMPLATE_STEP'
  | 'PM_EXECUTION_STEP';

export type AttachmentDocType =
  | 'EQUIPMENT_PHOTO'
  | 'WORK_PHOTO'
  | 'BEFORE_PHOTO'
  | 'AFTER_PHOTO'
  | 'MANUAL'
  | 'WARRANTY'
  | 'INVOICE'
  | 'MINUTES'
  | 'CERTIFICATE'
  | 'SERVICE_REPORT'
  | 'CONTRACT'
  | 'PM_GUIDE_PHOTO'
  | 'PM_RESULT_PHOTO'
  | 'OTHER';

export interface AttachmentItem {
  id: number;
  ownerType: AttachmentOwnerType;
  ownerId: number;
  docType: AttachmentDocType;
  description?: string | null;
  originalName: string;
  contentType: string;
  sizeBytes: number;
  image: boolean;
  expiryDate?: string | null;
  uploadedByName?: string | null;
  uploadedAt: string;
  canDelete: boolean;
}

export interface AttachmentListing {
  items: AttachmentItem[];
  canUpload: boolean;
  canDelete: boolean;
  maxSizeBytes: number;
  allowedExtensions: string[];
}

export interface StatusHistory {
  id: number;
  status: EquipmentStatus;
  changedAt: string;
  note?: string;
}

// سابقه تأیید/رد تحویل دستور کار توسط بخش درخواست‌کننده (گام ۶)
export interface WorkOrderAcceptance {
  id: number;
  decision: 'APPROVED' | 'REJECTED';
  decidedById: number;
  decidedByName: string;
  signerName: string;
  reason?: string | null;
  signatureImage?: string | null;
  decidedAt: string;
}

// اعلان داخل برنامه (زنگوله بالای صفحه)
export interface UserNotification {
  id: number;
  title: string;
  message?: string | null;
  workOrderId?: number | null;
  recallId?: number | null;
  serviceContractId?: number | null;
  equipmentId?: number | null;
  loanerAssignmentId?: number | null;
  missingCaseId?: number | null;
  groupActionId?: number | null;
  partId?: number | null;
  read: boolean;
  createdAt: string;
}

export interface WorkOrder {
  id: number;
  woNo: string;
  equipmentId: number;
  equipmentName: string;
  requestId?: number;
  requesterId?: number;
  requesterName?: string;
  type: string;
  assignedToId?: number;
  assignedToName?: string;
  supervisorId?: number;
  supervisorName?: string;
  failureModeId?: number;
  failureCauseId?: number;
  priority: string;
  status: string;
  downtimeHours?: number;
  laborHours?: number;
  openedAt: string;
  closedAt?: string;
  completedAt?: string;
  delayReason?: string;
  completionNotes?: string;
  acceptances?: WorkOrderAcceptance[];
}

// همگام‌سازی آفلاین دستور کار (گام ۵) — مطابق DTOهای بک‌اند
export interface WorkOrderSyncOperation {
  clientOpId: string;
  workOrderId: number;
  action: 'START' | 'COMPLETE' | 'STATUS';
  baseStatus?: string;
  targetStatus?: string;
  occurredAt?: string;
  laborHours?: number;
  completedAt?: string;
  delayReason?: string;
  completionNotes?: string;
}

export interface WorkOrderSyncResult {
  clientOpId: string;
  workOrderId: number;
  outcome: 'APPLIED' | 'ALREADY_APPLIED' | 'CONFLICT' | 'REJECTED';
  message: string;
  serverStatus?: string | null;
  workOrder?: WorkOrder | null;
}

export interface Calibration {
  id: number;
  performedAt: string;
  nextDueDate?: string;
  result: CalibrationResult;
  measuredValue?: string;
  tolerance?: string;
}

export interface PmPlan {
  id: number;
  intervalType: string;
  intervalValue?: number;
  nextDueDate?: string;
  nextDueMeter?: number;
  active: boolean;
}

export interface Equipment {
  id: number;
  code: string;
  name: string;
  categoryId: number;
  categoryName?: string | null;
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model?: string | null;
  serialNo?: string | null;
  udi?: string | null;
  locationId?: number | null;
  locationName?: string | null;
  responsibleUserId?: number | null;
  responsibleUserName?: string | null;
  status: EquipmentStatus;
  purchaseDate?: string | null;
  warrantyEnd?: string | null;
  // خلاصه کلاس خطر و AEM جاری (گام ۸) برای کارت و فهرست دستگاه‌ها
  deviceRiskClass?: DeviceRiskClass | null;
  aemScore?: number | null;
  riskClass?: string | null;
  suggestedPmIntervalDays?: number | null;
  // خلاصه فراخوان‌های باز (گام ۹) برای هشدار روی کارت دستگاه
  openRecallCount?: number;
  openRecallPendingCount?: number;
  openRecallSeverity?: string | null;
  // گارانتی و پوشش جاری (گام ۱۰) برای نشان روی کارت دستگاه
  warrantyStart?: string | null;
  warrantyProvider?: string | null;
  coverageType?: string | null;
  coverageState?: string | null;
  coverageStateLabel?: string | null;
  coverageEnd?: string | null;
  coverageDaysLeft?: number | null;
  coverageVendor?: string | null;
  // دستگاه جایگزین و جابه‌جایی (گام ۱۱) برای نشان روی کارت
  loaner?: boolean;
  loanerState?: string | null;
  loanerStateLabel?: string | null;
  loanerForEquipmentCode?: string | null;
  loanerDepartmentName?: string | null;
  loanerExpectedReturnDate?: string | null;
  loanerOverdue?: boolean;
  hasLoanerCode?: string | null;
  hasLoanerName?: string | null;
  hasLoanerOverdue?: boolean;
  // پیدا نشد و UTL و اسقاط (گام ۱۲) برای نشان روی کارت
  missingCaseId?: number | null;
  missingState?: string | null;
  missingStateLabel?: string | null;
  searchDeadline?: string | null;
  searchOverdue?: boolean;
  daysMissing?: number | null;
  pendingDisposal?: boolean;
  documents?: EquipmentDocument[];
  statusHistory?: StatusHistory[];
  workOrders?: WorkOrder[];
  calibrations?: Calibration[];
  pmPlans?: PmPlan[];
}

// داده فرم ثبت/ویرایش دستگاه — دقیقاً فیلدهای DTO بک‌اند.
// در ثبت، کد خالی یعنی کد خودکار یکتا ساخته شود.
export interface EquipmentFormData {
  code?: string;
  name: string;
  categoryId: number;
  manufacturerId?: number | null;
  model?: string | null;
  serialNo?: string | null;
  udi?: string | null;
  locationId?: number | null;
  responsibleUserId?: number | null;
  status?: EquipmentStatus;
  purchaseDate?: string | null;
  warrantyEnd?: string | null;
}

// ایمپورت دسته‌ای دستگاه‌ها از اکسل — پیش‌نمایش ردیف‌ها قبل از ثبت
export interface EquipmentImportPreviewRow {
  rowNumber: number;
  valid: boolean;
  errors: string[];
  // مقدارهای خوانده‌شده از فایل: code, name, category, manufacturer, model,
  // serialNo, udi, location, responsible, status, purchaseDate, warrantyEnd
  values: Record<string, string>;
}

export interface EquipmentImportPreview {
  fileName: string;
  totalRows: number;
  validCount: number;
  errorCount: number;
  warnings: string[];
  rows: EquipmentImportPreviewRow[];
}

// گزارش نتیجه ثبت ایمپورت: چند ثبت شد، چند رد شد و چرا
export interface EquipmentImportResult {
  createdCount: number;
  errorCount: number;
  notSelectedCount: number;
  created: { rowNumber: number; id: number; code: string; name: string }[];
  skipped: { rowNumber: number; name: string; errors: string[] }[];
}

// گزینه‌های انتخابی فرم دستگاه — پاسخ GET /api/equipment/form-options
export interface EquipmentFormOptions {
  categories: { id: number; code: string; name: string; parentId?: number | null }[];
  manufacturers: { id: number; name: string; country?: string | null }[];
  locations: { id: number; name: string; parentId?: number | null; type?: string | null }[];
  responsibleUsers: { id: number; fullName: string; roleName?: string | null }[];
}

export interface RepairRequest {
  id: number;
  requestNo: string;
  equipmentId: number;
  equipmentName: string;
  requesterId: number;
  requesterName: string;
  supervisorId?: number;
  systemId?: number;
  modeId?: number;
  causeId?: number;
  severity: string;
  description: string;
  status: string;
  rejectionReason?: string;
  createdAt: string;
}

export interface RepairRequestCreateData {
  equipmentId: number;
  requesterId: number;
  supervisorId?: number;
  systemId?: number;
  modeId?: number;
  causeId?: number;
  severity: string;
  description: string;
}

// ---- اعلام اشکالات ----

export type BugSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type BugStatus = 'NEW' | 'IN_REVIEW' | 'ANSWERED' | 'CLOSED';

export interface BugReportReply {
  id: number;
  authorName: string;
  isAdmin: boolean;
  text: string;
  createdAt: string;
}

export interface BugReport {
  id: number;
  title: string;
  section: string;
  severity: BugSeverity;
  description: string;
  reporterId: number;
  reporterName: string;
  status: BugStatus;
  createdAt: string;
  replies: BugReportReply[];
}

export interface BugReportCreateData {
  title: string;
  section: string;
  severity: string;
  description: string;
}

export interface FailureCause {
  id: number;
  code: string;
  name: string;
}

export interface FailureMode {
  id: number;
  code: string;
  name: string;
  causes: FailureCause[];
}

export interface FailureSystem {
  id: number;
  code: string;
  name: string;
  modes: FailureMode[];
}

// برنامه سرویس دوره‌ای (PM) با نام تجهیز — پاسخ GET /api/pm-plans
export interface PmPlanItem {
  id: number;
  equipmentId: number;
  equipmentName: string;
  equipmentCode: string;
  intervalType: string;
  intervalValue?: number;
  nextDueDate?: string;
  nextDueMeter?: number;
  active: boolean;
}

// آمار داشبورد — پاسخ GET /api/dashboard/stats
export interface DashboardStats {
  equipmentTotal: number;
  openWorkOrders: number;
  overduePmPlans: number;
  calibrationsDueSoon: number;
  newRepairRequests: number;
  // هشدار پیدا‌نشده و UTL داشبورد (گام ۱۲)
  missingSearching: number;
  missingOverdueSearches: number;
  utlEquipment: number;
  pendingDisposals: number;
}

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

// گزارش اعتباربخشی — پاسخ GET /api/reports/accreditation
// نگاشت‌ها string->number هستند؛ کلیدها همان مقادیری‌اند که بک‌اند می‌فرستد.
export interface AccreditationReport {
  equipmentTotal: number;
  equipmentByStatus: Record<string, number>;
  riskClassCounts: Record<string, number>;
  deviceRiskClassCounts: Record<string, number>;
  aemDecisionCounts: Record<string, number>;
  calibrationResults: Record<string, number>;
  pmTotal: number;
  pmOverdue: number;
  pmDueIn30Days: number;
  openRecalls: number;
  contractsExpiringIn90Days: number;
  openWorkOrdersByStatus: Record<string, number>;
}

// بسته اسناد اعتباربخشی (گام ۱۷) — پاسخ GET /api/reports/accreditation/pack
export interface AccreditationSettings {
  hospitalName: string;
  unitName: string;
  canEdit: boolean;
}

export interface AccreditationOption {
  id: number;
  name: string;
  equipmentCount: number;
}

export interface AccreditationOptions {
  locations: AccreditationOption[];
  categories: AccreditationOption[];
  settings: AccreditationSettings;
}

export interface AccreditationIndicator {
  key: string;
  label: string;
  value: string;
  definition: string;
  alert: boolean;
}

export type AccreditationChecklistStatus = 'COMPLETE' | 'INCOMPLETE' | 'OVERDUE';

export interface AccreditationChecklistItem {
  key: string;
  title: string;
  status: AccreditationChecklistStatus;
  total: number;
  okCount: number;
  issueCount: number;
  overdueCount: number;
  detail: string;
  fixRoute: string;
  fixLabel: string;
  samples: string[];
}

export interface AccreditationAttachment {
  id: number;
  equipmentId?: number | null;
  equipmentCode: string;
  equipmentName: string;
  ownerLabel: string;
  docType: string;
  docTypeLabel: string;
  originalName: string;
  description?: string | null;
  sizeBytes: number;
  expiryDate?: string | null;
  expired: boolean;
  uploadedAt?: string | null;
  uploadedByName?: string | null;
}

export interface AccreditationPack {
  generatedAt: string;
  generatedJalali: string;
  from: string;
  to: string;
  fromJalali: string;
  toJalali: string;
  locationName?: string | null;
  categoryName?: string | null;
  settings: AccreditationSettings;
  readinessPct: number;
  indicators: AccreditationIndicator[];
  checklist: AccreditationChecklistItem[];
  attachments: AccreditationAttachment[];
  notes: string[];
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

// دستیار هوشمند فاز ۲ (چت)
export interface AssistantChatAction {
  type:
    | 'work-order'
    | 'repair-request'
    | 'equipment'
    | 'equipment-list'
    | 'report'
    | 'prediction'
    | 'users'
    | 'confirm'
    | 'cancel';
  label: string;
  workOrderId: number | null;
  equipmentId: number | null;
  repairRequestId: number | null;
}

export interface AssistantChatResponse {
  reply: string;
  actions: AssistantChatAction[];
}

// سابقه تغییر اقدام مهم دستیار چتی (گام ۱۸)؛ بدون هیچ رمزی.
export interface AssistantHistoryItem {
  id: number;
  entityType: string;
  entityId: number | null;
  entityLabel: string;
  fieldName: string | null;
  oldValue: string | null;
  newValue: string | null;
  summary: string;
  actorName: string;
  createdAt: string;
}

// فرمان صوتی آفلاین: تبدیل صدا به متن با مدل محلی در ai-service پایتون.
export interface VoiceStatus {
  available: boolean;
  model: string;
  reason: string | null;
}

export interface TranscribeResponse {
  text: string;
  model: string;
}

// تحلیل و پیش‌بینی سرویس پایتون (ai-service) — مسیر /ai در فرانت‌اند
export interface AiMtbfRow {
  equipment_id: number;
  equipment_name: string;
  failures: number;
  mtbf_days: number | null;
}

export interface AiParetoRow {
  cause: string;
  failures: number;
  share_pct: number;
  cumulative_pct: number;
}

export interface AiPrediction {
  equipment_id: number;
  equipment_name: string;
  next_service_date: string | null;
  overdue: boolean;
  days_until_service: number | null;
  risk_score: number;
  explanation: string;
}

export interface AiHistoryRecent {
  wo_no: string;
  opened_at: string | null;
  status: string;
}

export interface AiEquipmentHistory {
  equipment_id: number;
  equipment_name: string;
  total_work_orders: number;
  by_status: Record<string, number>;
  recent: AiHistoryRecent[];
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

// چک‌لیست PM تصویری مرحله‌ای (گام ۷)
export type PmStepResultType = 'PASS_FAIL' | 'MEASUREMENT' | 'TEXT';
export type PmStepOutcome =
  | 'PENDING'
  | 'PASSED'
  | 'FAILED'
  | 'IN_RANGE'
  | 'OUT_OF_RANGE'
  | 'RECORDED';
export type PmChecklistExecutionStatus =
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'COMPLETED_WITH_ISSUES';

export interface PmChecklistStep {
  id: number;
  sortOrder: number;
  title: string;
  description?: string | null;
  resultType: PmStepResultType;
  unit?: string | null;
  minValue?: number | null;
  maxValue?: number | null;
  photoRequired: boolean;
  guidePhotoIds: number[];
}

export interface PmChecklistTemplate {
  id: number;
  name: string;
  categoryId?: number | null;
  categoryName?: string | null;
  model?: string | null;
  description?: string | null;
  active: boolean;
  canManage: boolean;
  steps: PmChecklistStep[];
}

export interface PmChecklistStepInput {
  id?: number | null;
  title: string;
  description?: string | null;
  resultType: PmStepResultType;
  unit?: string | null;
  minValue?: number | null;
  maxValue?: number | null;
  photoRequired: boolean;
}

export interface PmChecklistTemplateInput {
  name: string;
  categoryId?: number | null;
  model?: string | null;
  description?: string | null;
  active: boolean;
  steps: PmChecklistStepInput[];
}

export interface PmChecklistStepResult {
  id: number;
  templateStepId?: number | null;
  sortOrder: number;
  title: string;
  description?: string | null;
  resultType: PmStepResultType;
  unit?: string | null;
  minValue?: number | null;
  maxValue?: number | null;
  photoRequired: boolean;
  guidePhotoIds: number[];
  outcome: PmStepOutcome;
  passed?: boolean | null;
  measuredValue?: number | null;
  textValue?: string | null;
  note?: string | null;
  warning: boolean;
  recordedByName?: string | null;
  recordedAt?: string | null;
  photoIds: number[];
  correctiveWorkOrderId?: number | null;
  correctiveWorkOrderNo?: string | null;
}

export interface PmChecklistExecution {
  id: number;
  templateId: number;
  templateName: string;
  equipmentId: number;
  equipmentName: string;
  equipmentCode: string;
  workOrderId?: number | null;
  workOrderNo?: string | null;
  status: PmChecklistExecutionStatus;
  performedByName?: string | null;
  startedAt: string;
  completedAt?: string | null;
  notes?: string | null;
  totalSteps: number;
  recordedCount: number;
  issueCount: number;
  canExecute: boolean;
  steps: PmChecklistStepResult[];
}

// ---- کلاس خطر و AEM دستگاه‌ها (گام ۸) ----

// کلاس خطر خود دستگاه پزشکی: I کم‌خطرترین تا III پرخطرترین
export type DeviceRiskClass = 'CLASS_I' | 'CLASS_IIA' | 'CLASS_IIB' | 'CLASS_III';

export interface RiskAssessment {
  id: number;
  deviceRiskClass?: DeviceRiskClass | null;
  deviceRiskClassLabel?: string | null;
  functionScore?: number | null;
  physicalRiskScore?: number | null;
  maintenanceNeedScore?: number | null;
  failureHistoryScore?: number | null;
  aemScore?: number | null;
  riskClass: string;
  aemDecision: string;
  suggestedPmIntervalDays?: number | null;
  intervalExplanationFa?: string | null;
  note?: string | null;
  assessedByName?: string | null;
  assessedAt: string;
}

export interface RiskRow {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  categoryName?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  status: string;
  assessed: boolean;
  highRisk: boolean;
  assessment?: RiskAssessment | null;
  pmPlanId?: number | null;
  currentPmIntervalDays?: number | null;
  nextPmDueDate?: string | null;
  pmOverdue: boolean;
  pmOverdueDays?: number | null;
}

export interface EquipmentRisk {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  canEdit: boolean;
  repairWorkOrdersLast12Months: number;
  suggestedFailureHistoryScore: number;
  current: RiskRow;
  history: RiskAssessment[];
}

export interface RiskAssessmentInput {
  deviceRiskClass: DeviceRiskClass;
  functionScore: number;
  physicalRiskScore: number;
  maintenanceNeedScore: number;
  failureHistoryScore: number;
  note?: string | null;
}

export interface ApplyPmIntervalResult {
  equipmentId: number;
  pmPlanId: number;
  created: boolean;
  previousIntervalDays?: number | null;
  appliedIntervalDays: number;
  nextDueDate?: string | null;
  messageFa: string;
}

export interface RiskReport {
  equipmentTotal: number;
  assessedTotal: number;
  unassessedTotal: number;
  averageAemScore?: number | null;
  deviceClassCounts: Record<string, number>;
  riskClassCounts: Record<string, number>;
  aemDecisionCounts: Record<string, number>;
  highRiskDevices: RiskRow[];
  overduePmHighRiskDevices: RiskRow[];
  unassessedDevices: RiskRow[];
}

// ---- فراخوان (Recall) دستگاه و قطعه (گام ۹) ----

export type RecallSourceType = 'MANUFACTURER' | 'MINISTRY' | 'INTERNAL';
export type RecallSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type RecallActionStatus =
  | 'IDENTIFIED'
  | 'OUT_OF_SERVICE'
  | 'CORRECTED'
  | 'RETURNED_TO_SERVICE';

export interface RecallCriteria {
  manufacturerId?: number | null;
  model?: string | null;
  serialNos?: string | null;
  serialFrom?: string | null;
  serialTo?: string | null;
  partId?: number | null;
  affectedPartName?: string | null;
  equipmentIds?: number[];
}

export interface RecallCreateData {
  referenceNo: string;
  sourceType: RecallSourceType;
  source?: string | null;
  title: string;
  description?: string | null;
  severity: RecallSeverity;
  requiredAction: string;
  issuedDate?: string | null;
  deadline: string;
  criteria: RecallCriteria;
}

export interface RecallUpdateData {
  referenceNo: string;
  sourceType: RecallSourceType;
  source?: string | null;
  title: string;
  description?: string | null;
  severity: RecallSeverity;
  requiredAction: string;
  issuedDate?: string | null;
  deadline: string;
}

export interface RecallMatchItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  equipmentStatus: string;
  matchReason: string;
}

export interface RecallPreview {
  matches: RecallMatchItem[];
  summary: string;
}

export interface RecallHistoryItem {
  id: number;
  actionStatus: RecallActionStatus;
  actionStatusLabel: string;
  changedByName?: string | null;
  changedAt: string;
  note?: string | null;
}

export interface RecallEquipmentItem {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  locationName?: string | null;
  equipmentStatus: string;
  actionStatus: RecallActionStatus;
  actionStatusLabel: string;
  responsibleUserId?: number | null;
  responsibleUserName?: string | null;
  matchReason?: string | null;
  identifiedAt: string;
  statusChangedAt: string;
  statusChangedByName?: string | null;
  note?: string | null;
  workOrderId?: number | null;
  history: RecallHistoryItem[];
}

export interface RecallNoticeSummary {
  inAppCount: number;
  emailSmsLogCount: number;
  logStatusCounts: Record<string, number>;
  summary: string;
}

export interface RecallSummary {
  id: number;
  referenceNo: string;
  sourceType: RecallSourceType;
  sourceTypeLabel: string;
  source?: string | null;
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model?: string | null;
  serialNos?: string | null;
  serialFrom?: string | null;
  serialTo?: string | null;
  partId?: number | null;
  partName?: string | null;
  affectedPartName?: string | null;
  title: string;
  description?: string | null;
  severity: RecallSeverity;
  severityLabel: string;
  requiredAction?: string | null;
  issuedAt: string;
  deadline?: string | null;
  status: 'OPEN' | 'CLOSED';
  statusLabel: string;
  overdue: boolean;
  daysLeft?: number | null;
  equipmentCount: number;
  identifiedCount: number;
  outOfServiceCount: number;
  correctedCount: number;
  returnedCount: number;
  pendingCount: number;
  createdByName?: string | null;
  createdAt: string;
  closedByName?: string | null;
  closedAt?: string | null;
  closeNote?: string | null;
}

export interface RecallNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  errorMessage?: string | null;
  createdAt: string;
}

export interface RecallDetail {
  recall: RecallSummary;
  equipment: RecallEquipmentItem[];
  noticeLogs: RecallNoticeLog[];
  canManage: boolean;
}

export interface RecallCreateResult {
  detail: RecallDetail;
  notice: RecallNoticeSummary;
}

export interface RecallReport {
  totalRecalls: number;
  openRecalls: number;
  closedRecalls: number;
  overdueOpenRecalls: number;
  dueWithin7Days: number;
  pendingEquipment: number;
  outOfServiceEquipment: number;
  openBySeverity: Record<string, number>;
  openBySource: Record<string, number>;
  equipmentByActionStatus: Record<string, number>;
  openList: RecallSummary[];
  overdueList: RecallSummary[];
}

export interface RecallOptions {
  manufacturers: { id: number; name: string; country?: string | null }[];
  parts: { id: number; code: string; name: string; currentStock: number }[];
  users: { id: number; fullName: string; roleName?: string | null }[];
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
  }[];
}

export interface EquipmentRecallItem {
  recallId: number;
  itemId: number;
  referenceNo: string;
  title: string;
  severity: RecallSeverity;
  severityLabel: string;
  sourceTypeLabel: string;
  deadline?: string | null;
  overdue: boolean;
  recallStatus: 'OPEN' | 'CLOSED';
  actionStatus: RecallActionStatus;
  actionStatusLabel: string;
  requiredAction?: string | null;
  responsibleUserName?: string | null;
  statusChangedAt: string;
}

export interface EquipmentRecalls {
  equipmentId: number;
  openCount: number;
  openPendingCount: number;
  highestOpenSeverity?: string | null;
  items: EquipmentRecallItem[];
}

// ---- قرارداد سرویس و گارانتی (گام ۱۰) ----

export type ServiceLevel = 'BASIC' | 'STANDARD' | 'PREMIUM' | 'FULL';
export type ContractStatus = 'ACTIVE' | 'TERMINATED' | 'RENEWED';

export interface ContractEquipmentInput {
  equipmentId: number;
  allocatedAmount?: number | null;
}

export interface ContractSaveData {
  contractNo: string;
  title?: string | null;
  vendorName: string;
  vendorContactName?: string | null;
  vendorPhone?: string | null;
  vendorEmail?: string | null;
  startDate: string;
  endDate: string;
  amount: number;
  serviceLevel?: string | null;
  responseTimeHours?: number | null;
  coversParts?: boolean;
  coversLabor?: boolean;
  coversLoaner?: boolean;
  coversPm?: boolean;
  installmentCount?: number | null;
  notes?: string | null;
  equipment: ContractEquipmentInput[];
}

export interface ContractSummary {
  id: number;
  contractNo: string;
  title?: string | null;
  vendorName: string;
  vendorContactName?: string | null;
  vendorPhone?: string | null;
  vendorEmail?: string | null;
  startDate: string;
  endDate: string;
  amount: number;
  annualCost: number;
  serviceLevel: ServiceLevel;
  serviceLevelLabel: string;
  responseTimeHours?: number | null;
  coversParts: boolean;
  coversLabor: boolean;
  coversLoaner: boolean;
  coversPm: boolean;
  installmentCount: number;
  paidInstallments: number;
  unpaidInstallments: number;
  overdueInstallments: number;
  paidAmount: number;
  unpaidAmount: number;
  status: ContractStatus;
  statusLabel: string;
  expiryState: string;
  expiryStateLabel: string;
  daysLeft: number;
  equipmentCount: number;
  equipmentCodes: string[];
  previousContractId?: number | null;
  previousContractNo?: string | null;
  nextContractId?: number | null;
  nextContractNo?: string | null;
  notes?: string | null;
  createdByName?: string | null;
  createdAt: string;
  terminatedByName?: string | null;
  terminatedAt?: string | null;
  terminationReason?: string | null;
}

export interface ContractEquipmentItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  coverFrom?: string | null;
  coverTo?: string | null;
  allocatedAmount?: number | null;
  shareAmount: number;
  annualShare: number;
}

export interface ContractInstallment {
  id: number;
  installmentNo: number;
  dueDate: string;
  amount: number;
  paid: boolean;
  paidDate?: string | null;
  overdue: boolean;
  note?: string | null;
}

export interface ContractHistoryItem {
  id: number;
  action: string;
  actionLabel: string;
  relatedContractId?: number | null;
  relatedContractNo?: string | null;
  changedByName?: string | null;
  changedAt: string;
  note?: string | null;
}

export interface ContractNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  errorMessage?: string | null;
  createdAt: string;
}

export interface ContractDetail {
  contract: ContractSummary;
  equipment: ContractEquipmentItem[];
  installments: ContractInstallment[];
  history: ContractHistoryItem[];
  noticeLogs: ContractNoticeLog[];
  canManage: boolean;
}

export interface ContractNoticeSummary {
  inAppCount: number;
  emailSmsLogCount: number;
  logStatusCounts: Record<string, number>;
  summary: string;
}

export interface ContractNotifyResult {
  detail: ContractDetail;
  notice: ContractNoticeSummary;
}

export interface WarrantyItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  warrantyStart?: string | null;
  warrantyEnd?: string | null;
  provider?: string | null;
  terms?: string | null;
  daysLeft?: number | null;
  state: string;
  stateLabel: string;
}

export interface EquipmentContractItem {
  contractId: number;
  contractNo: string;
  title?: string | null;
  vendorName: string;
  startDate: string;
  endDate: string;
  amount: number;
  shareAmount: number;
  annualShare: number;
  serviceLevelLabel: string;
  responseTimeHours?: number | null;
  coversParts: boolean;
  coversLabor: boolean;
  coversLoaner: boolean;
  coversPm: boolean;
  status: ContractStatus;
  statusLabel: string;
  expiryState: string;
  expiryStateLabel: string;
  daysLeft: number;
  previousContractNo?: string | null;
}

export interface EquipmentContracts {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  coverageType: string;
  coverageState: string;
  coverageStateLabel: string;
  coverageEnd?: string | null;
  daysLeft?: number | null;
  coverageVendor?: string | null;
  currentAnnualCost: number;
  totalContractCost: number;
  warranty: WarrantyItem;
  contracts: EquipmentContractItem[];
  warrantyNoticeLogs: ContractNoticeLog[];
  canManage: boolean;
}

export interface WarrantyNotifyResult {
  equipment: EquipmentContracts;
  notice: ContractNoticeSummary;
}

export interface WarrantyUpdateData {
  warrantyStart?: string | null;
  warrantyEnd?: string | null;
  warrantyProvider?: string | null;
  warrantyTerms?: string | null;
}

export interface ContractYearCost {
  year: number;
  amount: number;
  contractCount: number;
}

export interface ContractReport {
  totalContracts: number;
  activeContracts: number;
  terminatedContracts: number;
  renewedContracts: number;
  expiringIn90: number;
  expiringIn30: number;
  expiringIn7: number;
  expiredContracts: number;
  upcomingContracts: number;
  totalActiveAmount: number;
  annualCostActive: number;
  unpaidInstallments: number;
  overdueInstallments: number;
  unpaidAmount: number;
  warrantiesTotal: number;
  warrantiesActive: number;
  warrantiesExpiringIn90: number;
  warrantiesExpired: number;
  annualCostByVendor: Record<string, number>;
  annualCosts: ContractYearCost[];
  expiringList: ContractSummary[];
  expiredList: ContractSummary[];
  warrantyExpiringList: WarrantyItem[];
}

export interface ContractOptions {
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
    locationName?: string | null;
  }[];
}

// ---- دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها (گام ۱۱) ----

export interface LoanerPoolItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  categoryName?: string | null;
  status: string;
  state: string;
  stateLabel: string;
  currentLocationName?: string | null;
  homeLocationName?: string | null;
  responsibleUserName?: string | null;
  openAssignmentId?: number | null;
  loanerForEquipmentCode?: string | null;
  loanerForEquipmentName?: string | null;
  departmentName?: string | null;
  receiverName?: string | null;
  assignedAt?: string | null;
  expectedReturnDate?: string | null;
  daysLeft?: number | null;
  overdue: boolean;
  totalAssignments: number;
}

export interface LoanerAssignment {
  id: number;
  brokenEquipmentId: number;
  brokenEquipmentCode: string;
  brokenEquipmentName: string;
  loanerEquipmentId: number;
  loanerEquipmentCode: string;
  loanerEquipmentName: string;
  workOrderId?: number | null;
  workOrderNo?: string | null;
  departmentLocationId?: number | null;
  departmentName?: string | null;
  assignedAt: string;
  expectedReturnDate?: string | null;
  daysLeft?: number | null;
  overdue: boolean;
  state: string;
  stateLabel: string;
  deliveredByName?: string | null;
  receiverUserId?: number | null;
  receiverName?: string | null;
  receiverSignature?: string | null;
  handoverNote?: string | null;
  returnedAt?: string | null;
  returnedByName?: string | null;
  returnReceiverName?: string | null;
  returnSignature?: string | null;
  returnCondition?: string | null;
  returnConditionLabel?: string | null;
  returnNote?: string | null;
  durationDays?: number | null;
}

export interface EquipmentTransfer {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  fromLocationId?: number | null;
  fromLocationName?: string | null;
  toLocationId: number;
  toLocationName: string;
  reason: string;
  reasonLabel: string;
  reasonNote?: string | null;
  responsibleUserId?: number | null;
  responsibleUserName?: string | null;
  receiverName?: string | null;
  loanerAssignmentId?: number | null;
  transferredAt: string;
}

export interface LoanerReport {
  poolTotal: number;
  available: number;
  inUse: number;
  outOfService: number;
  openAssignments: number;
  overdueAssignments: number;
  dueInOneDay: number;
  returnedAssignments: number;
  damagedReturns: number;
  transfersTotal: number;
  overdueList: LoanerAssignment[];
  openList: LoanerAssignment[];
}

export interface LoanerNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt?: string | null;
}

export interface LoanerAssignmentDetail {
  assignment: LoanerAssignment;
  noticeLogs: LoanerNoticeLog[];
}

export interface LoanerNotifyResult {
  assignment: LoanerAssignment;
  notice: {
    inAppCreated: number;
    logsCreated: number;
    logs: LoanerNoticeLog[];
  };
}

export interface EquipmentLoaner {
  equipmentId: number;
  loaner: boolean;
  state?: string | null;
  stateLabel?: string | null;
  homeLocationName?: string | null;
  currentLocationName?: string | null;
  openAsLoaner?: LoanerAssignment | null;
  openAsBroken?: LoanerAssignment | null;
  asLoanerHistory: LoanerAssignment[];
  asBrokenHistory: LoanerAssignment[];
  transfers: EquipmentTransfer[];
}

export interface LoanerOptions {
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
    locationName?: string | null;
    loaner: boolean;
    loanerState?: string | null;
  }[];
  locations: {
    id: number;
    name: string;
    parentId?: number | null;
    type: string;
  }[];
  users: { id: number; fullName: string; roleName?: string | null }[];
  workOrders: {
    id: number;
    woNo: string;
    equipmentId: number;
    equipmentCode: string;
    equipmentName: string;
    status: string;
  }[];
}

// ---- «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲) ----

export interface MissingCase {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  categoryName?: string | null;
  equipmentStatus: string;
  state: string;
  stateLabel: string;
  previousStatus?: string | null;
  lastKnownLocationId?: number | null;
  lastKnownLocationName?: string | null;
  lastSeenDate?: string | null;
  reportedById?: number | null;
  reportedByName?: string | null;
  reportedAt: string;
  description?: string | null;
  searchResponsibleId?: number | null;
  searchResponsibleName?: string | null;
  searchDeadline: string;
  daysLeft?: number | null;
  overdue: boolean;
  daysMissing: number;
  attemptCount: number;
  foundAt?: string | null;
  foundByName?: string | null;
  foundLocationName?: string | null;
  foundCondition?: string | null;
  foundConditionLabel?: string | null;
  foundNote?: string | null;
  utlAt?: string | null;
  utlApprovedByName?: string | null;
  utlNote?: string | null;
  responsibleUserName?: string | null;
}

export interface SearchAttempt {
  id: number;
  caseId: number;
  attemptedByName?: string | null;
  attemptedAt: string;
  method: string;
  methodLabel: string;
  searchedLocationName?: string | null;
  searchedPlace?: string | null;
  resultNote?: string | null;
}

export interface MissingHistoryItem {
  id: number;
  eventType: string;
  eventLabel: string;
  actorName?: string | null;
  note?: string | null;
  createdAt: string;
}

export interface MissingNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt?: string | null;
}

export interface MissingCaseDetail {
  missingCase: MissingCase;
  attempts: SearchAttempt[];
  history: MissingHistoryItem[];
  noticeLogs: MissingNoticeLog[];
}

export interface DisposalRecord {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  missingCaseId?: number | null;
  state: string;
  stateLabel: string;
  reason: string;
  reasonLabel: string;
  reasonNote?: string | null;
  requestedById?: number | null;
  requestedByName?: string | null;
  requestedAt: string;
  decidedByName?: string | null;
  decidedAt?: string | null;
  decisionNote?: string | null;
}

export interface MissingReport {
  searching: number;
  overdueSearches: number;
  dueInOneDay: number;
  utl: number;
  found: number;
  scrappedFromMissing: number;
  pendingDisposals: number;
  approvedDisposals: number;
  rejectedDisposals: number;
  totalCases: number;
  alertList: MissingCase[];
  openList: MissingCase[];
}

export interface MissingNotifyResult {
  missingCase: MissingCase;
  notice: {
    inAppCreated: number;
    logsCreated: number;
    logs: MissingNoticeLog[];
  };
}

export interface EquipmentMissing {
  equipmentId: number;
  equipmentStatus: string;
  openCase?: MissingCase | null;
  cases: MissingCase[];
  disposals: DisposalRecord[];
}

export interface MissingOptions {
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
    locationName?: string | null;
    responsibleUserName?: string | null;
  }[];
  locations: {
    id: number;
    name: string;
    parentId?: number | null;
    type: string;
  }[];
  users: { id: number; fullName: string; roleName?: string | null }[];
}

// اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳)
export interface SameModelGroupKey {
  manufacturerId?: number | null;
  model: string;
  categoryId?: number | null;
}

export interface SameModelGroupSummary {
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model: string;
  categoryId?: number | null;
  categoryName?: string | null;
  equipmentCount: number;
  locationNames: string[];
  statusCounts: { status: string; statusLabel: string; count: number }[];
  pmOverdue: number;
  pmDueSoon: number;
  pmWithoutPlan: number;
  openPmWorkOrders: number;
  recentFailures90d: number;
  totalFailures: number;
  partsCostTotal: number;
  lastFailureAt?: string | null;
}

export interface SameModelMember {
  equipmentId: number;
  code: string;
  name: string;
  serialNo?: string | null;
  status: string;
  statusLabel: string;
  locationName?: string | null;
  responsibleUserId?: number | null;
  responsibleName?: string | null;
  pmPlanId?: number | null;
  pmIntervalDays?: number | null;
  pmNextDueDate?: string | null;
  pmDaysLeft?: number | null;
  pmState: string;
  pmStateLabel: string;
  openPmWorkOrderNo?: string | null;
  failures12m: number;
  lastFailureAt?: string | null;
  partsCost: number;
}

export interface SameModelRecentFailure {
  workOrderId: number;
  woNo: string;
  equipmentCode: string;
  equipmentName: string;
  failureModeName?: string | null;
  failureCauseName?: string | null;
  status: string;
  openedAt: string;
  partsCost: number;
}

export interface SameModelAction {
  id: number;
  actionType: string;
  actionTypeLabel: string;
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model: string;
  categoryId?: number | null;
  categoryName?: string | null;
  title?: string | null;
  message?: string | null;
  summary?: string | null;
  equipmentCodes?: string | null;
  inAppCount: number;
  noticeCount: number;
  actorName?: string | null;
  createdAt: string;
}

export interface SameModelNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt: string;
}

export interface SameModelGroupDetail {
  summary: SameModelGroupSummary;
  members: SameModelMember[];
  recentFailures: SameModelRecentFailure[];
  actions: SameModelAction[];
  noticeLogs: SameModelNoticeLog[];
  defaultAlertTitle: string;
  defaultAlertMessage: string;
}

export interface EquipmentSameModelGroup {
  hasGroup: boolean;
  summary?: SameModelGroupSummary | null;
  peers: SameModelMember[];
}

export interface SameModelPreviewRow {
  equipmentId: number;
  code: string;
  name: string;
  statusLabel: string;
  locationName?: string | null;
  action: string;
  actionLabel: string;
  reason: string;
}

export interface SameModelPreview {
  summary: SameModelGroupSummary;
  rows: SameModelPreviewRow[];
  willApply: number;
  willSkip: number;
}

export interface SameModelRecipient {
  userId: number;
  fullName: string;
  roleName?: string | null;
  hasMobile: boolean;
  hasEmail: boolean;
  equipmentCodes: string[];
}

export interface SameModelAlertPreview {
  summary: SameModelGroupSummary;
  rows: SameModelPreviewRow[];
  recipients: SameModelRecipient[];
  willApply: number;
  willSkip: number;
}

export interface SameModelActionResult {
  action: SameModelAction;
  rows: SameModelPreviewRow[];
  applied: number;
  skipped: number;
  createdWorkOrderNos: string[];
}

export interface SameModelAlertResult {
  action: SameModelAction;
  rows: SameModelPreviewRow[];
  inAppCount: number;
  noticeLogs: SameModelNoticeLog[];
}

export interface SameModelReport {
  groupCount: number;
  multiGroupCount: number;
  equipmentInGroups: number;
  pmOverdue: number;
  pmDueSoon: number;
  pmWithoutPlan: number;
  recentFailures90d: number;
  partsCostTotal: number;
  groups: SameModelGroupSummary[];
  recentActions: SameModelAction[];
}

export interface SameModelOptions {
  technicians: { id: number; fullName: string; roleName?: string | null }[];
}

// ---- انبار قطعات کامل (گام ۱۴) ----

export interface InventoryOptions {
  users: { id: number; fullName: string; roleName?: string | null }[];
  equipment: {
    id: number;
    code: string;
    name: string;
    locationName?: string | null;
  }[];
  categories: string[];
  units: string[];
}

export interface PartSummary {
  id: number;
  code: string;
  name: string;
  category?: string | null;
  compatibleManufacturer?: string | null;
  compatibleModel?: string | null;
  unit: string;
  storageLocation?: string | null;
  purchasePrice?: number | null;
  averagePrice?: number | null;
  minStock: number;
  currentStock: number;
  stockValue: number;
  stockState: string;
  stockStateLabel: string;
  supplierName?: string | null;
  warehouseResponsibleId?: number | null;
  warehouseResponsibleName?: string | null;
  description?: string | null;
  equipmentCount: number;
  equipmentCodes: string[];
  openOrderQty: number;
  lastMovementAt?: string | null;
}

export interface PartEquipmentLink {
  equipmentId: number;
  code: string;
  name: string;
  locationName?: string | null;
  note?: string | null;
}

export interface InventoryMovement {
  id: number;
  type: string;
  typeLabel: string;
  qty: number;
  unitPrice?: number | null;
  balanceAfter?: number | null;
  reason?: string | null;
  workOrderId?: number | null;
  workOrderNo?: string | null;
  orderNo?: string | null;
  createdByName?: string | null;
  createdAt: string;
}

export interface PartConsumption {
  id: number;
  workOrderId: number;
  workOrderNo: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  locationName?: string | null;
  partId: number;
  partCode: string;
  partName: string;
  unit: string;
  qty: number;
  returnedQty: number;
  netQty: number;
  unitPrice?: number | null;
  netCost: number;
  note?: string | null;
  createdByName?: string | null;
  createdAt?: string | null;
}

export interface InventoryNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt: string;
}

export interface PartOrder {
  id: number;
  orderNo: string;
  partId: number;
  partCode: string;
  partName: string;
  unit: string;
  supplierName: string;
  supplierContact?: string | null;
  orderedQty: number;
  receivedQty: number;
  remainingQty: number;
  unitPrice?: number | null;
  totalAmount: number;
  expectedDate?: string | null;
  status: string;
  statusLabel: string;
  overdue: boolean;
  note?: string | null;
  createdByName?: string | null;
  createdAt: string;
}

export interface PartDetail {
  part: PartSummary;
  equipment: PartEquipmentLink[];
  movements: InventoryMovement[];
  orders: PartOrder[];
  consumptions: PartConsumption[];
  noticeLogs: InventoryNoticeLog[];
}

export interface PartAlertResult {
  partId: number;
  partCode: string;
  inAppCount: number;
  logs: InventoryNoticeLog[];
  message: string;
}

export interface WorkOrderParts {
  workOrderId: number;
  workOrderNo: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  status: string;
  items: PartConsumption[];
  totalCost: number;
}

export interface EquipmentParts {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  relatedParts: PartSummary[];
  consumptions: PartConsumption[];
  totalCost: number;
}

export interface InventoryReport {
  from: string;
  to: string;
  partCount: number;
  lowCount: number;
  outCount: number;
  stockValue: number;
  openOrderCount: number;
  openOrderQty: number;
  openOrderAmount: number;
  periodConsumedQty: number;
  periodReturnedQty: number;
  periodNetQty: number;
  periodNetCost: number;
  periodPurchaseAmount: number;
  valueByCategory: {
    category: string;
    partCount: number;
    stockValue: number;
  }[];
  consumption: {
    partId: number;
    partCode: string;
    partName: string;
    unit: string;
    consumedQty: number;
    returnedQty: number;
    netQty: number;
    netCost: number;
  }[];
  topConsumed: InventoryReport['consumption'];
  costByEquipment: {
    equipmentId: number;
    equipmentCode: string;
    equipmentName: string;
    locationName?: string | null;
    consumptionCount: number;
    netQty: number;
    netCost: number;
  }[];
  costByLocation: {
    locationName: string;
    consumptionCount: number;
    netQty: number;
    netCost: number;
  }[];
  lowStock: PartSummary[];
  openOrders: PartOrder[];
}

// ---- تعمیر در برابر تعویض و بازسازی (گام ۱۵) ----

export type LifecycleDecisionType =
  | 'CONTINUE_REPAIR'
  | 'OVERHAUL'
  | 'REPLACE'
  | 'SCRAP';

export interface LifecycleOptions {
  locations: { id: number; name: string }[];
  recommendations: { value: LifecycleDecisionType; label: string }[];
  riskClasses: string[];
}

export interface LifecycleStats {
  equipmentTotal: number;
  continueRepair: number;
  overhaul: number;
  replace: number;
  scrap: number;
  candidates: number;
  accumulatedCostTotal: number;
  last12CostTotal: number;
  replacementBudget: number;
  decisionsTotal: number;
  withoutPurchasePrice: number;
  withoutReplacementCost: number;
  withoutExpectedLife: number;
}

export interface LifecycleDecisionItem {
  id: number;
  decision: LifecycleDecisionType;
  decisionLabel: string;
  suggestedDecision?: LifecycleDecisionType | null;
  suggestedDecisionLabel?: string | null;
  reason: string;
  decidedByName?: string | null;
  decidedAt: string;
}

export interface LifecycleRow {
  equipmentId: number;
  code: string;
  name: string;
  manufacturerName?: string | null;
  model?: string | null;
  locationId?: number | null;
  locationName?: string | null;
  status: string;
  statusLabel: string;
  purchaseDate?: string | null;
  purchasePrice?: number | null;
  expectedLifeYears?: number | null;
  replacementCost?: number | null;
  ageYears?: number | null;
  remainingLifeYears?: number | null;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  accumulatedCost: number;
  last12Cost: number;
  last12PartsCost: number;
  last12LaborCost: number;
  last12ContractCost: number;
  ratioPurchasePct?: number | null;
  ratioReplacementPct?: number | null;
  last12RatioPct?: number | null;
  failuresTotal: number;
  failures12: number;
  failuresPrev12: number;
  trendLabel: string;
  downtimeHours: number;
  downtime12Hours: number;
  riskClass?: string | null;
  riskClassLabel?: string | null;
  aemScore?: number | null;
  warrantyActive: boolean;
  warrantyEnd?: string | null;
  activeContract: boolean;
  lowStockParts: string[];
  sameModelCount: number;
  recommendation: LifecycleDecisionType;
  recommendationLabel: string;
  priorityScore: number;
  reasons: string[];
  explanation: string;
  latestDecision?: LifecycleDecisionItem | null;
}

export interface LifecycleDetail {
  row: LifecycleRow;
  contractShares: {
    contractNo: string;
    title?: string | null;
    vendorName?: string | null;
    statusLabel: string;
    startDate?: string | null;
    endDate?: string | null;
    shareAmount: number;
    last12ShareAmount: number;
  }[];
  repairCosts: {
    woNo: string;
    statusLabel?: string | null;
    openedAt: string;
    laborCost?: number | null;
    partsCost: number;
    downtimeHours?: number | null;
  }[];
  decisions: LifecycleDecisionItem[];
}

export interface LifecycleReport {
  stats: LifecycleStats;
  rows: LifecycleRow[];
}

// ---- داشبورد مدیر (گام ۱۶) ----
export interface ManagerDashboardOption {
  id: number;
  name: string;
  equipmentCount: number;
}

export interface ManagerDashboardOptions {
  locations: ManagerDashboardOption[];
  categories: ManagerDashboardOption[];
}

export interface ManagerKpis {
  equipmentTotal: number;
  activeEquipment: number;
  inRepairEquipment: number;
  outOfServiceEquipment: number;
  scrappedEquipment: number;
  openWorkOrders: number;
  overdueWorkOrders: number;
  pendingRepairRequests: number;
  pmCompleted: number;
  pmOnTime: number;
  pmOnTimePct?: number | null;
  overduePmPlans: number;
  avgResponseHours?: number | null;
  responseSamples: number;
  avgCompletionHours?: number | null;
  completionSamples: number;
  failures: number;
  downtimeHours: number;
  uptimePct?: number | null;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  totalCost: number;
}

export interface ParetoRow {
  key: string;
  label: string;
  count: number;
  pct: number;
  cumulativePct: number;
  downtimeHours: number;
  workOrderCost: number;
}

export interface ReliabilityRow {
  key: string;
  label: string;
  equipmentCount: number;
  failures: number;
  downtimeHours: number;
  mtbfHours?: number | null;
  mttrHours?: number | null;
  mttrSamples: number;
  uptimePct?: number | null;
  sufficientData: boolean;
}

export interface DashboardCostRow {
  key: string;
  label: string;
  equipmentCount: number;
  failures: number;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  totalCost: number;
  sharePct: number;
}

export interface DashboardTrendRow {
  label: string;
  from: string;
  to: string;
  failures: number;
  pmCompleted: number;
  downtimeHours: number;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  totalCost: number;
}

export interface FailureWorkOrderRow {
  id: number;
  woNo: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  locationName: string;
  categoryName: string;
  causeKey: string;
  causeLabel: string;
  modeKey: string;
  modeLabel: string;
  systemKey: string;
  systemLabel: string;
  status?: string | null;
  openedAt?: string | null;
  completedAt?: string | null;
  downtimeHours?: number | null;
  workOrderCost: number;
}

export interface ManagerDashboard {
  from: string;
  to: string;
  periodDays: number;
  kpis: ManagerKpis;
  paretoByCause: ParetoRow[];
  paretoByMode: ParetoRow[];
  paretoBySystem: ParetoRow[];
  reliabilityOverall: ReliabilityRow;
  reliabilityByCategory: ReliabilityRow[];
  reliabilityByLocation: ReliabilityRow[];
  topFailureDevices: ReliabilityRow[];
  costByLocation: DashboardCostRow[];
  costByCategory: DashboardCostRow[];
  trend: DashboardTrendRow[];
  failureWorkOrders: FailureWorkOrderRow[];
  notes: string[];
}

// ---- پیش‌بینی خرابی روی داده واقعی (گام ۱۹) ----

export type FailureRiskLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface PredictionOptions {
  locations: { id: number; name: string }[];
  categories: { id: number; name: string }[];
}

export interface PredictionFactor {
  key: string;
  label: string;
  points: number;
  max: number;
  detail: string;
}

export interface PredictionAction {
  code: string;
  label: string;
  detail: string;
  route: string;
}

export interface PredictionRow {
  equipmentId: number;
  code: string;
  name: string;
  manufacturerName?: string | null;
  model?: string | null;
  locationId?: number | null;
  locationName?: string | null;
  categoryId?: number | null;
  categoryName?: string | null;
  status: string;
  statusLabel: string;
  responsibleName?: string | null;
  score: number;
  level: FailureRiskLevel;
  levelLabel: string;
  ageYears?: number | null;
  expectedLifeYears?: number | null;
  remainingLifeYears?: number | null;
  failuresTotal: number;
  failures12: number;
  failuresPrev12: number;
  failures90: number;
  trendLabel: string;
  mtbfDays?: number | null;
  lastFailureDate?: string | null;
  daysSinceLastFailure?: number | null;
  lastPmDate?: string | null;
  daysSinceLastPm?: number | null;
  nextPmDue?: string | null;
  pmOverdueDays?: number | null;
  hasActivePmPlan: boolean;
  deviceRiskClass?: string | null;
  deviceRiskClassLabel?: string | null;
  aemScore?: number | null;
  cost12: number;
  costRatio12Pct?: number | null;
  sameModelCount: number;
  sameModelFailures90: number;
  repeatCauseCount12: number;
  lowStockParts: string[];
  dataQuality: string;
  dataQualityLabel: string;
  factors: PredictionFactor[];
  reasons: string[];
  actions: PredictionAction[];
}

export interface PredictionStats {
  equipmentTotal: number;
  low: number;
  medium: number;
  high: number;
  critical: number;
  highOrCritical: number;
  frequentFailures: number;
  pmOverdue: number;
  openAlerts: number;
  averageScore: number;
  failures12Total: number;
  withoutFailureHistory: number;
}

export interface PredictionSettings {
  criticalThreshold: number;
  highThreshold: number;
  mediumThreshold: number;
  alertsEnabled: boolean;
  sameModelFailureThreshold: number;
  sameModelWindowDays: number;
  alertCooldownDays: number;
}

export interface PredictionReport {
  stats: PredictionStats;
  rows: PredictionRow[];
  trend: { label: string; failures: number; cost: number }[];
  pareto: {
    cause: string;
    failures: number;
    sharePct: number;
    cumulativePct: number;
  }[];
  engine: string;
  engineLabel: string;
  methodNote: string;
  settings: PredictionSettings;
}

export interface PredictionAlertItem {
  id: number;
  alertType: string;
  alertTypeLabel: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  sourceEquipmentId?: number | null;
  sourceEquipmentCode?: string | null;
  sourceEquipmentName?: string | null;
  level: FailureRiskLevel;
  levelLabel: string;
  score: number;
  title: string;
  message: string;
  status: string;
  statusLabel: string;
  createdAt: string;
  acknowledgedByName?: string | null;
  acknowledgedAt?: string | null;
  logs: {
    recipientName?: string | null;
    channel?: string | null;
    status?: string | null;
    destination?: string | null;
    createdAt: string;
  }[];
}

export interface PredictionDetail {
  row: PredictionRow;
  alerts: PredictionAlertItem[];
  recentFailures: {
    woNo: string;
    openedAt: string;
    status?: string | null;
    causeName?: string | null;
  }[];
  engine: string;
  engineLabel: string;
  methodNote: string;
}

export interface PredictionScanResult {
  alertsCreated: number;
  notificationsCreated: number;
  noticesSent: number;
  skippedCooldown: number;
  message: string;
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
