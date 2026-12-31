package ir.negahdar.salamat.modules.contract.service;

import ir.negahdar.salamat.modules.contract.web.ContractDtos;
import java.util.List;

/** قرارداد سرویس و گارانتی با هشدار انقضا و هزینه (گام ۱۰). */
public interface ContractService {

    List<ContractDtos.Summary> list(String status, String expiry, String query);

    ContractDtos.Detail get(Long contractId);

    ContractDtos.Detail create(ContractDtos.Save dto);

    ContractDtos.Detail update(Long contractId, ContractDtos.Save dto);

    /** تمدید: قرارداد تازه ساخته و قرارداد قبلی «تمدیدشده» می‌شود. */
    ContractDtos.Detail renew(Long contractId, ContractDtos.Save dto);

    ContractDtos.Detail terminate(Long contractId, ContractDtos.Terminate dto);

    ContractDtos.Detail reactivate(Long contractId);

    ContractDtos.Detail updateInstallment(Long contractId, Long installmentId,
                                          ContractDtos.InstallmentUpdate dto);

    /** ارسال دستی هشدار انقضای قرارداد به مسئولان و سرپرست نت. */
    ContractDtos.NotifyResult notifyExpiry(Long contractId);

    ContractDtos.EquipmentContracts forEquipment(Long equipmentId);

    ContractDtos.EquipmentContracts updateWarranty(
            Long equipmentId, ContractDtos.WarrantyUpdate dto);

    /** ارسال دستی هشدار انقضای گارانتی دستگاه. */
    ContractDtos.WarrantyNotifyResult notifyWarrantyExpiry(Long equipmentId);

    ContractDtos.Report report();

    byte[] reportExcel();

    ContractDtos.Options options();
}
