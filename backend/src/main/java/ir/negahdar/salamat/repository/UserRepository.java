package ir.negahdar.salamat.repository;

import ir.negahdar.salamat.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
