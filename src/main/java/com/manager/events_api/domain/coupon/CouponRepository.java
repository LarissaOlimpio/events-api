package com.manager.events_api.domain.coupon;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CouponRepository extends JpaRepository<Coupon, UUID> {

    Page<Coupon> getAllCouponByEventId(UUID eventId, Pageable pageable);
    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);
    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    @Query("select c from Coupon c join fetch c.event e where e.id = :eventId and lower(c.code) = lower(:code)")
    Optional<Coupon> findForValidation(@Param("eventId") UUID eventId, @Param("code") String code);
}
