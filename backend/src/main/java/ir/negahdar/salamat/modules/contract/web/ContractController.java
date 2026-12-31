package ir.negahdar.salamat.modules.contract.web;

import ir.negahdar.salamat.modules.contract.service.ContractService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * قرارداد سرویس و گارانتی (گام ۱۰): ثبت قرارداد برای دستگاه یا گروه
 * دستگاه با اقساط و سطح خدمت، تمدید با سابقه، هشدار انقضا، گارانتی
 * دستگاه، گزارش هزینه سالانه و قراردادهای رو به انقضا با خروجی اکسل.
 */
@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @GetMapping
    public List<ContractDtos.Summary> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String expiry,
            @RequestParam(required = false) String q) {
        return contractService.list(status, expiry, q);
    }

    @GetMapping("/options")
    public ContractDtos.Options options() {
        return contractService.options();
    }

    @GetMapping("/report")
    public ContractDtos.Report report() {
        return contractService.report();
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("contract-warranty-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(contractService.reportExcel());
    }

    @GetMapping("/equipment/{equipmentId}")
    public ContractDtos.EquipmentContracts forEquipment(
            @PathVariable Long equipmentId) {
        return contractService.forEquipment(equipmentId);
    }

    @PutMapping("/warranty/{equipmentId}")
    public ContractDtos.EquipmentContracts updateWarranty(
            @PathVariable Long equipmentId,
            @Valid @RequestBody ContractDtos.WarrantyUpdate dto) {
        return contractService.updateWarranty(equipmentId, dto);
    }

    @PostMapping("/warranty/{equipmentId}/notify")
    public ContractDtos.WarrantyNotifyResult notifyWarrantyExpiry(
            @PathVariable Long equipmentId) {
        return contractService.notifyWarrantyExpiry(equipmentId);
    }

    @GetMapping("/{contractId}")
    public ContractDtos.Detail get(@PathVariable Long contractId) {
        return contractService.get(contractId);
    }

    @PostMapping
    public ContractDtos.Detail create(@Valid @RequestBody ContractDtos.Save dto) {
        return contractService.create(dto);
    }

    @PutMapping("/{contractId}")
    public ContractDtos.Detail update(@PathVariable Long contractId,
                                      @Valid @RequestBody ContractDtos.Save dto) {
        return contractService.update(contractId, dto);
    }

    @PostMapping("/{contractId}/renew")
    public ContractDtos.Detail renew(@PathVariable Long contractId,
                                     @Valid @RequestBody ContractDtos.Save dto) {
        return contractService.renew(contractId, dto);
    }

    @PostMapping("/{contractId}/terminate")
    public ContractDtos.Detail terminate(
            @PathVariable Long contractId,
            @Valid @RequestBody ContractDtos.Terminate dto) {
        return contractService.terminate(contractId, dto);
    }

    @PostMapping("/{contractId}/reactivate")
    public ContractDtos.Detail reactivate(@PathVariable Long contractId) {
        return contractService.reactivate(contractId);
    }

    @PutMapping("/{contractId}/installments/{installmentId}")
    public ContractDtos.Detail updateInstallment(
            @PathVariable Long contractId, @PathVariable Long installmentId,
            @Valid @RequestBody ContractDtos.InstallmentUpdate dto) {
        return contractService.updateInstallment(contractId, installmentId, dto);
    }

    @PostMapping("/{contractId}/notify")
    public ContractDtos.NotifyResult notifyExpiry(@PathVariable Long contractId) {
        return contractService.notifyExpiry(contractId);
    }
}
