package ir.negahdar.salamat.modules.equipment.service;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.web.EquipmentDtos;

import java.util.List;

public interface EquipmentService {
    public EquipmentDtos.Response create(EquipmentDtos.Create dto);
    public EquipmentDtos.Response getById(Long id);
    /** پیدا کردن دستگاه با کدش (اسکن QR/بارکد یا ورود دستی کد) */
    public EquipmentDtos.Response getByCode(String code);
    public List<EquipmentDtos.Response> listAll();
    public List<EquipmentDtos.Response> search(String q);
    public EquipmentDtos.Response update(Long id, EquipmentDtos.Update dto);
    /** گزینه‌های انتخابی فرم ثبت/ویرایش: دسته‌ها، سازندگان، مکان‌ها و کاربران فعال */
    public EquipmentDtos.FormOptions formOptions();
    public void delete(Long id);
    public EquipmentDtos.CompleteRecord getCompleteRecord(Long id);
    public Equipment findOrThrow(Long id);
    public EquipmentDtos.Response toResponse(Equipment e);
}
