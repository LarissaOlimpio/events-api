package com.manager.events_api.domain.event;

import com.manager.events_api.domain.organization.OrganizationStatus;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRepository;
import com.manager.events_api.infra.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;

@Service
public class TicketBatchService {
    private final TicketBatchRepository batches;
    private final EventRepository events;
    private final UserRepository users;

    public TicketBatchService(TicketBatchRepository batches, EventRepository events, UserRepository users) {
        this.batches = batches;
        this.events = events;
        this.users = users;
    }

    @Transactional
    public TicketBatchResponseDTO create(UUID eventId, TicketBatchRequestDTO data) {
        Event event = event(eventId);
        authorize(event);
        TicketBatch batch = new TicketBatch();
        batch.setEvent(event);
        update(batch, data);
        return TicketBatchResponseDTO.from(batches.save(batch));
    }

    public List<TicketBatchResponseDTO> list(UUID eventId) {
        Event event = event(eventId);
        authorize(event);
        return batches.findByEventId(eventId).stream().map(TicketBatchResponseDTO::from).toList();
    }

    @Transactional
    public TicketBatchResponseDTO update(UUID batchId, TicketBatchRequestDTO data) {
        TicketBatch batch = batches.findById(batchId).orElseThrow(() -> new BusinessException("Ticket batch not found", HttpStatus.NOT_FOUND));
        authorize(batch.getEvent());
        int sold = batch.getTotalQuantity() - batch.getAvailableQuantity();
        if (data.totalQuantity() < sold) throw new BusinessException("totalQuantity cannot be below sold quantity");
        update(batch, data);
        return TicketBatchResponseDTO.from(batches.save(batch));
    }

    @Transactional
    public void delete(UUID batchId) {
        TicketBatch batch = batches.findById(batchId).orElseThrow(() -> new BusinessException("Ticket batch not found", HttpStatus.NOT_FOUND));
        authorize(batch.getEvent());
        batches.delete(batch);
    }

    @Transactional
    public void publish(UUID eventId) {
        Event event = event(eventId);
        authorize(event);
        if (!batches.existsByEventIdAndAvailableQuantityGreaterThan(eventId, 0))
            throw new BusinessException("Event requires an available ticket batch to publish");
        if (event.getOrganization().getStatus() != OrganizationStatus.APPROVED)
            throw new BusinessException("Organization must be approved to publish");
        event.setPublicationStatus(PublicationStatus.PUBLISHED);
        events.save(event);
    }

    @Transactional
    public void unpublish(UUID eventId) {
        Event event = event(eventId);
        authorize(event);
        event.setPublicationStatus(PublicationStatus.DRAFT);
        events.save(event);
    }

    private void update(TicketBatch batch, TicketBatchRequestDTO data) {
        if (data.availableQuantity() > data.totalQuantity()) throw new BusinessException("availableQuantity cannot exceed totalQuantity");
        batch.setName(data.name());
        batch.setPrice(data.price());
        batch.setTotalQuantity(data.totalQuantity());
        batch.setAvailableQuantity(data.availableQuantity());
    }

    private Event event(UUID id) {
        return events.findById(id).orElseThrow(() -> new BusinessException("Event not found", HttpStatus.NOT_FOUND));
    }

    private void authorize(Event event) {
        User user = users.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName())
                .orElseThrow(() -> new AccessDeniedException("Forbidden"));
        if (user.getRole() != Role.ADMIN && (user.getOrganization() == null || event.getOrganization() == null
                || !user.getOrganization().getId().equals(event.getOrganization().getId())))
            throw new AccessDeniedException("Forbidden");
    }
}
