package ir.negahdar.salamat.modules.identity.repository;

import ir.negahdar.salamat.modules.identity.model.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByMobile(String mobile);

    /** کاربران فعال یک نقش؛ برای گیرنده «سرپرست نت» در یادآوری سررسید. */
    List<User> findByRoleNameAndActiveTrue(String roleName);
}
