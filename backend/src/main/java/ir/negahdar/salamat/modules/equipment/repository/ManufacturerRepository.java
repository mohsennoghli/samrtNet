package ir.negahdar.salamat.modules.equipment.repository;

import ir.negahdar.salamat.modules.equipment.model.Manufacturer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ManufacturerRepository extends JpaRepository<Manufacturer, Long> {
}
