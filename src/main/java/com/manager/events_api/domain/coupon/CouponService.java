package com.manager.events_api.domain.coupon;

import com.manager.events_api.domain.event.Event;
import com.manager.events_api.domain.event.EventRepository;
import com.manager.events_api.infra.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.time.Clock;
import java.time.Instant;

import com.manager.events_api.domain.event.EventStatus;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

@Service
public class CouponService {
    private final EventRepository eventRepository;
    private final CouponRepository couponRepository;
    private final CouponMapper couponMapper;
    private final UserRepository userRepository;
    private final Clock clock;

    public CouponService(CouponRepository couponRepository, EventRepository eventRepository, CouponMapper couponMapper, UserRepository userRepository, Clock clock) {
        this.couponRepository = couponRepository;
        this.eventRepository = eventRepository;
        this.couponMapper = couponMapper;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    public CouponValidationResponseDTO validateForCheckout(UUID eventId, String code) {
        Coupon coupon = couponRepository.findForValidation(eventId, code.trim())
                .orElseThrow(this::invalidCoupon);
        Instant now = Instant.now(clock);
        if (!coupon.isActive() || coupon.getValidFrom() == null || coupon.getValidUntil() == null
                || now.isBefore(coupon.getValidFrom().toInstant()) || now.isAfter(coupon.getValidUntil().toInstant())
                || (coupon.getMaxUses() != null && coupon.getUsedCount() >= coupon.getMaxUses())
                || coupon.getEvent().getStatus(clock) == EventStatus.FINISHED) {
            throw invalidCoupon();
        }
        return new CouponValidationResponseDTO(coupon.getCode(), coupon.getDiscount(), coupon.getValidUntil().toInstant());
    }

    private BusinessException invalidCoupon() {
        return new BusinessException("Coupon is invalid or expired", HttpStatus.UNPROCESSABLE_ENTITY, "COUPON_INVALID");
    }

    public Coupon addCouponToEvent(UUID eventId, CouponRequestDTO data) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new BusinessException("Event not found", org.springframework.http.HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND"));
        authorize(event);
        ensureOrganizationApproved(event);
        validateDiscount(data.discount());
        validateMaxUses(data.maxUses());
        validCouponDates(data.validFrom(), data.validUntil());
        ensureCodeAvailable(event.getOrganization().getId(), data.code(), null);
        Coupon newCoupon = couponMapper.map(data);
        newCoupon.setEvent(event);
        newCoupon.setOrganization(event.getOrganization());
        return couponRepository.save(newCoupon);

    }

    public Page<CouponResponseDTO> getAllCouponByEvent(UUID eventId, int page, int size) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new BusinessException("Event not found", org.springframework.http.HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND"));
        authorize(event);
        Pageable pageable = PageRequest.of(page, size);
        Page<Coupon> CouponPage = this.couponRepository.getAllCouponByEventId(eventId, pageable);
        return CouponPage.map(couponMapper::toResponseDTO);
    }

    @Transactional
    public Coupon updateCoupon(UUID couponId, CouponRequestDTO data) {
        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new BusinessException("Coupon not found.", org.springframework.http.HttpStatus.NOT_FOUND, "COUPON_NOT_FOUND"));
        authorize(coupon.getEvent());
        ensureOrganizationApproved(coupon.getEvent());
        validateDiscount(data.discount());
        validateMaxUses(data.maxUses());
        if (data.maxUses() != null && data.maxUses() < coupon.getUsedCount())
            throw new BusinessException("maxUses cannot be below usedCount");
        validCouponDates(data.validFrom(), data.validUntil());
        ensureCodeAvailable(coupon.getOrganization().getId(), data.code(), couponId);
        couponMapper.updateCouponFromDTO(data, coupon);
        return couponRepository.save(coupon);
    }

    public void deleteCoupon(UUID couponId) {
        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new BusinessException("Coupon not found.", org.springframework.http.HttpStatus.NOT_FOUND, "COUPON_NOT_FOUND"));
        authorize(coupon.getEvent());
        ensureOrganizationApproved(coupon.getEvent());
        couponRepository.delete(coupon);
    }

    @Transactional
    public Coupon setActive(UUID couponId, boolean active) {
        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new BusinessException("Coupon not found.", HttpStatus.NOT_FOUND, "COUPON_NOT_FOUND"));
        authorize(coupon.getEvent());
        ensureOrganizationApproved(coupon.getEvent());
        coupon.setActive(active);
        return couponRepository.save(coupon);
    }

    private void validCouponDates(OffsetDateTime validFrom, OffsetDateTime validUntil) {
        if (!validUntil.isAfter(validFrom)) {
            throw new BusinessException("validUntil must be after validFrom");
        }
        if (validUntil.isBefore(OffsetDateTime.now())) {
            throw new BusinessException("validUntil must not be in the past");
        }
    }

    private void validateDiscount(Integer discount) {
        if (discount == null || discount < 1 || discount > 100)
            throw new BusinessException("discount must be between 1 and 100");
    }

    private void validateMaxUses(Integer maxUses) {
        if (maxUses != null && maxUses < 1) throw new BusinessException("maxUses must be at least 1");
    }

    private void ensureCodeAvailable(UUID organizationId, String code, UUID exceptCouponId) {
        boolean exists = exceptCouponId == null
                ? couponRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)
                : couponRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, exceptCouponId);
        if (exists)
            throw new BusinessException("Coupon code already exists in organization", HttpStatus.CONFLICT, "DUPLICATE_COUPON_CODE");
    }

    private void authorize(Event event) {
        User user = userRepository.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName())
                .orElseThrow(() -> new AccessDeniedException("Forbidden"));
        if (user.getRole() != Role.ADMIN && (user.getOrganization() == null || event.getOrganization() == null || !event.getOrganization().getId().equals(user.getOrganization().getId())))
            throw new AccessDeniedException("Forbidden");
    }

    private void ensureOrganizationApproved(Event event) {
        if (event.getOrganization().getStatus() != com.manager.events_api.domain.organization.OrganizationStatus.APPROVED)
            throw new BusinessException("Organization is not approved", HttpStatus.CONFLICT, "ORGANIZATION_NOT_APPROVED");
    }

}
