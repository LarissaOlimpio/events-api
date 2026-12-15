package com.manager.events_api.domain.event;

import com.manager.events_api.domain.address.AddressMapper;
import com.manager.events_api.infra.exceptions.BusinessException;
import com.manager.events_api.infra.exceptions.EventFinishedException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.Clock;
import java.util.UUID;
import java.text.Normalizer;
import java.util.Locale;
import java.security.SecureRandom;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationRepository;

@Service
public class EventService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SLUG_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789";

    private final EventRepository repository;
    private final EventMapper eventMapper;
    private final AddressMapper addressMapper;
    private final UserRepository userRepository;
    private final Clock clock;
    private final OrganizationRepository organizationRepository;

    public EventService(EventRepository repository, EventMapper eventMapper, AddressMapper addressMapper, UserRepository userRepository, Clock clock, OrganizationRepository organizationRepository) {
        this.repository = repository;
        this.eventMapper = eventMapper;
        this.addressMapper = addressMapper;
        this.userRepository = userRepository;
        this.clock = clock;
        this.organizationRepository = organizationRepository;
    }

    public Event createEvent(EventRequestDTO data) {
        return createEvent(data, currentUser(), false);
    }

    public Event createEvent(EventRequestDTO data, User owner) {
        return createEvent(data, owner, false);
    }

    public Event createFinishedEvent(EventRequestDTO data, User owner) {
        return createEvent(data, owner, true);
    }

    private Event createEvent(EventRequestDTO data, User owner, boolean allowPastDate) {
        if (!allowPastDate && !data.date().isAfter(OffsetDateTime.now(clock))) {
            throw new BusinessException("Event date must be in the future");
        }
        ensureEventDoesNotAlreadyExist(data);
        if (!data.remote() && data.address() == null) {
            throw new BusinessException("Address is required");
        }
        Event newEvent = eventMapper.map(data);
        newEvent.setSlug(uniqueSlug(data.title()));
        if (owner.getRole() == Role.CUSTOMER) throw new AccessDeniedException("Forbidden");
        Organization organization = owner.getOrganization();
        if (owner.getRole() == Role.ADMIN) {
            if (data.organizationId() == null) throw new BusinessException("organizationId is required");
            organization = organizationRepository.findById(data.organizationId())
                    .orElseThrow(() -> new BusinessException("Organization not found", org.springframework.http.HttpStatus.BAD_REQUEST, "ORGANIZATION_NOT_FOUND"));
        } else if (organization == null) {
            throw new BusinessException("Organizer has no organization", org.springframework.http.HttpStatus.FORBIDDEN, "ORGANIZATION_REQUIRED");
        }
        ensureOrganizationApproved(organization);
        newEvent.setOwner(owner);
        newEvent.setOrganization(organization);

        if (newEvent.getRemote()) {
            newEvent.setAddress(null);
        }
        return repository.save(newEvent);
    }

    public Page<EventResponseDTO> getUpComingEvents(int page, int size, String title, String city, String uf, OffsetDateTime startDate, OffsetDateTime endDate) {
        Pageable pageable = PageRequest.of(page, size);
        User user = currentUser();
        if (user.getRole() == Role.ORGANIZER && user.getOrganization() == null)
            throw new BusinessException("Organizer has no organization", org.springframework.http.HttpStatus.FORBIDDEN, "ORGANIZATION_REQUIRED");
        Specification<Event> spec = EventSpecifications.getEventsWithFilters(title, city, uf, startDate, endDate, clock,
                user.getRole() == Role.ORGANIZER ? user.getOrganization().getId() : null);
        return repository.findAll(spec, pageable).map(eventMapper::toResponseDTO);
    }

    public EventDetailsDTO getEventDetails(UUID eventId) {
        Event event = this.repository.findById(eventId)
                .orElseThrow(() -> new BusinessException("Event not found with the provided ID", org.springframework.http.HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND"));
        User user = currentUser();
        if (user.getRole() == Role.ORGANIZER) authorizeOwnerOrAdmin(event);
        EventDetailsDTO details = eventMapper.toDetailsDTO(event);
        return user.getRole() == Role.ADMIN || user.getRole() == Role.ORGANIZER
                ? details
                : new EventDetailsDTO(details.id(), details.title(), details.description(), details.eventUrl(), details.remote(), details.date(), details.address(), java.util.List.of(), details.price(), details.organizationId(), details.organizationName());

    }

    private String uniqueSlug(String title) {
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        String base = normalized.replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (!repository.existsBySlug(base)) return base;
        String candidate;
        do {
            StringBuilder suffix = new StringBuilder();
            for (int i = 0; i < 5; i++) suffix.append(SLUG_CHARS.charAt(RANDOM.nextInt(SLUG_CHARS.length())));
            candidate = base + "-" + suffix;
        } while (repository.existsBySlug(candidate));
        return candidate;
    }

    public void deleteEvent(UUID eventId) {
        Event event = repository.findById(eventId)
                .orElseThrow(() -> new BusinessException("Event not found.", org.springframework.http.HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND"));
        authorizeOwnerOrAdmin(event);
        ensureOrganizationApproved(event.getOrganization());
        ensureEventIsEditable(event);
        this.repository.delete(event);
    }

    @Transactional
    public Event updateEvent(UUID eventId, EventRequestDTO data) {
        Event event = repository.findById(eventId)
                .orElseThrow(() -> new BusinessException("Event not found.", org.springframework.http.HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND"));
        authorizeOwnerOrAdmin(event);
        ensureOrganizationApproved(event.getOrganization());
        ensureEventIsEditable(event);
        handleAddressUpdate(event, data);
        eventMapper.updateEventFromDTO(data, event);

        return repository.save(event);
    }

    private void handleAddressUpdate(Event event, EventRequestDTO data) {
        if (Boolean.TRUE.equals(data.remote())) {
            event.setAddress(null);
            return;
        }
        if (data.address() == null) {
            throw new BusinessException("Address is required");
        }
        if (event.getAddress() == null) {
            event.setAddress(addressMapper.map(data.address()));
        } else {
            addressMapper.update(data.address(), event.getAddress());
        }

    }

    private void ensureEventIsEditable(Event event) {
        if (event.getStatus(clock) == EventStatus.FINISHED) {
            throw new EventFinishedException("Finished events cannot be edited or deleted");
        }
    }

    private void ensureOrganizationApproved(Organization organization) {
        if (organization.getStatus() != com.manager.events_api.domain.organization.OrganizationStatus.APPROVED)
            throw new BusinessException("Organization is not approved", org.springframework.http.HttpStatus.CONFLICT, "ORGANIZATION_NOT_APPROVED");
    }

    private void ensureEventDoesNotAlreadyExist(EventRequestDTO data) {
        boolean exists = repository.existsByTitleAndDate(data.title(), data.date());
        if (exists) {
            throw new BusinessException("An event with this title and date already exists");
        }
    }

    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email).orElseThrow(() -> new AccessDeniedException("Forbidden"));
    }

    private void authorizeOwnerOrAdmin(Event event) {
        User user = currentUser();
        if (user.getRole() != Role.ADMIN && (user.getOrganization() == null || event.getOrganization() == null || !event.getOrganization().getId().equals(user.getOrganization().getId())))
            throw new AccessDeniedException("Forbidden");
    }
}
