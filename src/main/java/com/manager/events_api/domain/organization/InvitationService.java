package com.manager.events_api.domain.organization;

import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRepository;
import com.manager.events_api.domain.user.UserService;
import com.manager.events_api.infra.email.EmailSender;
import com.manager.events_api.infra.exceptions.BusinessException;
import com.manager.events_api.infra.security.TokenService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationService {
    private final OrganizationInvitationRepository invitations;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;
    private final TokenService tokenService;
    private final Clock clock;
    private final long expirationHours;
    private final String frontendUrl;
    private final SecureRandom secureRandom = new SecureRandom();

    public InvitationService(
            OrganizationInvitationRepository invitations,
            UserRepository users,
            PasswordEncoder passwordEncoder,
            EmailSender emailSender,
            TokenService tokenService,
            Clock clock,
            @Value("${app.invitation.expiration-hours:72}") long expirationHours,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.invitations = invitations;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.tokenService = tokenService;
        this.clock = clock;
        this.expirationHours = expirationHours;
        this.frontendUrl = frontendUrl;
    }

    @Transactional
    public OrganizationInvitation create(Organization organization, String name, String email) {
        String normalizedEmail = UserService.normalizeEmail(email);
        String rawToken = generateToken();
        OffsetDateTime now = OffsetDateTime.now(clock);
        OrganizationInvitation invitation = invitations.save(new OrganizationInvitation(
                organization,
                name,
                normalizedEmail,
                hashToken(rawToken),
                now.plusHours(expirationHours),
                now));
        String invitationUrl = frontendUrl + "/accept-invite?token=" + rawToken;
        emailSender.send(
                normalizedEmail,
                "Seu acesso ao TicketHub foi aprovado",
                invitationUrl);
        return invitation;
    }

    @Transactional(readOnly = true)
    public Preview preview(String rawToken) {
        OrganizationInvitation invitation = validInvitation(rawToken);
        return new Preview(
                invitation.getOrganization().getName(),
                invitation.getName(),
                invitation.getEmail());
    }

    @Transactional
    public AuthResult accept(String rawToken, String password) {
        OrganizationInvitation invitation = validInvitation(rawToken);
        if (users.existsByEmailIgnoreCase(invitation.getEmail())) {
            throw error("Email already exists", HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS");
        }

        User user = new User();
        user.setName(invitation.getName());
        user.setEmail(invitation.getEmail());
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(Role.ORGANIZER);
        user.setOrganization(invitation.getOrganization());
        user = users.save(user);
        invitation.setAcceptedAt(OffsetDateTime.now(clock));

        TokenService.IssuedToken issuedToken = tokenService.issueToken(user);
        OffsetDateTime expiresAt = OffsetDateTime.ofInstant(
                issuedToken.expiresAt(), ZoneOffset.UTC);
        return new AuthResult(issuedToken.token(), expiresAt, user);
    }

    private OrganizationInvitation validInvitation(String rawToken) {
        OrganizationInvitation invitation = invitations.findByTokenHash(hashToken(rawToken))
                .orElseThrow(this::invalidToken);
        if (invitation.getAcceptedAt() != null
                || !invitation.getExpiresAt().isAfter(OffsetDateTime.now(clock))) {
            throw invalidToken();
        }
        return invitation;
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private BusinessException invalidToken() {
        return error("Invalid invitation token", HttpStatus.BAD_REQUEST, "INVALID_TOKEN");
    }

    private BusinessException error(String message, HttpStatus status, String code) {
        return new BusinessException(message, status, code);
    }

    public record Preview(String organizationName, String inviteeName, String email) { }

    public record AuthResult(String token, OffsetDateTime expiresAt, User user) { }
}
