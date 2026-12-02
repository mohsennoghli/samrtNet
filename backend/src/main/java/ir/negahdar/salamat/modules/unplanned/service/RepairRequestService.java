package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.modules.unplanned.model.RepairRequest;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;

import java.util.List;

public interface RepairRequestService {
    public RepairRequestDtos.Response create(RepairRequestDtos.Create dto);
    public List<RepairRequestDtos.Response> listAll();
    public RepairRequestDtos.Response getById(Long id);
    public WorkOrderDtos.Response convertToWorkOrder(Long id);
    public RepairRequestDtos.Response reject(Long id, String reason);
    public RepairRequest findOrThrow(Long id);
    public RepairRequestDtos.Response toResponse(RepairRequest r);
}
