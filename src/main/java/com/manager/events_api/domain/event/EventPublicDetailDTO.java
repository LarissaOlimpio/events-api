package com.manager.events_api.domain.event;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.List;

public record EventPublicDetailDTO(UUID id, String slug, String title, String description, EventCategory category,
                                   boolean remote, EventStatus status, OffsetDateTime startsAt,
                                   PublicAddress address, Long minPriceCents, boolean soldOut, List<Batch> batches) {
    public record PublicAddress(String venueName, String addressLine, String city, String uf) { }
    public record Batch(UUID id, String name, long priceCents, int remaining, boolean soldOut) { }
}
