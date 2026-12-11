package com.manager.events_api.domain.event;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Collection;
import java.util.UUID;

public interface TicketBatchRepository extends JpaRepository<TicketBatch, UUID> {
    List<TicketBatch> findByEventId(UUID eventId);
    List<TicketBatch> findByEventIdIn(Collection<UUID> eventIds);
    boolean existsByEventIdAndAvailableQuantityGreaterThan(UUID eventId, int quantity);
}
