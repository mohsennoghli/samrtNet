package ir.negahdar.salamat.modules.equipment.web;

import ir.negahdar.salamat.modules.equipment.service.EquipmentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    /** گزینه‌های انتخابی فرم ثبت/ویرایش دستگاه: دسته‌ها، سازندگان، مکان‌ها و کاربران فعال */
    @GetMapping("/form-options")
    public EquipmentDtos.FormOptions formOptions() {
        return equipmentService.formOptions();
    }

    /** جستجوی اول: جستجو در کد، نام، سریال و مدل */
    @GetMapping("/search")
    public List<EquipmentDtos.Response> search(@RequestParam("q") String q) {
        return equipmentService.search(q);
    }

    /** پیدا کردن دستگاه با کد (اسکن QR/بارکد برچسب یا ورود دستی کد) */
    @GetMapping("/by-code/{code}")
    public EquipmentDtos.Response getByCode(@PathVariable String code) {
        return equipmentService.getByCode(code);
    }

    @GetMapping("/{id}")
    public EquipmentDtos.Response getById(@PathVariable Long id) {
        return equipmentService.getById(id);
    }

    /** پرونده کامل تجهیز: همه اطلاعات تجهیز */
    @GetMapping("/{id}/complete-record")
    public EquipmentDtos.CompleteRecord getCompleteRecord(@PathVariable Long id) {
        return equipmentService.getCompleteRecord(id);
    }

    @GetMapping
    public List<EquipmentDtos.Response> listAll() {
        return equipmentService.listAll();
    }

    @PostMapping
    public ResponseEntity<EquipmentDtos.Response> create(@Valid @RequestBody EquipmentDtos.Create dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(equipmentService.create(dto));
    }

    @PutMapping("/{id}")
    public EquipmentDtos.Response update(@PathVariable Long id, @Valid @RequestBody EquipmentDtos.Update dto) {
        return equipmentService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        equipmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
