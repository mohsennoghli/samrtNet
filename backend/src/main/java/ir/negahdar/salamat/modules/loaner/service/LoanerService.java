package ir.negahdar.salamat.modules.loaner.service;

import ir.negahdar.salamat.modules.loaner.web.LoanerDtos;
import java.util.List;

/** دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها با سابقه (گام ۱۱). */
public interface LoanerService {

    LoanerDtos.Options options();

    /** استخر جایگزین؛ فیلتر وضعیت موجود/در استفاده/خارج از سرویس و جست‌وجو. */
    List<LoanerDtos.PoolItem> pool(String state, String query);

    LoanerDtos.PoolItem registerLoaner(LoanerDtos.RegisterLoaner dto);

    LoanerDtos.PoolItem removeFromPool(Long equipmentId);

    /** تحویل‌ها؛ فیلتر باز/معوق/برگشته و جست‌وجو. */
    List<LoanerDtos.AssignmentItem> assignments(String state, String query);

    LoanerDtos.AssignmentDetail assignment(Long assignmentId);

    LoanerDtos.AssignmentItem deliver(LoanerDtos.Deliver dto);

    LoanerDtos.AssignmentItem returnLoaner(Long assignmentId,
                                           LoanerDtos.ReturnLoaner dto);

    LoanerDtos.AssignmentItem extendReturn(Long assignmentId,
                                           LoanerDtos.ExtendReturn dto);

    /** ارسال دستی هشدار برگشت برای یک تحویل باز. */
    LoanerDtos.NotifyResult notifyReturn(Long assignmentId);

    /** جابه‌جایی‌ها؛ فیلتر دلیل و جست‌وجو. */
    List<LoanerDtos.TransferItem> transfers(String reason, String query);

    LoanerDtos.TransferItem transfer(LoanerDtos.TransferCreate dto);

    LoanerDtos.Report report();

    byte[] reportExcel();

    LoanerDtos.EquipmentLoaner forEquipment(Long equipmentId);
}
