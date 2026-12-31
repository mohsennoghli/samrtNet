// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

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
