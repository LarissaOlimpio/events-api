package com.manager.events_api.domain.coupon;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.MappingTarget;
import org.mapstruct.Mapping;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface CouponMapper {

    @Mapping(target = "organization", ignore = true)
    @Mapping(target = "usedCount", ignore = true)
    @Mapping(target = "active", ignore = true)
    Coupon map(CouponRequestDTO couponRequestDTO);

    CouponResponseDTO toResponseDTO(Coupon coupon);

    @Mapping(target = "organization", ignore = true)
    @Mapping(target = "event", ignore = true)
    @Mapping(target = "usedCount", ignore = true)
    @Mapping(target = "active", ignore = true)
    void updateCouponFromDTO(CouponRequestDTO dto, @MappingTarget Coupon coupon);
}
