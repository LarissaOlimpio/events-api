package com.manager.events_api.domain.event;

import com.manager.events_api.domain.address.AddressResponseDTO;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.math.BigDecimal;

public record EventResponseDTO(
        UUID id,
        String title,
        String description,
        String eventUrl,
        Boolean remote,
        OffsetDateTime date,
        AddressResponseDTO address,
        BigDecimal price,
        String slug,
        EventCategory category
) {
}
