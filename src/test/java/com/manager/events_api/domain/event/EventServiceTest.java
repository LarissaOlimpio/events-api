package com.manager.events_api.domain.event;

import com.manager.events_api.domain.address.Address;
import com.manager.events_api.domain.address.AddressMapper;
import com.manager.events_api.domain.address.AddressRequestDTO;
import com.manager.events_api.infra.exceptions.BusinessException;
import com.manager.events_api.infra.exceptions.EventFinishedException;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRepository;
import com.manager.events_api.domain.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.Clock;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationRepository;
import com.manager.events_api.domain.organization.OrganizationStatus;
import com.manager.events_api.support.TestFixtures;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class EventServiceTest {
    private static final UUID TEST_ORG_ID = UUID.randomUUID();

    @Mock
    private EventRepository repository;

    @Mock
    private EventMapper eventMapper;

    @Mock
    private AddressMapper addressMapper;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    private EventService eventService;

    @BeforeEach
    void setUpAuthenticatedAdmin() {
        eventService = new EventService(repository, eventMapper, addressMapper, userRepository, Clock.systemUTC(), organizationRepository);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@example.com", "password"));
    }

    private void stubAdminUser() {
        User admin = new User();
        admin.setEmail("admin@example.com");
        admin.setRole(Role.ADMIN);
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
    }

    private void stubAdminCreation() {
        stubAdminUser();
        when(organizationRepository.findById(TEST_ORG_ID))
                .thenReturn(Optional.of(TestFixtures.organization()));
    }

    private void stubOrganizerCreation() {
        User organizer = TestFixtures.user("organizer@example.com", Role.ORGANIZER,
                TestFixtures.organizationWithId(OrganizationStatus.APPROVED));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(organizer));
    }

    @Test
    void organizersAreAuthorizedByOrganizationForEventReadUpdateAndDelete() {
        Organization orgA = TestFixtures.organizationWithId(OrganizationStatus.APPROVED);
        Organization orgB = TestFixtures.organizationWithId(OrganizationStatus.APPROVED);
        User organizerA = new User(); organizerA.setEmail("a@example.com"); organizerA.setRole(Role.ORGANIZER); organizerA.setOrganization(orgA);
        User organizerSameOrg = new User(); organizerSameOrg.setEmail("same@example.com"); organizerSameOrg.setRole(Role.ORGANIZER); organizerSameOrg.setOrganization(orgB);
        Event event = new Event(); event.setOrganization(orgB); event.setDate(OffsetDateTime.now().plusDays(2));
        UUID eventId = UUID.randomUUID();
        when(repository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail("a@example.com")).thenReturn(Optional.of(organizerA));
        when(userRepository.findByEmail("same@example.com")).thenReturn(Optional.of(organizerSameOrg));

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("a@example.com", "pw"));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> eventService.getEventDetails(eventId));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> eventService.updateEvent(eventId, new EventRequestDTO("Title", "Description", OffsetDateTime.now().plusDays(3), true, "https://x", null, EventCategory.PARTY, TEST_ORG_ID)));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> eventService.deleteEvent(eventId));

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("same@example.com", "pw"));
        EventDetailsDTO details = new EventDetailsDTO(eventId, "Title", "Description", "https://x", true, event.getDate(), null, java.util.List.of(), BigDecimal.ZERO, null, null);
        when(eventMapper.toDetailsDTO(event)).thenReturn(details);
        assertEquals(details, eventService.getEventDetails(eventId));
        EventRequestDTO update = new EventRequestDTO("Title", "Description", OffsetDateTime.now().plusDays(3), true, "https://x", null, EventCategory.PARTY, TEST_ORG_ID);
        when(repository.save(event)).thenReturn(event);
        assertEquals(event, eventService.updateEvent(eventId, update));
        eventService.deleteEvent(eventId);
        verify(repository).delete(event);

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin@example.com", "pw"));
        stubAdminUser();
        assertEquals(details, eventService.getEventDetails(eventId));
    }

    @Test
    void shouldCreateEventSuccessfullyWhenEventIsRemoteAndClearAddress() {
        stubAdminCreation();
        EventRequestDTO data = new EventRequestDTO(
                "Workshop Java",
                "Description",
                OffsetDateTime.now().plusDays(5),
                true,
                "http://event.com",
                null,
                EventCategory.PARTY, TEST_ORG_ID);
        Event event = new Event();
        event.setRemote(true);
        when(eventMapper.map(data)).thenReturn(event);
        when(repository.save(any(Event.class))).thenReturn(event);
        Event result = eventService.createEvent(data);

        assertNotNull(result);
        assertTrue(result.getRemote());
        assertNull(result.getAddress());
        assertEquals("workshop-java", result.getSlug());
        verify(eventMapper).map(data);
        verify(repository).save(any(Event.class));

    }

    @Test
    void slugRemovesAccentsAndPunctuationAndUsesCollisionSuffix() {
        stubAdminCreation();
        EventRequestDTO data = new EventRequestDTO("Café: Rock & Roll!", "Description", OffsetDateTime.now().plusDays(5), true,
                "http://event.com", null, EventCategory.PARTY, TEST_ORG_ID);
        Event event = new Event(); event.setRemote(true);
        when(repository.existsByTitleAndDate(data.title(), data.date())).thenReturn(false);
        when(repository.existsBySlug("cafe-rock-roll")).thenReturn(true);
        when(eventMapper.map(data)).thenReturn(event);
        when(repository.save(any(Event.class))).thenReturn(event);
        Event created = eventService.createEvent(data);
        assertTrue(created.getSlug().matches("cafe-rock-roll-[a-z0-9]{5}"));
    }

    @Test
    void shouldCreateEventSuccessfullyWhenEventIsNotRemoteAndAddressIsFull() {
        stubAdminCreation();
        AddressRequestDTO addressDTO = new AddressRequestDTO(
                "Sao Paulo",
                "SP", null, null);
        EventRequestDTO data = new EventRequestDTO(
                "Workshop Java",
                "Description",
                OffsetDateTime.now().plusDays(5),
                false,
                "http://event.com",
                addressDTO,
                EventCategory.PARTY, TEST_ORG_ID);
        Address address = new Address();
        address.setCity("Sao Paulo");
        address.setUf("SP");

        Event event = TestFixtures.event();
        event.setRemote(false);
        event.setAddress(address);

        when(eventMapper.map(data)).thenReturn(event);
        when(repository.save(any(Event.class))).thenReturn(event);
        Event result = eventService.createEvent(data);

        assertNotNull(result);
        assertFalse(result.getRemote());
        assertNotNull(result.getAddress());
        verify(eventMapper).map(data);
        verify(repository).save(any(Event.class));

    }

    @Test
    void shouldThrowExceptionWhenCreatingDuplicatedEvent() {
        stubOrganizerCreation();
        EventRequestDTO data = new EventRequestDTO(
                "Workshop Java",
                "Description",
                OffsetDateTime.now().plusDays(5),
                true,
                "http://event.com",
                null,
                EventCategory.PARTY, TEST_ORG_ID);
        when(repository.existsByTitleAndDate(data.title(), data.date())).thenReturn(true);

        assertThrows(BusinessException.class, () -> eventService.createEvent(data));
        verify(eventMapper, never()).map(any());
        verify(repository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenEventIsNotRemoteAndIsWithoutAddressInCreate() {
        stubOrganizerCreation();
        EventRequestDTO data = new EventRequestDTO(
                "Workshop Java",
                "Description",
                OffsetDateTime.now().plusDays(5),
                false,
                "http://event.com",
                null,
                EventCategory.PARTY,
                TEST_ORG_ID);
        assertThrows(BusinessException.class, () -> eventService.createEvent(data));
        verify(eventMapper, never()).map(any());
        verify(repository, never()).save(any());

    }

    @Test
    void shouldUpdateEventSuccessfullyWhenEventIsRemoteAndAddressIsNull() {
        stubAdminUser();
        UUID eventId = UUID.randomUUID();

        Address address = new Address();
        address.setCity("Sao Paulo");
        address.setUf("SP");

        Event event = TestFixtures.event();
        event.setDate(OffsetDateTime.now().plusDays(20));
        event.setRemote(true);
        event.setAddress(address);

        EventRequestDTO data = new EventRequestDTO(
                "Workshop Java",
                "Description",
                OffsetDateTime.now().plusDays(5),
                true,
                "http://event.com",
                null,
                EventCategory.PARTY, TEST_ORG_ID);

        when(repository.findById(eventId)).thenReturn(Optional.of(event));
        when(repository.save(event)).thenReturn(event);

        Event result = eventService.updateEvent(eventId, data);

        assertNotNull(result);
        assertNull(result.getAddress());
        verify(eventMapper).updateEventFromDTO(data, event);
        verify(repository).save(any(Event.class));

    }

    @Test
    void shouldUpdateEventSuccessfullyWhenEventIsNotRemoteAndAlreadyHasAddress() {
        stubAdminUser();
        UUID eventId = UUID.randomUUID();

        Address address = new Address();
        address.setCity("Rio de Janeiro");
        address.setUf("RJ");

        Event event = TestFixtures.event();
        event.setDate(OffsetDateTime.now().plusDays(20));
        event.setRemote(false);
        event.setAddress(address);

        AddressRequestDTO addressDTO = new AddressRequestDTO(
                "Sao Paulo",
                "SP", null, null);

        EventRequestDTO data = new EventRequestDTO(
                "Workshop Java",
                "Description",
                OffsetDateTime.now().plusDays(5),
                false,
                "http://event.com",
                addressDTO,
                EventCategory.PARTY, TEST_ORG_ID);

        when(repository.findById(eventId)).thenReturn(Optional.of(event));
        when(repository.save(event)).thenReturn(event);

        Event result = eventService.updateEvent(eventId, data);

        assertNotNull(result);
        assertNotNull(result.getAddress());

        verify(repository).findById(eventId);
        verify(addressMapper).update(addressDTO, address);
        verify(eventMapper).updateEventFromDTO(data, event);
        verify(repository).save(event);
    }

    @Test
    void shouldUpdateEventSuccessfullyWhenEventIsNotRemoteAndHasNoPreviousAddress() {
        stubAdminUser();
        UUID eventId = UUID.randomUUID();

        Event event = TestFixtures.event();
        event.setDate(OffsetDateTime.now().plusDays(20));
        event.setRemote(true);
        event.setAddress(null);

        AddressRequestDTO addressDTO = new AddressRequestDTO(
                "Sao Paulo",
                "SP", null, null);

        EventRequestDTO data = new EventRequestDTO(
                "Workshop Java",
                "Description",
                OffsetDateTime.now().plusDays(5),
                false,
                "http://event.com",
                addressDTO,
                EventCategory.PARTY, TEST_ORG_ID);

        Address mappedAddress = new Address();
        mappedAddress.setCity("Sao Paulo");
        mappedAddress.setUf("SP");

        when(repository.findById(eventId)).thenReturn(Optional.of(event));
        when(addressMapper.map(addressDTO)).thenReturn(mappedAddress);
        when(repository.save(event)).thenReturn(event);

        Event result = eventService.updateEvent(eventId, data);

        assertNotNull(result);
        assertNotNull(result.getAddress());
        assertSame(mappedAddress, result.getAddress());

        verify(addressMapper).map(addressDTO);
        verify(eventMapper).updateEventFromDTO(data, event);
        verify(repository).save(event);
    }

    @Test
    void shouldThrowExceptionWhenUpdatingFinishedEvent() {
        stubAdminUser();
        Event finishedEvent = TestFixtures.event(
                OrganizationStatus.APPROVED,
                OffsetDateTime.now().minusDays(1),
                PublicationStatus.PUBLISHED);
        finishedEvent.setDate(OffsetDateTime.now().minusDays(1));

        UUID eventId = UUID.randomUUID();
        when(repository.findById(eventId)).thenReturn(Optional.of(finishedEvent));

        EventRequestDTO data = new EventRequestDTO(
                "Updated title",
                "Updated description",
                OffsetDateTime.now().plusDays(5),
                true,
                "http://event.com",
                null,
                EventCategory.PARTY, TEST_ORG_ID);

        assertThrows(EventFinishedException.class, () -> eventService.updateEvent(eventId, data));
        verify(eventMapper, never()).updateEventFromDTO(data, finishedEvent);
        verify(repository, never()).save(any());

    }

    @Test
    void shouldThrowExceptionWhenEventIsNotRemoteAndIsWithoutAddressInUpdating() {
        stubAdminUser();
        Event event = TestFixtures.event();
        event.setDate(OffsetDateTime.now().plusDays(20));
        UUID eventId = UUID.randomUUID();

        when(repository.findById(eventId)).thenReturn(Optional.of(event));

        EventRequestDTO data = new EventRequestDTO(
                "Updated title",
                "Updated description",
                OffsetDateTime.now().plusDays(5),
                false,
                "http://event.com",
                null,
                EventCategory.PARTY, TEST_ORG_ID);
        assertThrows(BusinessException.class, () -> eventService.updateEvent(eventId, data));
        verify(eventMapper, never()).updateEventFromDTO(data, event);
        verify(repository, never()).save(any());
    }

    @Test
    void shouldDeleteSuccessfullyWhenEventWasNotFinished() {
        stubAdminUser();
        Event event = TestFixtures.event();
        event.setDate(OffsetDateTime.now().plusDays(1));
        UUID eventId = UUID.randomUUID();

        when(repository.findById(eventId)).thenReturn(Optional.of(event));
        eventService.deleteEvent(eventId);

        verify(repository).delete(event);
    }


    @Test
    void shouldThrowExceptionWhenDeleteFinishedEvent() {
        stubAdminUser();
        Event event = TestFixtures.event(
                OrganizationStatus.APPROVED,
                OffsetDateTime.now().minusDays(1),
                PublicationStatus.PUBLISHED);
        UUID eventId = UUID.randomUUID();

        when(repository.findById(eventId)).thenReturn(Optional.of(event));

        assertThrows(EventFinishedException.class, () -> eventService.deleteEvent(eventId));
        verify(repository, never()).delete(any(Event.class));
    }

    @Test
    void pendingAndRejectedOrganizationsCannotCreateOrUpdateEvents() {
        stubAdminUser();
        EventRequestDTO request = new EventRequestDTO(
                "Restricted event",
                "Description",
                OffsetDateTime.now().plusDays(5),
                true,
                "https://example.com",
                null,
                EventCategory.PARTY,
                TEST_ORG_ID);

        for (OrganizationStatus status : List.of(
                OrganizationStatus.PENDING, OrganizationStatus.REJECTED)) {
            Organization organization = TestFixtures.organization(status);
            Event mappedEvent = TestFixtures.event();
            when(eventMapper.map(request)).thenReturn(mappedEvent);
            when(organizationRepository.findById(TEST_ORG_ID)).thenReturn(Optional.of(organization));
            assertEquals("ORGANIZATION_NOT_APPROVED", assertThrows(
                    BusinessException.class,
                    () -> eventService.createEvent(request)).getCode());

            Event event = TestFixtures.event(organization);
            UUID eventId = UUID.randomUUID();
            when(repository.findById(eventId)).thenReturn(Optional.of(event));
            assertEquals("ORGANIZATION_NOT_APPROVED", assertThrows(
                    BusinessException.class,
                    () -> eventService.updateEvent(eventId, request)).getCode());
        }

        verify(repository, never()).save(any(Event.class));
        verify(eventMapper, never()).updateEventFromDTO(any(), any());
    }

    @Test
    void shouldThrowWhenUpdatingEventThatDoesNotExist() {
        UUID eventId = UUID.randomUUID();
        EventRequestDTO data = new EventRequestDTO("Title", "Description", OffsetDateTime.now().plusDays(1), true, "http://event.com", null, EventCategory.PARTY, TEST_ORG_ID);

        assertThrows(BusinessException.class, () -> eventService.updateEvent(eventId, data));
        verify(eventMapper, never()).updateEventFromDTO(any(), any());
        verify(repository, never()).save(any());
    }

    @Test
    void shouldThrowWhenDeletingEventThatDoesNotExist() {
        UUID eventId = UUID.randomUUID();

        assertThrows(BusinessException.class, () -> eventService.deleteEvent(eventId));
        verify(repository, never()).delete(any(Event.class));
    }


}
