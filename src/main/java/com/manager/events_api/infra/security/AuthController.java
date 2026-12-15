package com.manager.events_api.infra.security;

import com.manager.events_api.domain.organization.InvitationService;
import com.manager.events_api.domain.user.ForgotPasswordRequestDTO;
import com.manager.events_api.domain.user.PasswordResetService;
import com.manager.events_api.domain.user.ResetPasswordRequestDTO;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRequestDTO;
import com.manager.events_api.domain.user.UserService;
import com.manager.events_api.infra.exceptions.BusinessException;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@SecurityRequirement(name = "bearerAuth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final PasswordResetService passwordResetService;
    private final UserService userService;
    private final InvitationService invitationService;

    public AuthController(
            AuthenticationManager authenticationManager,
            TokenService tokenService,
            PasswordResetService passwordResetService,
            UserService userService,
            InvitationService invitationService) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.passwordResetService = passwordResetService;
        this.userService = userService;
        this.invitationService = invitationService;
    }

    @PostMapping("/forgot-password")
    @SecurityRequirements
    public ResponseEntity<String> forgotPassword(
            @RequestBody @Valid ForgotPasswordRequestDTO request) {
        passwordResetService.forgotPassword(request);
        return ResponseEntity.accepted().body(
                "If an account exists for this email, password reset instructions have been sent.");
    }

    @PostMapping("/reset-password")
    @SecurityRequirements
    public ResponseEntity<Void> resetPassword(
            @RequestBody @Valid ResetPasswordRequestDTO request) {
        passwordResetService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    @SecurityRequirements
    public AuthResponse login(@RequestBody LoginRequest request) {
        String email = UserService.normalizeEmail(request.email());
        try {
            var authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
            return response((User) authentication.getPrincipal());
        } catch (AuthenticationException exception) {
            throw new BusinessException(
                    "Invalid email or password", HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
        }
    }

    @PostMapping("/register")
    @SecurityRequirements
    public ResponseEntity<AuthResponse> register(
            @RequestBody @Valid RegistrationRequest request) {
        User user = userService.createUser(new UserRequestDTO(
                request.name(), request.email(), request.password()));
        return ResponseEntity.status(HttpStatus.CREATED).body(response(user));
    }

    @GetMapping("/me")
    public UserInfo me(@AuthenticationPrincipal User user) {
        return userInfo(user);
    }

    @PostMapping("/invitations/preview")
    @SecurityRequirements
    public InvitationService.Preview preview(@RequestBody @Valid TokenRequest request) {
        return invitationService.preview(request.token());
    }

    @PostMapping("/accept-invite")
    @SecurityRequirements
    public AuthResponse acceptInvite(@RequestBody @Valid AcceptInviteRequest request) {
        InvitationService.AuthResult result = invitationService.accept(
                request.token(), request.password());
        return new AuthResponse(result.token(), result.expiresAt(), userInfo(result.user()));
    }

    private AuthResponse response(User user) {
        TokenService.IssuedToken issuedToken = tokenService.issueToken(user);
        OffsetDateTime expiresAt = OffsetDateTime.ofInstant(
                issuedToken.expiresAt(), ZoneOffset.UTC);
        return new AuthResponse(issuedToken.token(), expiresAt, userInfo(user));
    }

    private UserInfo userInfo(User user) {
        UUID organizationId = user.getOrganization() == null
                ? null
                : user.getOrganization().getId();
        String organizationName = user.getOrganization() == null
                ? null
                : user.getOrganization().getName();
        return new UserInfo(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                organizationId,
                organizationName);
    }

    public record LoginRequest(String email, String password) { }

    public record TokenRequest(@NotBlank String token) { }

    public record AcceptInviteRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 72) String password) { }

    public record RegistrationRequest(
            @NotBlank(message = "Name is required")
            @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
            String name,
            @NotBlank(message = "Email is required")
            @jakarta.validation.constraints.Email(message = "Email must be valid")
            @Size(max = 254, message = "Email must be at most 254 characters")
            String email,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
            String password) {
        public RegistrationRequest {
            if (name != null) {
                name = name.trim();
            }
            if (email != null) {
                email = email.trim().toLowerCase(java.util.Locale.ROOT);
            }
        }
    }

    public record UserInfo(
            UUID id,
            String name,
            String email,
            Role role,
            UUID organizationId,
            String organizationName) { }

    public record AuthResponse(String token, OffsetDateTime expiresAt, UserInfo user) { }
}
