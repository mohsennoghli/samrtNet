package ir.negahdar.salamat.modules.identity.repository;

import ir.negahdar.salamat.modules.identity.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {
}
