package com.manager.events_api.domain.organization;

import com.manager.events_api.domain.event.Event;
import com.manager.events_api.domain.event.EventCategory;
import com.manager.events_api.domain.event.EventRepository;
import com.manager.events_api.domain.event.EventStatus;
import com.manager.events_api.domain.event.PageResponse;
import com.manager.events_api.domain.event.PublicationStatus;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRepository;
import com.manager.events_api.infra.email.EmailSender;
import com.manager.events_api.infra.exceptions.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/organizations")
@Transactional
public class OrganizationAdminController {
    private final OrganizationRepository organizations;
    private final OrganizationInvitationRepository invitations;
    private final InvitationService invitationService;
    private final UserRepository users;
    private final EventRepository events;
    private final EmailSender emailSender;
    private final Clock clock;

    public OrganizationAdminController(
            OrganizationRepository organizations,
            OrganizationInvitationRepository invitations,
            InvitationService invitationService,
            UserRepository users,
            EventRepository events,
            EmailSender emailSender,
            Clock clock) {
        this.organizations = organizations;
        this.invitations = invitations;
        this.invitationService = invitationService;
        this.users = users;
        this.events = events;
        this.emailSender = emailSender;
        this.clock = clock;
    }

    @GetMapping
    public PageResponse<OrganizationSummaryDTO> list(
            @RequestParam(required = false) OrganizationStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50));
        Page<Organization> organizationPage = organizations.search(
                status, q == null ? null : q.trim(), pageable);

        List<UUID> ids = organizationPage.getContent().stream()
                .map(Organization::getId)
                .toList();
        Map<UUID, OrganizationRepository.OrganizationCounts> counts = new HashMap<>();
        if (!ids.isEmpty()) {
            organizations.counts(ids, OffsetDateTime.now(clock))
                    .forEach(count -> counts.put(count.getId(), count));
        }

        Page<OrganizationSummaryDTO> dtoPage = organizationPage.map(
                organization -> summary(organization, counts));
        return new PageResponse<OrganizationSummaryDTO>(
                dtoPage.getContent(),
                dtoPage.getNumber(),
                dtoPage.getSize(),
                dtoPage.getTotalElements(),
                dtoPage.getTotalPages(),
                dtoPage.isLast());
    }

    @GetMapping("/{id}")
    public OrganizationDetailDTO detail(@PathVariable UUID id) {
        Organization organization = find(id);
        Map<UUID, OrganizationRepository.OrganizationCounts> counts = new HashMap<>();
        organizations.counts(List.of(id), OffsetDateTime.now(clock))
                .forEach(count -> counts.put(count.getId(), count));
        OrganizationSummaryDTO summary = summary(organization, counts);

        List<OrganizerDTO> organizers = users.findByOrganizationIdAndRole(id, Role.ORGANIZER)
                .stream()
                .map(user -> new OrganizerDTO(user.getId(), user.getName(), user.getEmail()))
                .toList();
        InvitationDTO invitation = invitations.findFirstByOrganizationIdOrderByCreatedAtDesc(id)
                .map(this::invitationDTO)
                .orElse(null);

        return new OrganizationDetailDTO(
                summary.id(),
                summary.name(),
                summary.status(),
                summary.contactName(),
                summary.contactEmail(),
                summary.createdAt(),
                summary.reviewedAt(),
                summary.eventsCount(),
                summary.upcomingEventsCount(),
                summary.organizersCount(),
                organization.getRejectionReason(),
                organizers,
                invitation);
    }

    @PostMapping("/{id}/approve")
    public OrganizationSummaryDTO approve(@PathVariable UUID id) {
        Organization organization = find(id);
        requirePending(organization);
        if (organization.getContactEmail() == null
                || users.existsByEmailIgnoreCase(organization.getContactEmail())) {
            throw error("Email already exists", HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS");
        }

        organization.setStatus(OrganizationStatus.APPROVED);
        organization.setReviewedAt(OffsetDateTime.now(clock));
        organizations.save(organization);
        invitationService.create(
                organization, organization.getContactName(), organization.getContactEmail());
        logAction("approve", id);
        return currentSummary(organization);
    }

    @PostMapping("/{id}/reject")
    public OrganizationSummaryDTO reject(
            @PathVariable UUID id,
            @RequestBody(required = false) @Valid RejectRequest request) {
        Organization organization = find(id);
        requirePending(organization);
        String reason = request == null ? null : request.reason();
        organization.setStatus(OrganizationStatus.REJECTED);
        organization.setRejectionReason(reason);
        organization.setReviewedAt(OffsetDateTime.now(clock));
        organizations.save(organization);

        if (organization.getContactEmail() != null) {
            String body = "Sua solicitação foi rejeitada."
                    + (reason == null ? "" : " Motivo: " + reason);
            emailSender.send(
                    organization.getContactEmail(), "Sobre sua solicitação no TicketHub", body);
        }
        logAction("reject", id);
        return currentSummary(organization);
    }

    @PostMapping("/{id}/invitations/resend")
    public ResponseEntity<Void> resend(@PathVariable UUID id) {
        Organization organization = find(id);
        OrganizationInvitation latest = invitations
                .findFirstByOrganizationIdOrderByCreatedAtDesc(id)
                .orElse(null);
        if (organization.getStatus() != OrganizationStatus.APPROVED
                || (latest != null && latest.getAcceptedAt() != null)) {
            throw invalidState();
        }

        invitations.findByOrganizationIdAndAcceptedAtIsNull(id)
                .forEach(invitations::delete);
        invitationService.create(
                organization, organization.getContactName(), organization.getContactEmail());
        logAction("resend", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/events")
    public PageResponse<AdminEventDTO> events(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        find(id);
        Page<Event> eventPage = events.findAll(
                (root, query, criteriaBuilder) -> criteriaBuilder.equal(
                        root.get("organization").get("id"), id),
                PageRequest.of(page, Math.min(size, 50),
                        Sort.by(Sort.Direction.DESC, "date")));
        Page<AdminEventDTO> dtoPage = eventPage.map(event -> new AdminEventDTO(
                event.getId(),
                event.getSlug(),
                event.getTitle(),
                event.getCategory(),
                event.getRemote(),
                event.getAddress() == null ? null : event.getAddress().getCity(),
                event.getDate(),
                event.getStatus(clock),
                event.getPublicationStatus()));
        return new PageResponse<AdminEventDTO>(
                dtoPage.getContent(),
                dtoPage.getNumber(),
                dtoPage.getSize(),
                dtoPage.getTotalElements(),
                dtoPage.getTotalPages(),
                dtoPage.isLast());
    }

    private OrganizationSummaryDTO currentSummary(Organization organization) {
        Map<UUID, OrganizationRepository.OrganizationCounts> counts = new HashMap<>();
        organizations.counts(List.of(organization.getId()), OffsetDateTime.now(clock))
                .forEach(count -> counts.put(count.getId(), count));
        return summary(organization, counts);
    }

    private OrganizationSummaryDTO summary(
            Organization organization,
            Map<UUID, OrganizationRepository.OrganizationCounts> counts) {
        OrganizationRepository.OrganizationCounts count = counts.get(organization.getId());
        return new OrganizationSummaryDTO(
                organization.getId(),
                organization.getName(),
                organization.getStatus(),
                organization.getContactName(),
                organization.getContactEmail(),
                organization.getCreatedAt(),
                organization.getReviewedAt(),
                count == null ? 0 : count.getEventsCount(),
                count == null ? 0 : count.getUpcomingEventsCount(),
                count == null ? 0 : count.getOrganizersCount());
    }

    private InvitationDTO invitationDTO(OrganizationInvitation invitation) {
        String status;
        if (invitation.getAcceptedAt() != null) {
            status = "ACCEPTED";
        } else if (invitation.getExpiresAt().isAfter(OffsetDateTime.now(clock))) {
            status = "PENDING";
        } else {
            status = "EXPIRED";
        }
        return new InvitationDTO(invitation.getEmail(), invitation.getExpiresAt(), status);
    }

    private Organization find(UUID id) {
        return organizations.findById(id).orElseThrow(() -> error(
                "Organization not found", HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND"));
    }

    private void requirePending(Organization organization) {
        if (organization.getStatus() != OrganizationStatus.PENDING) {
            throw invalidState();
        }
    }

    private BusinessException invalidState() {
        return error("Invalid organization state", HttpStatus.CONFLICT, "ORGANIZATION_INVALID_STATE");
    }

    private BusinessException error(String message, HttpStatus status, String code) {
        return new BusinessException(message, status, code);
    }

    private void logAction(String action, UUID organizationId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        UUID adminId = users.findByEmail(email).map(User::getId).orElse(null);
        System.getLogger(getClass().getName()).log(
                System.Logger.Level.INFO,
                "organization action={0} adminId={1} organizationId={2}",
                action,
                adminId,
                organizationId);
    }

    public record OrganizationSummaryDTO(
            UUID id,
            String name,
            OrganizationStatus status,
            String contactName,
            String contactEmail,
            OffsetDateTime createdAt,
            OffsetDateTime reviewedAt,
            long eventsCount,
            long upcomingEventsCount,
            long organizersCount) { }

    public record OrganizerDTO(UUID id, String name, String email) { }

    public record InvitationDTO(String email, OffsetDateTime expiresAt, String status) { }

    public record OrganizationDetailDTO(
            UUID id,
            String name,
            OrganizationStatus status,
            String contactName,
            String contactEmail,
            OffsetDateTime createdAt,
            OffsetDateTime reviewedAt,
            long eventsCount,
            long upcomingEventsCount,
            long organizersCount,
            String rejectionReason,
            List<OrganizerDTO> organizers,
            InvitationDTO invitation) { }

    public record RejectRequest(@Size(max = 500) String reason) { }

    public record AdminEventDTO(
            UUID id,
            String slug,
            String title,
            EventCategory category,
            Boolean remote,
            String city,
            OffsetDateTime startsAt,
            EventStatus status,
            PublicationStatus publicationStatus) { }
}
