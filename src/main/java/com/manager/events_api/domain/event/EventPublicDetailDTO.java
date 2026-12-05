package com.manager.events_api.domain.event;

import java.time.OffsetDateTime;
import java.util.UUID;

public record EventPublicDetailDTO(UUID id, String slug, String title, String description, EventCategory category,
                                   boolean remote, EventStatus status, OffsetDateTime startsAt,
                                   PublicAddress address, long minPriceCents, boolean soldOut) {
    public record PublicAddress(String venueName, String addressLine, String city, String uf) { }
}
