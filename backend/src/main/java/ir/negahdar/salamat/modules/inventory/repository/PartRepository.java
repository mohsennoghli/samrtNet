package ir.negahdar.salamat.modules.inventory.repository;

import ir.negahdar.salamat.modules.inventory.model.Part;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartRepository extends JpaRepository<Part, Long> {
}
