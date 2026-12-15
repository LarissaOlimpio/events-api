package com.manager.events_api.infra.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.manager.events_api.domain.event.EventMapper;
import com.manager.events_api.domain.event.EventController;
import com.manager.events_api.domain.coupon.CheckoutCouponController;
import com.manager.events_api.domain.coupon.CouponService;
import com.manager.events_api.domain.coupon.CouponValidationResponseDTO;
import com.manager.events_api.domain.event.EventService;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.PasswordResetService;
import com.manager.events_api.domain.user.UserService;
import com.manager.events_api.infra.exceptions.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.data.domain.Page.empty;

@WebMvcTest(controllers = {AuthController.class, EventController.class, CheckoutCouponController.class})
@Import({SecurityConfig.class, TokenService.class})
@TestPropertySource(properties = "api.security.token.expiration-hours=2")
class JwtAuthenticationIntegrationTest {

    private static final String SECRET = "test-secret-with-more-than-32-characters-0123456789";

    @DynamicPropertySource
    static void tokenProperties(DynamicPropertyRegistry registry) {
        registry.add("api.security.token.secret", () -> SECRET);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenService tokenService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private PasswordResetService passwordResetService;
    @MockitoBean
    private com.manager.events_api.domain.organization.InvitationService invitationService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private EventMapper eventMapper;

    @MockitoBean
    private CouponService couponService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setName("Test User");
        user.setEmail("test@example.com");
        user.setPassword(passwordEncoder.encode("correct-password"));
        user.setRole(Role.CUSTOMER);

        when(userDetailsService.loadUserByUsername(user.getEmail())).thenReturn(user);
        when(eventService.getUpComingEvents(anyInt(), anyInt(), nullable(String.class), nullable(String.class),
                nullable(String.class), nullable(java.time.OffsetDateTime.class), nullable(java.time.OffsetDateTime.class)))
                .thenReturn(empty());
    }

    @Test
    void validLoginReturnsToken() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\",\"password\":\"correct-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("test@example.com"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"));
    }

    @Test
    void wrongPasswordReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void protectedRouteWithoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/event"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void validTokenAllowsProtectedRoute() throws Exception {
        user.setRole(Role.ORGANIZER);
        String token = loginAndGetToken();

        mockMvc.perform(get("/api/event").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void expiredTokenReturnsUnauthorized() throws Exception {
        String token = JWT.create()
                .withSubject(user.getEmail())
                .withExpiresAt(Instant.now().minusSeconds(1))
                .sign(Algorithm.HMAC256(SECRET));

        mockMvc.perform(get("/api/event").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void validTokenReturnsCurrentUser() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + loginAndGetToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("test@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void registrationCreatesCustomerAndReturnsLoginBody() throws Exception {
        when(userService.createUser(any())).thenReturn(user);
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" Test User \",\"email\":\" TEST@EXAMPLE.COM \",\"password\":\"correct-password\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"));
        var requestCaptor = org.mockito.ArgumentCaptor.forClass(com.manager.events_api.domain.user.UserRequestDTO.class);
        verify(userService).createUser(requestCaptor.capture());
        org.junit.jupiter.api.Assertions.assertEquals("Test User", requestCaptor.getValue().name());
        org.junit.jupiter.api.Assertions.assertEquals("test@example.com", requestCaptor.getValue().email());
    }

    @Test
    void registrationValidationUsesProblemDetails() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"x\",\"email\":\"bad\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.name").exists()).andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void duplicateRegistrationReturnsConflictCode() throws Exception {
        when(userService.createUser(any())).thenThrow(new BusinessException("An account with this email already exists", HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS"));
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test User\",\"email\":\"test@example.com\",\"password\":\"correct-password\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void malformedRegistrationBodyReturnsProblemDetails() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void loginNormalizesEmail() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" TEST@EXAMPLE.COM \",\"password\":\"correct-password\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.email").value("test@example.com"));
    }

    @Test
    void forgotPasswordResponseDoesNotRevealAccountExistence() throws Exception {
        String known = mockMvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\"}"))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String unknown = mockMvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"missing@example.com\"}"))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertEquals(known, unknown);
    }

    @Test
    void missingMeTokenReturnsProblemDetails() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void expiredMeTokenReturnsUnauthorizedProblemDetails() throws Exception {
        String token = JWT.create().withSubject(user.getEmail()).withExpiresAt(Instant.now().minusSeconds(1)).sign(Algorithm.HMAC256(SECRET));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void unexpectedFailureReturnsSanitizedInternalError() throws Exception {
        user.setRole(Role.ORGANIZER);
        when(eventService.getUpComingEvents(anyInt(), anyInt(), nullable(String.class), nullable(String.class),
                nullable(String.class), nullable(java.time.OffsetDateTime.class), nullable(java.time.OffsetDateTime.class)))
                .thenThrow(new IllegalStateException("private internal detail"));
        mockMvc.perform(get("/api/event").header("Authorization", "Bearer " + loginAndGetToken()))
                .andExpect(status().isInternalServerError()).andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("Internal server error"));
    }

    @Test
    void tamperedTokenReturnsUnauthorized() throws Exception {
        String[] parts = loginAndGetToken().split("\\.");
        parts[2] = (parts[2].charAt(0) == 'A' ? "B" : "A") + parts[2].substring(1);
        String tamperedToken = String.join(".", parts);

        mockMvc.perform(get("/api/event").header("Authorization", "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized());
    }

    private String loginAndGetToken() throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\",\"password\":\"correct-password\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(response, "$.token");
    }

    @Test
    void manuallySignedValidTokenIsAccepted() throws Exception {
        user.setRole(Role.ORGANIZER);
        String token = JWT.create()
                .withSubject(user.getEmail())
                .withExpiresAt(Instant.now().plusSeconds(3600))
                .sign(Algorithm.HMAC256(SECRET));

        assertEquals(user.getEmail(), tokenService.validateToken(token));

        mockMvc.perform(get("/api/event").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void checkoutCouponValidationRequiresAuthenticationAndReturnsResponse() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(couponService.validateForCheckout(eventId, "SAVE10"))
                .thenReturn(new CouponValidationResponseDTO("Save10", 10, Instant.parse("2030-01-01T00:00:00Z")));
        mockMvc.perform(post("/api/checkout/coupons/validate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":\"" + eventId + "\",\"code\":\" SAVE10 \"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(post("/api/checkout/coupons/validate").header("Authorization", "Bearer " + loginAndGetToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":\"" + eventId + "\",\"code\":\"SAVE10\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("Save10"))
                .andExpect(jsonPath("$.percentOff").value(10))
                .andExpect(jsonPath("$.validUntil").value("2030-01-01T00:00:00Z"));
        verify(couponService).validateForCheckout(eventId, "SAVE10");
    }

    @Test
    void checkoutCouponValidationUsesGenericInvalidResponseAndValidatesBody() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(couponService.validateForCheckout(eq(eventId), anyString()))
                .thenThrow(new BusinessException("Coupon is invalid or expired", HttpStatus.UNPROCESSABLE_ENTITY, "COUPON_INVALID"));
        String token = loginAndGetToken();
        mockMvc.perform(post("/api/checkout/coupons/validate").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"eventId\":\"" + eventId + "\",\"code\":\"BAD\"}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("COUPON_INVALID"))
                .andExpect(jsonPath("$.detail").value("Coupon is invalid or expired"));
        mockMvc.perform(post("/api/checkout/coupons/validate").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
