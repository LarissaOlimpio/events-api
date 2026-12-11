package com.manager.events_api.domain.coupon;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.UUID;

@RestController
@RequestMapping("/api/coupon")
public class CouponController {
    private final CouponService couponService;
    private final CouponMapper couponMapper;

    public CouponController(CouponService couponService, CouponMapper couponMapper) {
        this.couponService = couponService;
        this.couponMapper = couponMapper;
    }

    @PostMapping("event/{eventId}")
    public ResponseEntity<CouponResponseDTO> create(@PathVariable UUID eventId, @RequestBody @Valid CouponRequestDTO data) {
        Coupon newCoupon = this.couponService.addCouponToEvent(eventId, data);
        CouponResponseDTO response = couponMapper.toResponseDTO(newCoupon);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("event/{eventId}")
    public ResponseEntity<Page<CouponResponseDTO>> getCoupons(@PathVariable UUID eventId, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        Page<CouponResponseDTO> allCoupons = this.couponService.getAllCouponByEvent(eventId, page, size);
        return ResponseEntity.ok(allCoupons);
    }

    @PutMapping("/{couponId}")
    public ResponseEntity<CouponResponseDTO> update(@PathVariable UUID couponId, @RequestBody @Valid CouponRequestDTO data) {
        Coupon updatedCoupon = this.couponService.updateCoupon(couponId, data);
        return ResponseEntity.ok(couponMapper.toResponseDTO(updatedCoupon));
    }

    @PatchMapping("/{couponId}/active")
    public ResponseEntity<CouponResponseDTO> setActive(@PathVariable UUID couponId, @RequestBody @Valid CouponActiveRequestDTO data) {
        Coupon coupon = couponService.setActive(couponId, data.active());
        return ResponseEntity.ok(couponMapper.toResponseDTO(coupon));
    }

    @DeleteMapping("/{couponId}")
    public ResponseEntity<Void> delete(@PathVariable UUID couponId) {
        this.couponService.deleteCoupon(couponId);
        return ResponseEntity.noContent().build();
    }
}
