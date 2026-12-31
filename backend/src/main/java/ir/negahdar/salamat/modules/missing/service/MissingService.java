package ir.negahdar.salamat.modules.missing.service;

import ir.negahdar.salamat.modules.missing.web.MissingDtos;
import java.util.List;

/** «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲). */
public interface MissingService {

    MissingDtos.Options options();

    /** پرونده‌ها؛ فیلتر وضعیت (OPEN یعنی جستجو و UTL) و جست‌وجو. */
    List<MissingDtos.CaseItem> cases(String state, String query);

    MissingDtos.CaseDetail caseDetail(Long caseId);

    MissingDtos.CaseItem reportMissing(MissingDtos.ReportMissing dto);

    MissingDtos.CaseItem addAttempt(Long caseId,
                                    MissingDtos.AddAttempt dto);

    MissingDtos.CaseItem extendDeadline(Long caseId,
                                        MissingDtos.ExtendDeadline dto);

    MissingDtos.CaseItem markFound(Long caseId,
                                   MissingDtos.MarkFound dto);

    /** UTL بعد از مهلت جستجو، فقط با تأیید سرپرست نت/مدیر سیستم. */
    MissingDtos.CaseItem markUtl(Long caseId, MissingDtos.MarkUtl dto);

    MissingDtos.CaseItem reopenSearch(Long caseId,
                                      MissingDtos.ReopenSearch dto);

    /** ارسال دستی هشدار پرونده باز (جستجو یا UTL). */
    MissingDtos.NotifyResult notifyCase(Long caseId);

    /** درخواست‌های اسقاط؛ فیلتر وضعیت و جست‌وجو. */
    List<MissingDtos.DisposalItem> disposals(String state, String query);

    MissingDtos.DisposalItem requestDisposal(
            MissingDtos.RequestDisposal dto);

    MissingDtos.DisposalItem approveDisposal(Long disposalId,
                                             MissingDtos.DecideDisposal dto);

    MissingDtos.DisposalItem rejectDisposal(Long disposalId,
                                            MissingDtos.DecideDisposal dto);

    MissingDtos.Report report();

    byte[] reportExcel();

    MissingDtos.EquipmentMissing forEquipment(Long equipmentId);
}
