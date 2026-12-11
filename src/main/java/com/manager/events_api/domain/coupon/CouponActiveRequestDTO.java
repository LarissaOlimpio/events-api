package com.manager.events_api.domain.coupon;

import jakarta.validation.constraints.NotNull;

public record CouponActiveRequestDTO(@NotNull Boolean active) { }
