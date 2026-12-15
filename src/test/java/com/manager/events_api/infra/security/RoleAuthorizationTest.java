package com.manager.events_api.infra.security;

import com.manager.events_api.domain.coupon.CouponController;
import com.manager.events_api.domain.coupon.CouponMapper;
import com.manager.events_api.domain.coupon.CouponService;
import com.manager.events_api.domain.event.EventController;
import com.manager.events_api.domain.event.EventMapper;
import com.manager.events_api.domain.event.EventService;
import com.manager.events_api.domain.event.PublicEventController;
import com.manager.events_api.domain.event.PublicEventQueryService;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserController;
import com.manager.events_api.domain.user.UserMapper;
import com.manager.events_api.domain.user.UserService;
import com.manager.events_api.domain.user.PasswordResetService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

import java.util.UUID;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.anyInt;

@WebMvcTest(controllers = {AuthController.class, UserController.class,
        EventController.class, CouponController.class, PublicEventController.class})
@Import({SecurityConfig.class, TokenService.class})
class RoleAuthorizationTest {

    private static final String SECRET = "test-secret-with-more-than-32-characters-0123456789";
    private static final String ID = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("api.security.token.secret", () -> SECRET);
    }

    @Autowired
    MockMvc mockMvc;
    @Autowired
    PasswordEncoder passwordEncoder;

    @MockitoBean
    UserDetailsService userDetailsService;
    @MockitoBean
    UserService userService;
    @MockitoBean
    PasswordResetService passwordResetService;
    @MockitoBean
    com.manager.events_api.domain.organization.InvitationService invitationService;
    @MockitoBean
    EventService eventService;
    @MockitoBean
    EventMapper eventMapper;
    @MockitoBean
    CouponService couponService;
    @MockitoBean
    PublicEventQueryService publicEventQueryService;
    @MockitoBean
    CouponMapper couponMapper;
    @MockitoBean
    UserMapper userMapper;
  
    private ResultMatcher passedSecurity() {
        return status().is(not(anyOf(is(401), is(403))));
    }

    private String tokenFor(Role role) throws Exception {
        String email = role.name().toLowerCase() + "@example.com";
        User u = new User();
        u.setName(role.name());
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode("pw"));
        u.setRole(role);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(u);

        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"pw\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private String bearer(Role role) throws Exception {
        return "Bearer " + tokenFor(role);
    }

    // ---------- /api/user ----------

    @Test
    void signupIsPublic() throws Exception {
        mockMvc.perform(post("/api/user").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(passedSecurity());
    }

    @Test
    void userListWithoutTokenIs401() throws Exception {
        mockMvc.perform(get("/api/user")).andExpect(status().isUnauthorized());
    }

    @Test
    void userRoleUpdateWithoutTokenIs401() throws Exception {
        mockMvc.perform(patch("/api/user/" + ID + "/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ORGANIZER\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userRoutesForbiddenForViewerAndOrganizer() throws Exception {
        for (Role role : new Role[]{Role.CUSTOMER, Role.ORGANIZER}) {
            String auth = bearer(role);
            mockMvc.perform(get("/api/user").header("Authorization", auth)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
            mockMvc.perform(put("/api/user/" + ID).header("Authorization", auth)
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/user/" + ID).header("Authorization", auth)).andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/user/" + ID + "/role").header("Authorization", auth)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"role\":\"ORGANIZER\"}")).andExpect(status().isForbidden());
        }
    }

    @Test
    void userRoutesAllowedForAdmin() throws Exception {
        String auth = bearer(Role.ADMIN);
        mockMvc.perform(get("/api/user").header("Authorization", auth)).andExpect(passedSecurity());
        mockMvc.perform(delete("/api/user/" + ID).header("Authorization", auth)).andExpect(passedSecurity());
        mockMvc.perform(patch("/api/user/" + ID + "/role").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ORGANIZER\"}")).andExpect(passedSecurity());
    }

    // ---------- /api/event e /api/coupon ----------

    @Test
    void customerCannotReadEventsOrCouponsOrWrite() throws Exception {
        String auth = bearer(Role.CUSTOMER);
        mockMvc.perform(get("/api/event").header("Authorization", auth)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/coupon/event/" + ID).header("Authorization", auth)).andExpect(status().isForbidden());
        for (String base : new String[]{"/api/event", "/api/coupon"}) {
            mockMvc.perform(post(base).header("Authorization", auth)
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
            mockMvc.perform(put(base + "/" + ID).header("Authorization", auth)
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
            mockMvc.perform(delete(base + "/" + ID).header("Authorization", auth)).andExpect(status().isForbidden());
        }
    }

    @Test
    void organizerAndAdminPassRouteRulesForWrites() throws Exception {
        for (Role role : new Role[]{Role.ORGANIZER, Role.ADMIN}) {
            String auth = bearer(role);
            for (String base : new String[]{"/api/event", "/api/coupon"}) {
                mockMvc.perform(post(base).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(passedSecurity());
                mockMvc.perform(delete(base + "/" + ID).header("Authorization", auth)).andExpect(passedSecurity());
            }
        }
    }

    @Test
    void writesWithoutTokenAre401() throws Exception {
        mockMvc.perform(post("/api/event").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicCatalogEndpointsWorkWithoutToken() throws Exception {
        when(publicEventQueryService.list(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new com.manager.events_api.domain.event.PageResponse<>(java.util.List.of(), 0, 8, 0, 0, true));
        when(publicEventQueryService.cities()).thenReturn(java.util.List.of("Lisbon"));
        when(publicEventQueryService.detail("a-slug")).thenReturn(new com.manager.events_api.domain.event.EventPublicDetailDTO(
                UUID.fromString(ID), "a-slug", "Event", "Description", com.manager.events_api.domain.event.EventCategory.PARTY,
                true, com.manager.events_api.domain.event.EventStatus.UPCOMING, java.time.OffsetDateTime.now().plusDays(1), null, 1250L, false, java.util.List.of()));
        mockMvc.perform(get("/api/public/events")).andExpect(status().isOk());
        mockMvc.perform(get("/api/public/events/cities")).andExpect(status().isOk()).andExpect(jsonPath("$[0]").value("Lisbon"));
        mockMvc.perform(get("/api/public/events/a-slug")).andExpect(status().isOk()).andExpect(jsonPath("$.slug").value("a-slug"));
        when(publicEventQueryService.detail("missing")).thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        mockMvc.perform(get("/api/public/events/missing")).andExpect(status().isNotFound());
    }

    @Test
    void publicCatalogRejectsInvalidParameters() throws Exception {
        mockMvc.perform(get("/api/public/events").param("category", "INVALID")).andExpect(status().isBadRequest());
        when(publicEventQueryService.list(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenThrow(new com.manager.events_api.infra.exceptions.BusinessException("Invalid page or size"));
        mockMvc.perform(get("/api/public/events").param("size", "51")).andExpect(status().isBadRequest());
    }
}
