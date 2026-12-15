package com.manager.events_api.domain.organization;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/organizations/requests")
public class PublicOrganizationController {
    private final OrganizationRepository organizations;

    public PublicOrganizationController(OrganizationRepository organizations) {
        this.organizations = organizations;
    }

    @PostMapping
    public ResponseEntity<Void> register(@RequestBody @Valid Request request) {
        String email = request.contactEmail().trim().toLowerCase(Locale.ROOT);
        boolean duplicate = organizations.existsByStatusAndContactEmail(
                OrganizationStatus.PENDING, email);
        if (!duplicate) {
            Organization organization = new Organization(
                    request.companyName().trim(), OrganizationStatus.PENDING);
            organization.setContactName(request.contactName().trim());
            organization.setContactEmail(email);
            organizations.save(organization);
        }
        return ResponseEntity.accepted().build();
    }

    public record Request(
            @NotBlank @Size(min = 2, max = 120) String companyName,
            @NotBlank @Size(min = 2, max = 100) String contactName,
            @NotBlank @Email @Size(max = 254) String contactEmail) {
        public Request {
            if (companyName != null) {
                companyName = companyName.trim();
            }
            if (contactName != null) {
                contactName = contactName.trim();
            }
            if (contactEmail != null) {
                contactEmail = contactEmail.trim().toLowerCase(Locale.ROOT);
            }
        }
    }
}
