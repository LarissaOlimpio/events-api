package com.manager.events_api.domain.organization;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationInvitationRepository
        extends JpaRepository<OrganizationInvitation, UUID> {
    Optional<OrganizationInvitation> findFirstByOrganizationIdOrderByCreatedAtDesc(UUID id);

    Optional<OrganizationInvitation> findByTokenHash(String hash);

    List<OrganizationInvitation> findByOrganizationIdAndAcceptedAtIsNull(UUID id);
}
