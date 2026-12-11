package com.manager.events_api.domain.event;

import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationStatus;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRepository;
import com.manager.events_api.infra.exceptions.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class TicketBatchServiceTest {
    private final TicketBatchRepository batches = mock(TicketBatchRepository.class);
    private final EventRepository events = mock(EventRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final TicketBatchService service = new TicketBatchService(batches, events, users);

    @BeforeEach void authenticateOrganizerB() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("organizer-b@example.com", "pw"));
    }

    @AfterEach void clearSecurityContext() { SecurityContextHolder.clearContext(); }

    @Test void organizerOfAnotherOrganizationCannotCreateBatch() {
        Event event = eventOwnedBy(org.mockito.Mockito.mock(Organization.class));
        when(events.findById(event.getId())).thenReturn(Optional.of(event));
        authorizeAsDifferentOrganization(event);

        assertThrows(AccessDeniedException.class, () -> service.create(event.getId(), request()));
        verify(batches, never()).save(any());
    }

    @Test void organizerOfAnotherOrganizationCannotUpdateBatch() {
        Event event = eventOwnedBy(org.mockito.Mockito.mock(Organization.class));
        authorizeAsDifferentOrganization(event);
        TicketBatch batch = batchOf(event);
        when(batches.findById(any())).thenReturn(Optional.of(batch));

        assertThrows(AccessDeniedException.class, () -> service.update(UUID.randomUUID(), request()));
        verify(batches, never()).save(any());
    }

    @Test void organizerOfAnotherOrganizationCannotDeleteBatch() {
        Event event = eventOwnedBy(org.mockito.Mockito.mock(Organization.class));
        authorizeAsDifferentOrganization(event);
        TicketBatch batch = batchOf(event);
        when(batches.findById(any())).thenReturn(Optional.of(batch));

        assertThrows(AccessDeniedException.class, () -> service.delete(UUID.randomUUID()));
        verify(batches, never()).delete(any());
    }

    @Test void publishFailsWhenNoBatchHasAvailability() {
        Event event = eventOwnedBy(org.mockito.Mockito.mock(Organization.class));
        when(event.getOrganization().getStatus()).thenReturn(OrganizationStatus.APPROVED);
        when(events.findById(event.getId())).thenReturn(Optional.of(event));
        when(users.findByEmail("organizer-b@example.com")).thenReturn(Optional.of(admin()));
        when(batches.existsByEventIdAndAvailableQuantityGreaterThan(event.getId(), 0)).thenReturn(false);

        assertThrows(BusinessException.class, () -> service.publish(event.getId()));
        verify(events, never()).save(any());
    }

    private void authorizeAsDifferentOrganization(Event event) {
        Organization orgB = org.mockito.Mockito.mock(Organization.class);
        when(orgB.getId()).thenReturn(UUID.randomUUID());
        when(event.getOrganization().getId()).thenReturn(UUID.randomUUID());
        User user = new User(); user.setRole(Role.ORGANIZER); user.setOrganization(orgB);
        when(users.findByEmail("organizer-b@example.com")).thenReturn(Optional.of(user));
    }

    private Event eventOwnedBy(Organization organization) {
        UUID eventId = UUID.randomUUID();
        when(organization.getId()).thenReturn(UUID.randomUUID());
        Event event = new Event();
        org.springframework.test.util.ReflectionTestUtils.setField(event, "id", eventId);
        event.setOrganization(organization);
        return event;
    }

    private TicketBatch batchOf(Event event) {
        TicketBatch batch = new TicketBatch();
        batch.setEvent(event); batch.setTotalQuantity(10); batch.setAvailableQuantity(10);
        return batch;
    }

    private TicketBatchRequestDTO request() {
        return new TicketBatchRequestDTO("Batch", BigDecimal.TEN, 10, 10);
    }

    private User admin() {
        User user = new User(); user.setRole(Role.ADMIN); return user;
    }
}
