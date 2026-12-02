package ir.negahdar.salamat.controller;

import ir.negahdar.salamat.dto.EquipmentDtos;
import ir.negahdar.salamat.service.EquipmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    /** جستجوی اول: جستجو در کد، نام، سریال و مدل */
    @GetMapping("/search")
    public List<EquipmentDtos.Response> search(@RequestParam("q") String q) {
        return equipmentService.search(q);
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
    public EquipmentDtos.Response update(@PathVariable Long id, @RequestBody EquipmentDtos.Update dto) {
        return equipmentService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        equipmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
