package ir.negahdar.salamat.modules.samemodel.repository;

import ir.negahdar.salamat.modules.samemodel.model.SameModelGroupAction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SameModelGroupActionRepository
        extends JpaRepository<SameModelGroupAction, Long> {
    List<SameModelGroupAction> findTop100ByOrderByCreatedAtDescIdDesc();
}
