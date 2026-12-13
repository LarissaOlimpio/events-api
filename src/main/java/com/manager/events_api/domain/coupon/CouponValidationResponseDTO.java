package com.manager.events_api.domain.coupon;

import java.time.Instant;

public record CouponValidationResponseDTO(String code, Integer percentOff, Instant validUntil) { }
