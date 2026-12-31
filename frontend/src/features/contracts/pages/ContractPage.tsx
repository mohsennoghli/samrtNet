import { useCallback, useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  createContract,
  downloadContractReportExcel,
  getContract,
  getContractOptions,
  getContractReport,
  listContracts,
  notifyContractExpiry,
  reactivateContract,
  renewContract,
  terminateContract,
  updateContract,
  updateContractInstallment,
} from '@/features/contracts/api.ts';
import type {
  ContractDetail,
  ContractOptions,
  ContractReport,
  ContractSaveData,
  ContractSummary,
} from '@/features/contracts/types.ts';
import { NOTIFICATION_LOG_STATUS_LABELS } from '@/features/admin/labels.ts';
import {
  CONTRACT_EXPIRY_LABELS,
  SERVICE_LEVEL_LABELS,
  coverageText,
} from '@/features/contracts/labels.ts';
import {
  formatMoney,
  formatMoneyShort,
  showJalaliDate,
  showJalaliDateTime,
  toFaDigits,
} from '@/shared/lib/format.ts';
import Modal from '@/shared/components/Modal.tsx';
import Icon from '@/shared/components/icons.tsx';
import { errorText } from '@/shared/lib/errors.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { contractExpiryTone, notificationTone } from '@/shared/lib/status.ts';

interface ContractPageProps {
  canManage: boolean;
  focusContractId?: number | null;
  onOpenEquipment: (id: number) => void;
}


function endText(contract: ContractSummary): string {
  const base = showJalaliDate(contract.endDate);
  if (contract.status !== 'ACTIVE') return base;
  if (contract.daysLeft < 0) {
    return `${base} (${toFaDigits(-contract.daysLeft)} روز گذشته)`;
  }
  if (contract.daysLeft === 0) return `${base} (امروز)`;
  return `${base} (${toFaDigits(contract.daysLeft)} روز مانده)`;
}


