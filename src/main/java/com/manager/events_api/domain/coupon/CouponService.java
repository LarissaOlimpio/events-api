package com.manager.events_api.domain.coupon;

import com.manager.events_api.domain.event.Event;
import com.manager.events_api.domain.event.EventRepository;
import com.manager.events_api.infra.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.UUID;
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

    public CouponService(CouponRepository couponRepository, EventRepository eventRepository, CouponMapper couponMapper, UserRepository userRepository) {
        this.couponRepository = couponRepository;
        this.eventRepository = eventRepository;
        this.couponMapper = couponMapper;
        this.userRepository = userRepository;
    }

    public Coupon addCouponToEvent(UUID eventId, CouponRequestDTO data) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new BusinessException("Event not found", org.springframework.http.HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND"));
        authorize(event);
        validateDiscount(data.discount());
        validCouponDates(data.validFrom(), data.validUntil());
        Coupon newCoupon = couponMapper.map(data);
        newCoupon.setEvent(event);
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
        validateDiscount(data.discount());
        validCouponDates(data.validFrom(), data.validUntil());
        couponMapper.updateCouponFromDTO(data, coupon);
        return couponRepository.save(coupon);
    }

    public void deleteCoupon(UUID couponId) {
        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new BusinessException("Coupon not found.", org.springframework.http.HttpStatus.NOT_FOUND, "COUPON_NOT_FOUND"));
        authorize(coupon.getEvent());
        couponRepository.delete(coupon);
    }

    private void validCouponDates(OffsetDateTime validFrom, OffsetDateTime validUntil) {
        if (validFrom.isAfter(validUntil)) {
            throw new BusinessException("validFrom must be before valid Until");
        }
        if (validUntil.isBefore(OffsetDateTime.now())) {
            throw new BusinessException("validUntil must not be in the past");
        }
    }

    private void validateDiscount(Integer discount) {
        if (discount == null || discount < 1 || discount > 100) throw new BusinessException("discount must be between 1 and 100");
    }

    private void authorize(Event event) {
        User user = userRepository.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName())
                .orElseThrow(() -> new AccessDeniedException("Forbidden"));
        if (user.getRole() != Role.ADMIN && (user.getOrganization() == null || event.getOrganization() == null || !event.getOrganization().getId().equals(user.getOrganization().getId())))
            throw new AccessDeniedException("Forbidden");
    }

}
