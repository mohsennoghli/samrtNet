package ir.negahdar.salamat.modules.contract.service;

import ir.negahdar.salamat.modules.contract.web.RecallDtos;
import java.util.List;

/** فراخوان (Recall) دستگاه و قطعه با اطلاع‌رسانی به مسئولان (گام ۹). */
public interface RecallService {

    List<RecallDtos.Summary> list(String status, String severity,
                                  String sourceType, String query);

    RecallDtos.Detail get(Long recallId);

    /** پیش‌نمایش تطبیق خودکار معیار با دستگاه‌های موجود، بدون ثبت. */
    RecallDtos.Preview preview(RecallDtos.Criteria criteria);

    /** ثبت فراخوان، تطبیق خودکار و اطلاع‌رسانی داخل برنامه و ایمیل/پیامک. */
    RecallDtos.CreateResult create(RecallDtos.Create dto);

    RecallDtos.Detail update(Long recallId, RecallDtos.Update dto);

    /** تطبیق دوباره معیار؛ دستگاه‌های تازه‌مشمول اضافه و اطلاع‌رسانی می‌شوند. */
    RecallDtos.CreateResult rematch(Long recallId);

    RecallDtos.Detail addEquipment(Long recallId, RecallDtos.AddEquipment dto);

    RecallDtos.Detail removeEquipment(Long recallId, Long itemId);

    /** تغییر وضعیت اقدام یک دستگاه مشمول توسط مسئول آن یا سرپرست نت. */
    RecallDtos.Detail updateAction(Long recallId, Long itemId,
                                   RecallDtos.ActionUpdate dto);

    /** ارسال دوباره اطلاع فراخوان به مسئولان دستگاه‌های تمام‌نشده و سرپرست. */
    RecallDtos.CreateResult notifyAgain(Long recallId);

    /** بستن فراخوان؛ فقط وقتی اقدام همه دستگاه‌ها تمام شده باشد. */
    RecallDtos.Detail close(Long recallId, RecallDtos.CloseRequest dto);

    RecallDtos.Detail reopen(Long recallId);

    RecallDtos.Report report();

    byte[] reportExcel();

    RecallDtos.Options options();

    RecallDtos.EquipmentRecalls forEquipment(Long equipmentId);
}
