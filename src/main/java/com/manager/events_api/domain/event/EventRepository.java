package com.manager.events_api.domain.event;

import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EventRepository extends JpaRepository<Event, UUID>, JpaSpecificationExecutor<Event> {

    @Override
    @NonNull
    @EntityGraph(attributePaths = {"address"})
    Page<Event> findAll(@NonNull Specification<Event> spec, @NonNull Pageable pageable);

    @Override
    @NonNull
    @EntityGraph(attributePaths = {"address", "coupons"})
    Optional<Event> findById(UUID eventId);

    boolean existsByTitleAndDate(String title, OffsetDateTime date);
    boolean existsByTitle(String title);

    boolean existsByDateGreaterThanEqual(OffsetDateTime date);

    boolean existsByDateLessThan(OffsetDateTime date);

    long countByDateGreaterThanEqual(OffsetDateTime date);

    long countByDateLessThan(OffsetDateTime date);

    long countByOrganizationIdAndDateGreaterThanEqual(UUID organizationId, OffsetDateTime date);

    long countByOrganizationIdAndDateLessThan(UUID organizationId, OffsetDateTime date);

    boolean existsBySlug(String slug);

    @EntityGraph(attributePaths = {"address"})
    Optional<Event> findBySlug(String slug);

    @Query("select distinct a.city from Event e join e.address a where e.date >= :now and e.publicationStatus = com.manager.events_api.domain.event.PublicationStatus.PUBLISHED and a.city is not null order by a.city")
    List<String> findUpcomingCities(@Param("now") OffsetDateTime now);
}
