package com.manager.events_api.domain.event;

import java.time.OffsetDateTime;
import java.util.UUID;

public record EventSummaryDTO(UUID id, String slug, String title, EventCategory category, boolean remote,
                              String city, String venueName, OffsetDateTime startsAt,
                              long minPriceCents, boolean soldOut) { }
