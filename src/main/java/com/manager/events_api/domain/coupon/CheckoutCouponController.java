package com.manager.events_api.domain.coupon;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkout/coupons")
public class CheckoutCouponController {
    private final CouponService couponService;

    public CheckoutCouponController(CouponService couponService) { this.couponService = couponService; }

    @PostMapping("/validate")
    public CouponValidationResponseDTO validate(@Valid @RequestBody CouponValidationRequestDTO request) {
        return couponService.validateForCheckout(request.eventId(), request.code());
    }
}
