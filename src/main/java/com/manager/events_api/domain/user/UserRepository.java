package com.manager.events_api.domain.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    java.util.List<User> findByOrganizationIdAndRole(UUID organizationId, Role role);
    boolean existsByEmail(String data);

    Page<User> findByNameContainingIgnoreCase(String name, Pageable pageable);

    boolean existsByEmailAndIdNot(String email, UUID userId);

    Optional<User> findByEmail(String username);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCase(String email);
}
