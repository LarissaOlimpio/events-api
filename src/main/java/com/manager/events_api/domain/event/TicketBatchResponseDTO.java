package com.manager.events_api.domain.event;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record TicketBatchResponseDTO(UUID id, UUID eventId, String name, BigDecimal price,
                                    int totalQuantity, int availableQuantity, OffsetDateTime createdAt) {
    public static TicketBatchResponseDTO from(TicketBatch batch) {
        return new TicketBatchResponseDTO(batch.getId(), batch.getEvent().getId(), batch.getName(), batch.getPrice(),
                batch.getTotalQuantity(), batch.getAvailableQuantity(), batch.getCreatedAt());
    }
}
