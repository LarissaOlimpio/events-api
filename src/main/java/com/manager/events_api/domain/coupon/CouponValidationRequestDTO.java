package com.manager.events_api.domain.coupon;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CouponValidationRequestDTO(@NotNull UUID eventId, @NotBlank @Size(max = 100) String code) {
    public CouponValidationRequestDTO {
        if (code != null) code = code.trim();
    }
}
