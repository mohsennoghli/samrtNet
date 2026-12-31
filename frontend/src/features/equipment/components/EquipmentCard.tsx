import type { Equipment, EquipmentStatus } from '@/features/equipment/types.ts';
import { EquipmentQr } from '@/features/equipment/components/EquipmentQr.tsx';
import { RiskBadge } from '@/features/risk/components/RiskPanel.tsx';
import { RecallBadge } from '@/features/recall/components/RecallPanel.tsx';
import { CoverageBadge } from '@/features/contracts/components/ContractPanel.tsx';
import { LoanerBadge } from '@/features/loaner/components/LoanerPanel.tsx';
import { MissingBadge } from '@/features/missing/components/MissingPanel.tsx';
import { FailureRiskBadge } from '@/features/prediction/components/PredictionPanel.tsx';
import type { PredictionRow } from '@/features/prediction/types.ts';

// برچسب فارسی وضعیت تجهیز
const STATUS_LABELS: Record<EquipmentStatus, string> = {
  ACTIVE: 'فعال',
  IN_REPAIR: 'در حال تعمیر',
  STOPPED: 'متوقف',
  RESERVED: 'رزرو شده',
  MISSING: 'پیدا نشد',
  UNABLE_TO_LOCATE: 'UTL — پیدا نشد',
  SCRAPPED: 'اسقاط شده',
};

interface EquipmentCardProps {
  equipment: Equipment;
  onOpen: (id: number) => void;
  onEdit?: (equipment: Equipment) => void;
  // چاپ برچسب همین دستگاه و انتخاب برای چاپ دسته‌ای برچسب‌ها
  onPrintLabel?: (equipment: Equipment) => void;
  selected?: boolean;
  onToggleSelect?: (equipment: Equipment) => void;
  // امتیاز خطر خرابی از پیش‌بینی روی داده واقعی (گام ۱۹)
  failureRisk?: PredictionRow | null;
}

export default function EquipmentCard({
  equipment,
  onOpen,
  onEdit,
  onPrintLabel,
  selected,
  onToggleSelect,
  failureRisk,
}: EquipmentCardProps) {
  const workOrderCount = equipment.workOrders?.length ?? 0;
  const calibrationCount = equipment.calibrations?.length ?? 0;

  return (
    <article className={`equipment-card${selected ? ' selected' : ''}`}>
      <div className="card-top">
        <span className={`status-badge status-${equipment.status}`}>
          {STATUS_LABELS[equipment.status]}
        </span>
        <FailureRiskBadge
          score={failureRisk?.score}
          level={failureRisk?.level}
          levelLabel={failureRisk?.levelLabel}
        />
        <RiskBadge
          deviceRiskClass={equipment.deviceRiskClass}
          aemScore={equipment.aemScore}
          riskClass={equipment.riskClass}
        />
        <RecallBadge
          openRecallCount={equipment.openRecallCount}
          openRecallPendingCount={equipment.openRecallPendingCount}
          openRecallSeverity={equipment.openRecallSeverity}
        />
        <CoverageBadge
          coverageType={equipment.coverageType}
          coverageState={equipment.coverageState}
          coverageStateLabel={equipment.coverageStateLabel}
          coverageEnd={equipment.coverageEnd}
          coverageDaysLeft={equipment.coverageDaysLeft}
        />
        <LoanerBadge
          loaner={equipment.loaner}
          loanerState={equipment.loanerState}
          loanerStateLabel={equipment.loanerStateLabel}
          loanerForEquipmentCode={equipment.loanerForEquipmentCode}
          loanerDepartmentName={equipment.loanerDepartmentName}
          loanerOverdue={equipment.loanerOverdue}
          hasLoanerCode={equipment.hasLoanerCode}
          hasLoanerOverdue={equipment.hasLoanerOverdue}
        />
        <MissingBadge
          missingState={equipment.missingState}
          searchDeadline={equipment.searchDeadline}
          searchOverdue={equipment.searchOverdue}
          daysMissing={equipment.daysMissing}
          pendingDisposal={equipment.pendingDisposal}
        />
        {onToggleSelect && (
          <label className="card-select">
            <input
              type="checkbox"
              checked={!!selected}
              onChange={() => onToggleSelect(equipment)}
            />
            انتخاب برای برچسب
          </label>
        )}
      </div>
      <div className="card-head-row">
        <div>
          <h3>{equipment.name}</h3>
          <div className="code">کد: {equipment.code}</div>
        </div>
        <EquipmentQr code={equipment.code} size={72} />
      </div>
      <dl>
        <dt>مدل:</dt>
        <dd>{equipment.model ?? '—'}</dd>
        <dt>سازنده:</dt>
        <dd>{equipment.manufacturerName ?? '—'}</dd>
        <dt>شماره سریال:</dt>
        <dd>{equipment.serialNo ?? '—'}</dd>
        <dt>محل استقرار:</dt>
        <dd>{equipment.locationName ?? '—'}</dd>
        {equipment.categoryName && (
          <>
            <dt>دسته:</dt>
            <dd>{equipment.categoryName}</dd>
          </>
        )}
      </dl>
      {(workOrderCount > 0 || calibrationCount > 0) && (
        <div className="card-counts">
          {workOrderCount > 0 && <span>دستور کار: {workOrderCount}</span>}
          {calibrationCount > 0 && <span>کالیبراسیون: {calibrationCount}</span>}
        </div>
      )}
      <div className="card-actions">
        <button className="btn btn-outline" onClick={() => onOpen(equipment.id)}>
          مشاهده پرونده کامل
        </button>
        {onEdit && (
          <button className="btn btn-outline" onClick={() => onEdit(equipment)}>
            ویرایش
          </button>
        )}
        {onPrintLabel && (
          <button className="btn btn-outline" onClick={() => onPrintLabel(equipment)}>
            چاپ برچسب
          </button>
        )}
      </div>
    </article>
  );
}
