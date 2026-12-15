package com.manager.events_api.domain.organization;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {
    boolean existsByStatusAndContactEmail(OrganizationStatus status, String email);

    @Query("""
            select organization
            from Organization organization
            where (:status is null or organization.status = :status)
              and (:q is null
                or lower(organization.name) like lower(concat('%', :q, '%'))
                or lower(organization.contactEmail) like lower(concat('%', :q, '%')))
            order by case
                when organization.status =
                    com.manager.events_api.domain.organization.OrganizationStatus.PENDING then 0
                else 1
                end,
                organization.createdAt desc
            """)
    Page<Organization> search(
            @Param("status") OrganizationStatus status,
            @Param("q") String q,
            Pageable pageable);

    @Query("""
            select organization.id as id,
                   count(distinct event.id) as eventsCount,
                   count(distinct case when event.date >= :now then event.id end)
                       as upcomingEventsCount,
                   count(distinct organizer.id) as organizersCount
            from Organization organization
            left join Event event on event.organization = organization
            left join User organizer on organizer.organization = organization
                and organizer.role = com.manager.events_api.domain.user.Role.ORGANIZER
            where organization.id in :ids
            group by organization.id
            """)
    List<OrganizationCounts> counts(
            @Param("ids") List<UUID> ids,
            @Param("now") OffsetDateTime now);

    interface OrganizationCounts {
        UUID getId();

        long getEventsCount();

        long getUpcomingEventsCount();

        long getOrganizersCount();
    }
}