export default function ContractPage({
  canManage,
  focusContractId,
  onOpenEquipment,
}: ContractPageProps) {
  const [report, setReport] = useState<ContractReport | null>(null);
  const [contracts, setContracts] = useState<ContractSummary[]>([]);
  const [options, setOptions] = useState<ContractOptions | null>(null);
  const [detail, setDetail] = useState<ContractDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [expiryFilter, setExpiryFilter] = useState('');
  const [query, setQuery] = useState('');
  const [formMode, setFormMode] = useState<
    'create' | 'edit' | 'renew' | null
  >(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [reportData, listData, optionsData] = await Promise.all([
        getContractReport(),
        listContracts(),
        getContractOptions(),
      ]);
      setReport(reportData);
      setContracts(listData);
      setOptions(optionsData);
    } catch (err) {
      setError(errorText(err, 'دریافت قراردادها ممکن نشد.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const openDetail = useCallback(async (contractId: number) => {
    setError(null);
    try {
      setDetail(await getContract(contractId));
    } catch (err) {
      setError(errorText(err, 'دریافت جزئیات قرارداد ممکن نشد.'));
    }
  }, []);

  // کلیک روی اعلان هشدار انقضا در زنگوله، همان قرارداد را باز می‌کند.
  useEffect(() => {
    if (focusContractId) void openDetail(focusContractId);
  }, [focusContractId, openDetail]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return contracts.filter(
      (c) =>
        (!expiryFilter || c.expiryState === expiryFilter) &&
        (!q ||
          c.contractNo.toLowerCase().includes(q) ||
          (c.title ?? '').toLowerCase().includes(q) ||
          c.vendorName.toLowerCase().includes(q) ||
          c.equipmentCodes.some((code) => code.toLowerCase().includes(q))),
    );
  }, [contracts, expiryFilter, query]);

  async function run(action: () => Promise<string>) {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      setMessage(await action());
      await load();
    } catch (err) {
      setError(errorText(err, 'انجام عملیات ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="contract-page">
      <div className="page-head">
        <div>
          <h1>قرارداد سرویس و گارانتی</h1>
          <p className="page-subtitle">
            قرارداد سرویس دستگاه یا گروه دستگاه با شرکت طرف قرارداد، مبلغ و
            اقساط، سطح خدمت و زمان پاسخ و پوشش قطعه و دستگاه جایگزین؛ هشدار
            انقضای ۹۰، ۳۰ و ۷ روزه و معوق قرارداد و گارانتی با اعلان داخل
            برنامه و ایمیل/پیامک، و گزارش هزینه سالانه.
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              void run(async () => {
                await downloadContractReportExcel();
                return 'گزارش اکسل قرارداد و گارانتی دانلود شد.';
              })
            }
          >
            دانلود گزارش اکسل
          </button>
          {canManage && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => setFormMode('create')}
            >
              ثبت قرارداد تازه
            </button>
          )}
        </div>
      </div>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
        </div>
      )}
      {message && (
        <div className="success-box" role="status">
          <p>{message}</p>
        </div>
      )}

      {report && (
        <section className="stats-strip" aria-label="خلاصه قرارداد و گارانتی">
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(report.activeContracts)}
            </span>
            <span className="stat-label">قرارداد فعال</span>
          </div>
          <div
            className={`stat-card${report.expiringIn90 > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.expiringIn90)}
            </span>
            <span className="stat-label">رو به انقضا در ۹۰ روز آینده</span>
          </div>
          <div
            className={`stat-card${report.expiredContracts > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.expiredContracts)}
            </span>
            <span className="stat-label">منقضی و تمدیدنشده (معوق)</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {formatMoneyShort(report.annualCostActive)}
            </span>
            <span className="stat-label">هزینه سالانه قراردادهای جاری</span>
          </div>
          <div
            className={`stat-card${report.overdueInstallments > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.overdueInstallments)}
            </span>
            <span className="stat-label">
              قسط معوق ({formatMoneyShort(report.unpaidAmount)} پرداخت‌نشده)
            </span>
          </div>
          <div
            className={`stat-card${report.warrantiesExpiringIn90 > 0 ? ' stat-alert' : ''}`}
          >
            <span className="stat-value">
              {toFaDigits(report.warrantiesExpiringIn90)}
            </span>
            <span className="stat-label">گارانتی رو به انقضا در ۹۰ روز</span>
          </div>
        </section>
      )}

      {report &&
        (report.expiredList.length > 0 || report.expiringList.length > 0) && (
          <section className="detail-section contract-expiring-section">
            <h2>
              <Icon name="alert" className="status-badge-icon" /> قراردادهای
              رو به انقضا و معوق
            </h2>
            <ul className="contract-expiring-list">
              {[...report.expiredList, ...report.expiringList].map(
                (contract) => (
                  <li key={contract.id}>
                    <button
                      type="button"
                      className={`contract-expiring-item${contract.expiryState === 'EXPIRED' ? ' contract-expiring-overdue' : ''}`}
                      onClick={() => void openDetail(contract.id)}
                    >
                      <span>
                        {contract.title ?? 'قرارداد سرویس'} (
                        {contract.contractNo}) — {contract.vendorName}
                      </span>
                      <span>
                        پایان: {endText(contract)} · دستگاه‌ها:{' '}
                        {contract.equipmentCodes.join('، ')} ·{' '}
                        {formatMoneyShort(contract.amount)}
                      </span>
                    </button>
                  </li>
                ),
              )}
            </ul>
          </section>
        )}

      {report && report.warrantyExpiringList.length > 0 && (
        <section className="detail-section">
          <h2>گارانتی‌های رو به انقضا</h2>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دستگاه</th>
                  <th>شرکت گارانتی‌کننده</th>
                  <th>شروع تا پایان گارانتی</th>
                  <th>روز مانده</th>
                  <th>مسئول دستگاه</th>
                  <th>عملیات</th>
                </tr>
              </thead>
              <tbody>
                {report.warrantyExpiringList.map((warranty) => (
                  <tr key={warranty.equipmentId}>
                    <td>
                      {warranty.equipmentName} ({warranty.equipmentCode})
                    </td>
                    <td>{warranty.provider ?? '—'}</td>
                    <td>
                      {warranty.warrantyStart
                        ? showJalaliDate(warranty.warrantyStart)
                        : '—'}{' '}
                      تا{' '}
                      {warranty.warrantyEnd
                        ? showJalaliDate(warranty.warrantyEnd)
                        : '—'}
                    </td>
                    <td>
                      {warranty.daysLeft != null
                        ? toFaDigits(warranty.daysLeft)
                        : '—'}
                    </td>
                    <td>{warranty.responsibleUserName ?? '—'}</td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline"
                        onClick={() => onOpenEquipment(warranty.equipmentId)}
                      >
                        پرونده دستگاه
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {report && (
        <section className="detail-section">
          <h2>گزارش هزینه سالانه قراردادها</h2>
          <div className="contract-annual-grid">
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>سال</th>
                    <th>هزینه قراردادها در این سال</th>
                    <th>تعداد قرارداد</th>
                  </tr>
                </thead>
                <tbody>
                  {report.annualCosts.map((yearCost) => (
                    <tr key={yearCost.year}>
                      <td>{toFaDigits(yearCost.year)}</td>
                      <td>{formatMoney(yearCost.amount)}</td>
                      <td>{toFaDigits(yearCost.contractCount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>شرکت طرف قرارداد</th>
                    <th>هزینه سالانه جاری</th>
                  </tr>
                </thead>
                <tbody>
                  {Object.entries(report.annualCostByVendor).map(
                    ([vendor, amount]) => (
                      <tr key={vendor}>
                        <td>{vendor}</td>
                        <td>{formatMoney(amount)}</td>
                      </tr>
                    ),
                  )}
                </tbody>
              </table>
            </div>
          </div>
          <p className="empty-note">
            هزینه هر سال سهم همان سال از مبلغ قراردادها به نسبت روزهای پوشش
            است؛ هزینه سالانه جاری از مبلغ قراردادهای در حال پوشش امروز به
            نسبت ۳۶۵ روز حساب می‌شود.
          </p>
        </section>
      )}

      <section className="detail-section">
        <h2>فهرست قراردادها</h2>
        <div className="contract-filters">
          <label className="field">
            <span>وضعیت انقضا</span>
            <select
              value={expiryFilter}
              onChange={(e) => setExpiryFilter(e.target.value)}
            >
              <option value="">همه</option>
              {Object.entries(CONTRACT_EXPIRY_LABELS).map(([key, label]) => (
                <option key={key} value={key}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <label className="field contract-search">
            <span>جست‌وجو در شماره، عنوان، شرکت و کد دستگاه</span>
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="مثلاً CON یا MED-0001"
            />
          </label>
        </div>

        {loading ? (
          <p className="empty-note">در حال دریافت قراردادها…</p>
        ) : filtered.length === 0 ? (
          <p className="empty-note">قراردادی با این فیلترها نیست.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>شماره قرارداد</th>
                  <th>عنوان و شرکت</th>
                  <th>سطح خدمت</th>
                  <th>شروع تا پایان</th>
                  <th>وضعیت</th>
                  <th>دستگاه‌ها</th>
                  <th>مبلغ و هزینه سالانه</th>
                  <th>اقساط</th>
                  <th>عملیات</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((contract) => (
                  <tr
                    key={contract.id}
                    className={
                      contract.expiryState === 'EXPIRED'
                        ? 'contract-row-expired'
                        : contract.expiryState === 'EXPIRING'
                          ? 'contract-row-expiring'
                          : ''
                    }
                  >
                    <td>
                      {contract.contractNo}
                      {contract.previousContractNo && (
                        <div className="contract-previous">
                          تمدید {contract.previousContractNo}
                        </div>
                      )}
                      {contract.nextContractNo && (
                        <div className="contract-previous">
                          تمدیدشده با {contract.nextContractNo}
                        </div>
                      )}
                    </td>
                    <td>
                      {contract.title ?? 'قرارداد سرویس'}
                      <div className="contract-previous">
                        {contract.vendorName}
                      </div>
                    </td>
                    <td>
                      {contract.serviceLevelLabel}
                      {contract.responseTimeHours != null
                        ? ` · پاسخ ${toFaDigits(contract.responseTimeHours)} ساعته`
                        : ''}
                      <div className="contract-previous">
                        {coverageText(contract)}
                      </div>
                    </td>
                    <td>
                      {showJalaliDate(contract.startDate)} تا{' '}
                      {endText(contract)}
                    </td>
                    <td>
                      <StatusBadge
                        tone={contractExpiryTone(contract.expiryState)}
                        icon="shield"
                        label={contract.expiryStateLabel}
                      />
                    </td>
                    <td>
                      {toFaDigits(contract.equipmentCount)} دستگاه
                      <div className="contract-previous">
                        {contract.equipmentCodes.join('، ')}
                      </div>
                    </td>
                    <td>
                      {formatMoney(contract.amount)}
                      <div className="contract-previous">
                        سالانه {formatMoney(contract.annualCost)}
                      </div>
                    </td>
                    <td>
                      {toFaDigits(contract.paidInstallments)} از{' '}
                      {toFaDigits(contract.installmentCount)} پرداخت‌شده
                      {contract.overdueInstallments > 0 && (
                        <div>
                          <StatusBadge
                            tone="danger"
                            label={`${toFaDigits(contract.overdueInstallments)} قسط معوق`}
                          />
                        </div>
                      )}
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline"
                        onClick={() => void openDetail(contract.id)}
                      >
                        مشاهده و مدیریت
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {detail && (
        <ContractDetailSection
          detail={detail}
          canManage={canManage}
          busy={busy}
          onOpenEquipment={onOpenEquipment}
          onOpenContract={(id) => void openDetail(id)}
          onEdit={() => setFormMode('edit')}
          onRenew={() => setFormMode('renew')}
          onChanged={(next, msg) => {
            setDetail(next);
            setMessage(msg);
            void load();
          }}
          onError={(msg) => setError(msg)}
          setBusy={setBusy}
        />
      )}

      {formMode && options && (
        <ContractFormModal
          mode={formMode}
          options={options}
          detail={formMode === 'create' ? null : detail}
          onClose={() => setFormMode(null)}
          onSaved={(next, msg) => {
            setFormMode(null);
            setDetail(next);
            setMessage(msg);
            void load();
          }}
        />
      )}
    </div>
  );
}

// ---------- جزئیات و مدیریت یک قرارداد ----------

function ContractDetailSection({
  detail,
  canManage,
  busy,
  onOpenEquipment,
  onOpenContract,
  onEdit,
  onRenew,
  onChanged,
  onError,
  setBusy,
}: {
  detail: ContractDetail;
  canManage: boolean;
  busy: boolean;
  onOpenEquipment: (id: number) => void;
  onOpenContract: (id: number) => void;
  onEdit: () => void;
  onRenew: () => void;
  onChanged: (next: ContractDetail, message: string) => void;
  onError: (message: string) => void;
  setBusy: (busy: boolean) => void;
}) {
  const contract = detail.contract;
  const [terminateReason, setTerminateReason] = useState('');
  const isActive = contract.status === 'ACTIVE';

  async function run(action: () => Promise<void>) {
    setBusy(true);
    try {
      await action();
    } catch (err) {
      onError(errorText(err, 'انجام عملیات ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="detail-section contract-detail" id="contract-detail">
      <div className="page-head">
        <div>
          <h2>
            {contract.title ?? 'قرارداد سرویس'} ({contract.contractNo})
          </h2>
          <p className="page-subtitle">
            {contract.vendorName} · {contract.serviceLevelLabel} ·{' '}
            <StatusBadge
              tone={contractExpiryTone(contract.expiryState)}
              icon="shield"
              label={contract.expiryStateLabel}
            />{' '}
            · پایان {endText(contract)}
            {contract.previousContractNo &&
              ` · تمدید قرارداد ${contract.previousContractNo}`}
            {contract.nextContractNo &&
              ` · تمدیدشده با قرارداد ${contract.nextContractNo}`}
          </p>
        </div>
        {canManage && (
          <div className="page-head-actions">
            {isActive && (
              <>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={onEdit}
                >
                  ویرایش قرارداد
                </button>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={onRenew}
                >
                  تمدید قرارداد
                </button>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={busy}
                  onClick={() =>
                    void run(async () => {
                      const result = await notifyContractExpiry(contract.id);
                      onChanged(
                        result.detail,
                        `هشدار انقضای قرارداد فرستاده شد. ${result.notice.summary}`,
                      );
                    })
                  }
                >
                  ارسال هشدار انقضا
                </button>
              </>
            )}
            {contract.status === 'TERMINATED' && (
              <button
                type="button"
                className="btn btn-outline"
                disabled={busy}
                onClick={() =>
                  void run(async () => {
                    onChanged(
                      await reactivateContract(contract.id),
                      'قرارداد دوباره فعال شد.',
                    );
                  })
                }
              >
                فعال‌سازی دوباره
              </button>
            )}
            {contract.previousContractId && (
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => onOpenContract(contract.previousContractId!)}
              >
                قرارداد قبلی
              </button>
            )}
            {contract.nextContractId && (
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => onOpenContract(contract.nextContractId!)}
              >
                قرارداد تمدیدی
              </button>
            )}
          </div>
        )}
      </div>

      <dl className="spec-grid">
        <dt>شرکت طرف قرارداد</dt>
        <dd>{contract.vendorName}</dd>
        <dt>تماس شرکت</dt>
        <dd>
          {[contract.vendorContactName, contract.vendorPhone,
            contract.vendorEmail]
            .filter(Boolean)
            .join(' · ') || '—'}
        </dd>
        <dt>شروع تا پایان</dt>
        <dd>
          {showJalaliDate(contract.startDate)} تا{' '}
          {showJalaliDate(contract.endDate)} ({endText(contract)})
        </dd>
        <dt>سطح خدمت و زمان پاسخ</dt>
        <dd>
          {contract.serviceLevelLabel}
          {contract.responseTimeHours != null
            ? ` · پاسخ حداکثر ${toFaDigits(contract.responseTimeHours)} ساعت`
            : ''}
        </dd>
        <dt>پوشش قرارداد</dt>
        <dd>{coverageText(contract)}</dd>
        <dt>مبلغ کل</dt>
        <dd>{formatMoney(contract.amount)}</dd>
        <dt>هزینه سالانه</dt>
        <dd>{formatMoney(contract.annualCost)}</dd>
        <dt>اقساط</dt>
        <dd>
          {toFaDigits(contract.paidInstallments)} از{' '}
          {toFaDigits(contract.installmentCount)} پرداخت‌شده · پرداخت‌شده{' '}
          {formatMoney(contract.paidAmount)} · مانده{' '}
          {formatMoney(contract.unpaidAmount)}
        </dd>
        <dt>وضعیت</dt>
        <dd>
          <StatusBadge
            tone={contractExpiryTone(contract.expiryState)}
            icon="shield"
            label={contract.expiryStateLabel}
          />
        </dd>
        {contract.notes && (
          <>
            <dt>توضیح قرارداد</dt>
            <dd>{contract.notes}</dd>
          </>
        )}
        {contract.terminationReason && (
          <>
            <dt>دلیل فسخ</dt>
            <dd>
              {contract.terminationReason}
              {contract.terminatedAt
                ? ` (${showJalaliDateTime(contract.terminatedAt)})`
                : ''}
            </dd>
          </>
        )}
      </dl>

      <h3 className="contract-panel-subtitle">دستگاه‌های تحت پوشش و سهم هزینه</h3>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>دستگاه</th>
              <th>محل و مسئول</th>
              <th>پوشش از تا</th>
              <th>سهم هزینه دستگاه</th>
              <th>هزینه سالانه سهم</th>
              <th>عملیات</th>
            </tr>
          </thead>
          <tbody>
            {detail.equipment.map((item) => (
              <tr key={item.equipmentId}>
                <td>
                  {item.equipmentName} ({item.equipmentCode})
                  {item.model && (
                    <div className="contract-previous">{item.model}</div>
                  )}
                </td>
                <td>
                  {item.locationName ?? '—'}
                  <div className="contract-previous">
                    {item.responsibleUserName ?? 'بدون مسئول'}
                  </div>
                </td>
                <td>
                  {item.coverFrom ? showJalaliDate(item.coverFrom) : '—'} تا{' '}
                  {item.coverTo ? showJalaliDate(item.coverTo) : '—'}
                </td>
                <td>
                  {formatMoney(item.shareAmount)}
                  {item.allocatedAmount != null && (
                    <div className="contract-previous">سهم دستی ثبت‌شده</div>
                  )}
                </td>
                <td>{formatMoney(item.annualShare)}</td>
                <td>
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => onOpenEquipment(item.equipmentId)}
                  >
                    پرونده دستگاه
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <h3 className="contract-panel-subtitle">اقساط قرارداد</h3>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>قسط</th>
              <th>سررسید</th>
              <th>مبلغ</th>
              <th>وضعیت پرداخت</th>
              <th>تاریخ پرداخت</th>
              <th>توضیح</th>
              {canManage && <th>عملیات</th>}
            </tr>
          </thead>
          <tbody>
            {detail.installments.map((installment) => (
              <tr
                key={installment.id}
                className={installment.overdue ? 'contract-row-expired' : ''}
              >
                <td>قسط {toFaDigits(installment.installmentNo)}</td>
                <td>{showJalaliDate(installment.dueDate)}</td>
                <td>{formatMoney(installment.amount)}</td>
                <td>
                  {installment.paid ? (
                    <StatusBadge tone="success" label="پرداخت‌شده" />
                  ) : installment.overdue ? (
                    <StatusBadge tone="danger" label="معوق" />
                  ) : (
                    <StatusBadge tone="warning" label="پرداخت‌نشده" />
                  )}
                </td>
                <td>
                  {installment.paidDate
                    ? showJalaliDate(installment.paidDate)
                    : '—'}
                </td>
                <td>{installment.note ?? '—'}</td>
                {canManage && (
                  <td>
                    <button
                      type="button"
                      className="btn btn-outline"
                      disabled={busy}
                      onClick={() =>
                        void run(async () => {
                          onChanged(
                            await updateContractInstallment(
                              contract.id,
                              installment.id,
                              { paid: !installment.paid },
                            ),
                            installment.paid
                              ? `قسط ${toFaDigits(installment.installmentNo)} به پرداخت‌نشده برگشت.`
                              : `پرداخت قسط ${toFaDigits(installment.installmentNo)} ثبت شد.`,
                          );
                        })
                      }
                    >
                      {installment.paid
                        ? 'برگرداندن به پرداخت‌نشده'
                        : 'ثبت پرداخت'}
                    </button>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {canManage && isActive && (
        <div className="contract-terminate-box">
          <label className="field">
            <span>دلیل فسخ قرارداد</span>
            <input
              value={terminateReason}
              onChange={(e) => setTerminateReason(e.target.value)}
              placeholder="مثلاً پاسخ‌گویی نامناسب شرکت"
            />
          </label>
          <button
            type="button"
            className="btn btn-outline contract-terminate-btn"
            disabled={busy || !terminateReason.trim()}
            onClick={() =>
              void run(async () => {
                onChanged(
                  await terminateContract(contract.id, terminateReason),
                  'قرارداد فسخ شد.',
                );
                setTerminateReason('');
              })
            }
          >
            فسخ قرارداد
          </button>
        </div>
      )}

      <h3 className="contract-panel-subtitle">سابقه قرارداد</h3>
      {detail.history.length === 0 ? (
        <p className="empty-note">سابقه‌ای ثبت نشده است.</p>
      ) : (
        <ul className="contract-history-list">
          {detail.history.map((item) => (
            <li key={item.id}>
              <strong>{item.actionLabel}</strong>
              {item.relatedContractNo
                ? ` — قرارداد ${item.relatedContractNo}`
                : ''}
              {' · '}
              {showJalaliDateTime(item.changedAt)}
              {item.changedByName ? ` · ${item.changedByName}` : ''}
              {item.note ? ` — ${item.note}` : ''}
            </li>
          ))}
        </ul>
      )}

      <h3 className="contract-panel-subtitle">لاگ هشدار انقضا (ایمیل/پیامک)</h3>
      {detail.noticeLogs.length === 0 ? (
        <p className="empty-note">
          هنوز هشدار انقضایی برای این قرارداد فرستاده نشده است؛ هشدار خودکار
          ۹۰، ۳۰ و ۷ روز قبل از پایان و پس از آن در اجرای روزانه یادآوری
          می‌رود.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>گیرنده</th>
                <th>مقصد</th>
                <th>کانال</th>
                <th>وضعیت</th>
                <th>کلید هشدار</th>
                <th>تاریخ</th>
              </tr>
            </thead>
            <tbody>
              {detail.noticeLogs.map((log) => (
                <tr key={log.id}>
                  <td>{log.recipientName ?? '—'}</td>
                  <td dir="ltr">{log.destination ?? '—'}</td>
                  <td>{log.channel === 'SMS' ? 'پیامک' : 'ایمیل'}</td>
                  <td>
                    <StatusBadge
                      tone={notificationTone(log.status)}
                      label={NOTIFICATION_LOG_STATUS_LABELS[log.status] ?? log.status}
                    />
                    {log.errorMessage && (
                      <div className="contract-previous">
                        {log.errorMessage}
                      </div>
                    )}
                  </td>
                  <td dir="ltr">{log.triggerKey}</td>
                  <td>{showJalaliDateTime(log.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

// ---------- فرم ثبت، ویرایش و تمدید قرارداد ----------

function addDays(isoDate: string, days: number): string {
  const date = new Date(`${isoDate}T00:00:00`);
  date.setDate(date.getDate() + days);
  return date.toISOString().slice(0, 10);
}

function ContractFormModal({
  mode,
  options,
  detail,
  onClose,
  onSaved,
}: {
  mode: 'create' | 'edit' | 'renew';
  options: ContractOptions;
  detail: ContractDetail | null;
  onClose: () => void;
  onSaved: (next: ContractDetail, message: string) => void;
}) {
  const today = new Date().toISOString().slice(0, 10);
  const source = detail?.contract;
  const [contractNo, setContractNo] = useState(
    mode === 'edit' ? (source?.contractNo ?? '') : '',
  );
  const [title, setTitle] = useState(
    mode === 'renew'
      ? `${source?.title ?? 'قرارداد سرویس'} (تمدید)`
      : (source?.title ?? ''),
  );
  const [vendorName, setVendorName] = useState(source?.vendorName ?? '');
  const [vendorContactName, setVendorContactName] = useState(
    source?.vendorContactName ?? '',
  );
  const [vendorPhone, setVendorPhone] = useState(source?.vendorPhone ?? '');
  const [vendorEmail, setVendorEmail] = useState(source?.vendorEmail ?? '');
  const [startDate, setStartDate] = useState(
    mode === 'renew' && source
      ? addDays(source.endDate, 1)
      : (source?.startDate ?? today),
  );
  const [endDate, setEndDate] = useState(
    mode === 'renew' && source
      ? addDays(source.endDate, 365)
      : (source?.endDate ?? addDays(today, 364)),
  );
  const [amount, setAmount] = useState(
    source ? String(Math.round(source.amount)) : '',
  );
  const [serviceLevel, setServiceLevel] = useState<string>(
    source?.serviceLevel ?? 'STANDARD',
  );
  const [responseTimeHours, setResponseTimeHours] = useState(
    source?.responseTimeHours != null
      ? String(source.responseTimeHours)
      : '',
  );
  const [coversParts, setCoversParts] = useState(
    source?.coversParts ?? false,
  );
  const [coversLabor, setCoversLabor] = useState(
    source?.coversLabor ?? true,
  );
  const [coversLoaner, setCoversLoaner] = useState(
    source?.coversLoaner ?? false,
  );
  const [coversPm, setCoversPm] = useState(source?.coversPm ?? false);
  const [installmentCount, setInstallmentCount] = useState(
    String(source?.installmentCount ?? 1),
  );
  const [notes, setNotes] = useState(
    mode === 'renew' ? '' : (source?.notes ?? ''),
  );
  const [selected, setSelected] = useState<Record<number, string>>(() => {
    const initial: Record<number, string> = {};
    for (const item of detail?.equipment ?? []) {
      initial[item.equipmentId] =
        item.allocatedAmount != null
          ? String(Math.round(item.allocatedAmount))
          : '';
    }
    return initial;
  });
  const [equipmentQuery, setEquipmentQuery] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const visibleEquipment = options.equipment.filter((item) => {
    const q = equipmentQuery.trim().toLowerCase();
    return (
      !q ||
      item.code.toLowerCase().includes(q) ||
      item.name.toLowerCase().includes(q) ||
      (item.model ?? '').toLowerCase().includes(q)
    );
  });
  const selectedCount = Object.keys(selected).length;
  const allocatedSum = Object.values(selected).reduce(
    (sum, value) => sum + (Number(value) || 0),
    0,
  );

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    if (selectedCount === 0) {
      setError('دست‌کم یک دستگاه تحت پوشش قرارداد انتخاب کنید.');
      return;
    }
    const data: ContractSaveData = {
      contractNo: contractNo.trim(),
      title: title.trim() || null,
      vendorName: vendorName.trim(),
      vendorContactName: vendorContactName.trim() || null,
      vendorPhone: vendorPhone.trim() || null,
      vendorEmail: vendorEmail.trim() || null,
      startDate,
      endDate,
      amount: Number(amount) || 0,
      serviceLevel,
      responseTimeHours: responseTimeHours
        ? Number(responseTimeHours)
        : null,
      coversParts,
      coversLabor,
      coversLoaner,
      coversPm,
      installmentCount: Number(installmentCount) || 1,
      notes: notes.trim() || null,
      equipment: Object.entries(selected).map(([equipmentId, allocated]) => ({
        equipmentId: Number(equipmentId),
        allocatedAmount: allocated ? Number(allocated) : null,
      })),
    };
    setBusy(true);
    try {
      if (mode === 'create') {
        onSaved(await createContract(data), 'قرارداد تازه ثبت شد.');
      } else if (mode === 'edit' && source) {
        onSaved(
          await updateContract(source.id, data),
          'مشخصات قرارداد ذخیره شد.',
        );
      } else if (mode === 'renew' && source) {
        onSaved(
          await renewContract(source.id, data),
          `قرارداد ${source.contractNo} تمدید شد و قرارداد تازه در سابقه آن نشست.`,
        );
      }
    } catch (err) {
      setError(errorText(err, 'ذخیره قرارداد ممکن نشد.'));
    } finally {
      setBusy(false);
    }
  }

  const modalTitle =
    mode === 'create'
      ? 'ثبت قرارداد سرویس تازه'
      : mode === 'edit'
        ? 'ویرایش قرارداد سرویس'
        : `تمدید قرارداد ${source?.contractNo ?? ''}`;

  return (
    <Modal title={modalTitle} onClose={onClose} wide>
      <form onSubmit={submit}>
        {error && (
          <div className="error-box" role="alert">
            <p>{error}</p>
          </div>
        )}
        {mode === 'renew' && source && (
          <p className="empty-note">
            قرارداد تازه‌ای ساخته می‌شود و قرارداد {source.contractNo}{' '}
            «تمدیدشده» می‌شود تا سابقه زنجیره بماند؛ دستگاه‌های قرارداد قبلی
            از پیش انتخاب شده‌اند.
          </p>
        )}
        <div className="form-grid">
          <label className="field">
            <span>
              شماره قرارداد <span className="required-mark">*</span>
            </span>
            <input
              value={contractNo}
              onChange={(e) => setContractNo(e.target.value)}
              placeholder="مثلاً CON-1405-001"
              required
            />
          </label>
          <label className="field">
            <span>عنوان قرارداد</span>
            <input
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="مثلاً قرارداد سرویس کامل سی‌تی‌اسکن"
            />
          </label>
          <label className="field">
            <span>
              شرکت طرف قرارداد <span className="required-mark">*</span>
            </span>
            <input
              value={vendorName}
              onChange={(e) => setVendorName(e.target.value)}
              required
            />
          </label>
          <label className="field">
            <span>نام تماس شرکت</span>
            <input
              value={vendorContactName}
              onChange={(e) => setVendorContactName(e.target.value)}
            />
          </label>
          <label className="field">
            <span>تلفن شرکت</span>
            <input
              value={vendorPhone}
              onChange={(e) => setVendorPhone(e.target.value)}
              dir="ltr"
            />
          </label>
          <label className="field">
            <span>ایمیل شرکت</span>
            <input
              value={vendorEmail}
              onChange={(e) => setVendorEmail(e.target.value)}
              dir="ltr"
            />
          </label>
          <label className="field">
            <span>
              تاریخ شروع <span className="required-mark">*</span>
            </span>
            <input
              type="date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              required
            />
            {startDate && (
              <span className="field-hint">{showJalaliDate(startDate)}</span>
            )}
          </label>
          <label className="field">
            <span>
              تاریخ پایان <span className="required-mark">*</span>
            </span>
            <input
              type="date"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
              required
            />
            {endDate && (
              <span className="field-hint">{showJalaliDate(endDate)}</span>
            )}
          </label>
          <label className="field">
            <span>
              مبلغ کل قرارداد (تومان) <span className="required-mark">*</span>
            </span>
            <input
              type="number"
              min="0"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              placeholder="مثلاً 850000000"
              required
            />
            {amount && (
              <span className="field-hint">
                {formatMoney(Number(amount))}
              </span>
            )}
          </label>
          <label className="field">
            <span>تعداد اقساط</span>
            <input
              type="number"
              min="1"
              max="60"
              value={installmentCount}
              onChange={(e) => setInstallmentCount(e.target.value)}
            />
            <span className="field-hint">
              قسط اول ابتدای قرارداد و بقیه با فاصله برابر ساخته می‌شوند.
            </span>
          </label>
          <label className="field">
            <span>سطح خدمت</span>
            <select
              value={serviceLevel}
              onChange={(e) => setServiceLevel(e.target.value)}
            >
              {Object.entries(SERVICE_LEVEL_LABELS).map(([key, label]) => (
                <option key={key} value={key}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>زمان پاسخ شرکت (ساعت)</span>
            <input
              type="number"
              min="1"
              max="720"
              value={responseTimeHours}
              onChange={(e) => setResponseTimeHours(e.target.value)}
              placeholder="مثلاً 4"
            />
          </label>
          <div className="field form-span">
            <span>پوشش قرارداد</span>
            <div className="contract-coverage-checks">
              <label>
                <input
                  type="checkbox"
                  checked={coversParts}
                  onChange={(e) => setCoversParts(e.target.checked)}
                />
                قطعه
              </label>
              <label>
                <input
                  type="checkbox"
                  checked={coversLabor}
                  onChange={(e) => setCoversLabor(e.target.checked)}
                />
                اجرت
              </label>
              <label>
                <input
                  type="checkbox"
                  checked={coversLoaner}
                  onChange={(e) => setCoversLoaner(e.target.checked)}
                />
                دستگاه جایگزین
              </label>
              <label>
                <input
                  type="checkbox"
                  checked={coversPm}
                  onChange={(e) => setCoversPm(e.target.checked)}
                />
                سرویس دوره‌ای (PM)
              </label>
            </div>
          </div>
          <label className="field form-span">
            <span>توضیح قرارداد</span>
            <textarea
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              rows={2}
            />
          </label>
        </div>

        <h3>دستگاه‌های تحت پوشش</h3>
        <p className="empty-note">
          یک دستگاه یا گروهی از دستگاه‌ها را انتخاب کنید. سهم هزینه هر
          دستگاه اختیاری است؛ اگر خالی بماند باقی‌مانده مبلغ بین
          دستگاه‌های بدون سهم مساوی تقسیم می‌شود.
          {selectedCount > 0 &&
            ` انتخاب‌شده: ${toFaDigits(selectedCount)} دستگاه` +
              (allocatedSum > 0
                ? ` · جمع سهم دستی: ${formatMoney(allocatedSum)}`
                : '')}
        </p>
        <label className="field">
          <span>جست‌وجوی دستگاه</span>
          <input
            value={equipmentQuery}
            onChange={(e) => setEquipmentQuery(e.target.value)}
            placeholder="کد، نام یا مدل دستگاه"
          />
        </label>
        <div className="contract-equipment-picker">
          {visibleEquipment.map((item) => {
            const isSelected = item.id in selected;
            return (
              <div key={item.id} className="contract-equipment-option">
                <label>
                  <input
                    type="checkbox"
                    checked={isSelected}
                    onChange={(e) =>
                      setSelected((prev) => {
                        const next = { ...prev };
                        if (e.target.checked) {
                          next[item.id] = '';
                        } else {
                          delete next[item.id];
                        }
                        return next;
                      })
                    }
                  />
                  <span>
                    {item.name} ({item.code})
                    {item.locationName ? ` — ${item.locationName}` : ''}
                  </span>
                </label>
                {isSelected && (
                  <input
                    type="number"
                    min="0"
                    className="contract-allocated-input"
                    value={selected[item.id]}
                    onChange={(e) =>
                      setSelected((prev) => ({
                        ...prev,
                        [item.id]: e.target.value,
                      }))
                    }
                    placeholder="سهم هزینه (تومان، اختیاری)"
                    aria-label={`سهم هزینه ${item.code}`}
                  />
                )}
              </div>
            );
          })}
        </div>

        <div className="contract-panel-actions">
          <button type="submit" className="btn" disabled={busy}>
            {mode === 'create'
              ? 'ثبت قرارداد'
              : mode === 'edit'
                ? 'ذخیره تغییرات'
                : 'ثبت تمدید'}
          </button>
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={onClose}
          >
            انصراف
          </button>
        </div>
      </form>
    </Modal>
  );
}
