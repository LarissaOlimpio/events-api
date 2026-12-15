package com.manager.events_api.domain.event;

import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationStatus;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRepository;
import com.manager.events_api.support.TestFixtures;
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
        Organization organization = TestFixtures.organizationWithId(OrganizationStatus.APPROVED);
        Event event = eventOwnedBy(organization);
        when(events.findById(event.getId())).thenReturn(Optional.of(event));
        authorizeAsDifferentOrganization(event);

        assertThrows(AccessDeniedException.class, () -> service.create(event.getId(), request()));
        verify(batches, never()).save(any());
    }

    @Test void organizerOfAnotherOrganizationCannotUpdateBatch() {
        Organization organization = TestFixtures.organizationWithId(OrganizationStatus.APPROVED);
        Event event = eventOwnedBy(organization);
        authorizeAsDifferentOrganization(event);
        TicketBatch batch = batchOf(event);
        when(batches.findById(any())).thenReturn(Optional.of(batch));

        assertThrows(AccessDeniedException.class, () -> service.update(UUID.randomUUID(), request()));
        verify(batches, never()).save(any());
    }

    @Test void organizerOfAnotherOrganizationCannotDeleteBatch() {
        Organization organization = TestFixtures.organizationWithId(OrganizationStatus.APPROVED);
        Event event = eventOwnedBy(organization);
        authorizeAsDifferentOrganization(event);
        TicketBatch batch = batchOf(event);
        when(batches.findById(any())).thenReturn(Optional.of(batch));

        assertThrows(AccessDeniedException.class, () -> service.delete(UUID.randomUUID()));
        verify(batches, never()).delete(any());
    }

    @Test void publishFailsWhenNoBatchHasAvailability() {
        Organization organization = TestFixtures.organizationWithId(OrganizationStatus.APPROVED);
        Event event = eventOwnedBy(organization);
        when(events.findById(event.getId())).thenReturn(Optional.of(event));
        when(users.findByEmail("organizer-b@example.com")).thenReturn(Optional.of(admin()));
        when(batches.existsByEventIdAndAvailableQuantityGreaterThan(event.getId(), 0)).thenReturn(false);

        assertThrows(BusinessException.class, () -> service.publish(event.getId()));
        verify(events, never()).save(any());
    }

    private void authorizeAsDifferentOrganization(Event event) {
        Organization orgB = TestFixtures.organizationWithId(OrganizationStatus.APPROVED);
        User user = TestFixtures.user("organizer-b@example.com", Role.ORGANIZER, orgB);
        when(users.findByEmail("organizer-b@example.com")).thenReturn(Optional.of(user));
    }

    private Event eventOwnedBy(Organization organization) {
        return TestFixtures.event(organization);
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
        return TestFixtures.user("organizer-b@example.com", Role.ADMIN, null);
    }
}
