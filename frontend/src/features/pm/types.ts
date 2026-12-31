// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

export interface PmPlan {
  id: number;
  intervalType: string;
  intervalValue?: number;
  nextDueDate?: string;
  nextDueMeter?: number;
  active: boolean;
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
