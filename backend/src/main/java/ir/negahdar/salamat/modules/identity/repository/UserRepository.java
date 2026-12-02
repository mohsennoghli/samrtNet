package ir.negahdar.salamat.modules.identity.repository;

import ir.negahdar.salamat.modules.identity.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
