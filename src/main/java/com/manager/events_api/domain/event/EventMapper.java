package com.manager.events_api.domain.event;

import com.manager.events_api.domain.address.AddressMapper;
import com.manager.events_api.domain.coupon.CouponMapper;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.MappingTarget;
import org.mapstruct.Mapping;

@Mapper(
        componentModel = MappingConstants.ComponentModel.SPRING,
        uses = {AddressMapper.class, CouponMapper.class}
)
public interface EventMapper {

    @Mapping(target = "organization", ignore = true)
    Event map(EventRequestDTO eventRequestDTO);

    @Mapping(source = "organization.id", target = "organizationId")
    @Mapping(source = "organization.name", target = "organizationName")
    EventResponseDTO toResponseDTO(Event event);

    @Mapping(source = "organization.id", target = "organizationId")
    @Mapping(source = "organization.name", target = "organizationName")
    EventDetailsDTO toDetailsDTO(Event event);

    @Mapping(target = "slug", ignore = true)
    @Mapping(target = "organization", ignore = true)
    void updateEventFromDTO(EventRequestDTO dto, @MappingTarget Event event);
}
