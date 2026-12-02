package com.leadflow.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link User} entities.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByActiveTrue();

    Page<User> findByRoleIn(Collection<Role> roles, Pageable pageable);

    Page<User> findByRoleInAndActive(Collection<Role> roles, boolean active, Pageable pageable);

    List<User> findByRoleAndActiveOrderByIdAsc(Role role, boolean active);
}
