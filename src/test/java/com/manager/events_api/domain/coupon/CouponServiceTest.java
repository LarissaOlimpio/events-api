package com.manager.events_api.domain.coupon;

import com.manager.events_api.domain.event.Event;
import com.manager.events_api.domain.event.EventRepository;
import com.manager.events_api.infra.exceptions.BusinessException;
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
import java.util.Optional;
import java.util.UUID;
import com.manager.events_api.domain.organization.Organization;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.anyInt;

@ExtendWith(MockitoExtension.class)
public class CouponServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private CouponMapper couponMapper;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CouponService couponService;

    @BeforeEach
    void setUpAuthenticatedAdmin() {
        User admin = new User();
        admin.setEmail("admin@example.com");
        admin.setRole(Role.ADMIN);
        lenient().when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@example.com", "password"));
    }

    @Test
    void shouldAddCouponSuccessfullyWhenDatesAreValid() {
        Event event = new Event();
        UUID eventId = UUID.randomUUID();

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        CouponRequestDTO couponRequestDTO = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().plusDays(1),
                20
        );

        Coupon mappedCoupon = new Coupon();
        when(couponMapper.map(couponRequestDTO)).thenReturn(mappedCoupon);
        when(couponRepository.save(any(Coupon.class))).thenReturn(mappedCoupon);
        Coupon result = couponService.addCouponToEvent(eventId, couponRequestDTO);

        assertSame(mappedCoupon, result);
        assertSame(event, mappedCoupon.getEvent());
        verify(couponMapper).map(couponRequestDTO);
        verify(couponRepository).save(mappedCoupon);
    }

    @Test
    void shouldThrowWhenEventDoesNotExist() {
        UUID eventId = UUID.randomUUID();
        CouponRequestDTO data = new CouponRequestDTO("SUMMER10", OffsetDateTime.now(), OffsetDateTime.now().plusDays(1), 20);

        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(eventId, data));
        verify(couponMapper, never()).map(any());
        verify(couponRepository, never()).save(any());
    }

    @Test
    void couponListingRejectsNonOwnerAndAllowsOwner() {
        UUID eventId = UUID.randomUUID();
        User owner = mock(User.class);
        when(owner.getRole()).thenReturn(Role.ORGANIZER);
        Organization org = mock(Organization.class);
        when(org.getId()).thenReturn(UUID.randomUUID());
        when(owner.getOrganization()).thenReturn(org);
        User other = mock(User.class);
        when(other.getRole()).thenReturn(Role.ORGANIZER);
        Organization otherOrg = mock(Organization.class);
        when(otherOrg.getId()).thenReturn(UUID.randomUUID());
        when(other.getOrganization()).thenReturn(otherOrg);
        Event event = new Event();
        event.setOrganization(org);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("other@example.com", "pw"));
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(other));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> couponService.getAllCouponByEvent(eventId, 0, 10));
        when(other.getOrganization()).thenReturn(org);
        when(couponRepository.getAllCouponByEventId(eq(eventId), any())).thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of()));
        assertNotNull(couponService.getAllCouponByEvent(eventId, 0, 10));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("owner@example.com", "pw"));
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(owner));
        assertNotNull(couponService.getAllCouponByEvent(eventId, 0, 10));
        User viewer = mock(User.class);
        when(viewer.getRole()).thenReturn(Role.CUSTOMER);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("viewer@example.com", "pw"));
        when(userRepository.findByEmail("viewer@example.com")).thenReturn(Optional.of(viewer));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> couponService.getAllCouponByEvent(eventId, 0, 10));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin@example.com", "pw"));
        assertNotNull(couponService.getAllCouponByEvent(eventId, 0, 10));
    }

    @Test
    void shouldThrowExceptionWhenValidFromWasAfterValidUntilInAddCouponToEvent() {
        Event event = new Event();
        UUID eventId = UUID.randomUUID();

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        CouponRequestDTO coupon = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now().plusDays(1),
                OffsetDateTime.now(),
                20
        );

        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(eventId, coupon));
        verify(couponRepository, never()).save(any());

    }

    @Test
    void shouldThrowExceptionWhenValidUntilWasBeforeCurrentDateInAddCouponToEvent() {
        Event event = new Event();
        UUID eventId = UUID.randomUUID();

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        CouponRequestDTO coupon = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().minusDays(3),
                20
        );

        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(eventId, coupon));
        verify(couponRepository, never()).save(any());
    }

    @Test
    void shouldUpdateCouponSuccessfullyWhenDatesAreValid() {
        Coupon existingCoupon = new Coupon();
        UUID couponId = UUID.randomUUID();

        when(couponRepository.findById(couponId)).thenReturn(Optional.of(existingCoupon));

        CouponRequestDTO couponRequestDTO = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().plusDays(1),
                20
        );


        when(couponRepository.save(any(Coupon.class))).thenReturn(existingCoupon);
        Coupon result = couponService.updateCoupon(couponId, couponRequestDTO);

        assertSame(existingCoupon, result);
        verify(couponMapper).updateCouponFromDTO(couponRequestDTO, existingCoupon);
        verify(couponRepository).save(existingCoupon);

    }

    @Test
    void shouldThrowExceptionWhenValidFromWasAfterValidUntilInUpdateCoupon() {

        Coupon coupon = new Coupon();
        UUID couponId = UUID.randomUUID();

        when(couponRepository.findById(couponId)).thenReturn(Optional.of(coupon));

        CouponRequestDTO couponUpdate = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now().plusDays(1),
                OffsetDateTime.now(),
                20
        );

        assertThrows(BusinessException.class, () -> couponService.updateCoupon(couponId, couponUpdate));
        verify(couponRepository, never()).save(any());

    }

    @Test
    void shouldThrowExceptionWhenValidUntilWasBeforeCurrentDateInUpdateCoupon() {
        Coupon coupon = new Coupon();
        UUID couponId = UUID.randomUUID();

        when(couponRepository.findById(couponId)).thenReturn(Optional.of(coupon));

        CouponRequestDTO couponUpdate = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().minusDays(3),
                20
        );

        assertThrows(BusinessException.class, () -> couponService.updateCoupon(couponId, couponUpdate));
        verify(couponRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenUpdatingCouponThatDoesNotExist() {
        UUID couponId = UUID.randomUUID();
        CouponRequestDTO data = new CouponRequestDTO("SUMMER10", OffsetDateTime.now(), OffsetDateTime.now().plusDays(1), 20);

        assertThrows(BusinessException.class, () -> couponService.updateCoupon(couponId, data));
        verify(couponMapper, never()).updateCouponFromDTO(any(), any());
        verify(couponRepository, never()).save(any());
    }
}
