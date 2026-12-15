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
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationStatus;
import com.manager.events_api.support.TestFixtures;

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

    @Mock
    private Clock clock;

    @InjectMocks
    private CouponService couponService;

    @BeforeEach
    void setUpAuthenticatedAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@example.com", "password"));
    }

    private void stubAdmin() {
        User admin = new User();
        admin.setEmail("admin@example.com");
        admin.setRole(Role.ADMIN);
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
    }

    @Test
    void shouldAddCouponSuccessfullyWhenDatesAreValid() {
        stubAdmin();
        Event event = TestFixtures.event();
        Organization eventOrganization = organization();
        event.setOrganization(eventOrganization);
        UUID eventId = UUID.randomUUID();

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        CouponRequestDTO couponRequestDTO = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().plusDays(1),
                20,
                null
        );

        Coupon mappedCoupon = new Coupon();
        when(couponMapper.map(couponRequestDTO)).thenReturn(mappedCoupon);
        when(couponRepository.save(any(Coupon.class))).thenReturn(mappedCoupon);
        Coupon result = couponService.addCouponToEvent(eventId, couponRequestDTO);

        assertSame(mappedCoupon, result);
        assertSame(event, mappedCoupon.getEvent());
        assertSame(eventOrganization, mappedCoupon.getOrganization());
        verify(couponMapper).map(couponRequestDTO);
        verify(couponRepository).save(mappedCoupon);
    }

    @Test
    void validatesCouponRulesAtInclusiveBoundariesWithoutConsumingUse() {
        Instant now = Instant.parse("2030-01-01T12:00:00Z");
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(clock.instant()).thenReturn(now);
        UUID eventId = UUID.randomUUID();
        Event event = new Event();
        event.setDate(OffsetDateTime.ofInstant(now.plusSeconds(3600), ZoneOffset.UTC));
        Coupon coupon = new Coupon();
        coupon.setCode("StoredCode");
        coupon.setDiscount(15);
        coupon.setValidFrom(OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
        coupon.setValidUntil(OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
        coupon.setMaxUses(2);
        coupon.setUsedCount(1);
        coupon.setEvent(event);
        when(couponRepository.findForValidation(eventId, "storedcode")).thenReturn(Optional.of(coupon));

        CouponValidationResponseDTO response = couponService.validateForCheckout(eventId, " storedcode ");

        assertEquals("StoredCode", response.code());
        assertEquals(15, response.percentOff());
        assertEquals(now, response.validUntil());
        assertEquals(1, coupon.getUsedCount());
        verify(couponRepository, never()).save(any());
    }

    @Test
    void rejectsInactiveCouponWithGenericError() {
        UUID eventId = UUID.randomUUID();
        Coupon coupon = new Coupon();
        coupon.setActive(false);
        coupon.setUsedCount(3);
        when(couponRepository.findForValidation(eventId, "CODE")).thenReturn(Optional.of(coupon));
        BusinessException exception = assertThrows(BusinessException.class, () -> couponService.validateForCheckout(eventId, "CODE"));
        assertEquals("COUPON_INVALID", exception.getCode());
        assertEquals("Coupon is invalid or expired", exception.getMessage());
        assertEquals(3, coupon.getUsedCount());
    }

    @Test
    void duplicateCodeIsRejectedWithinOrganizationButAllowedAcrossOrganizations() {
        stubAdmin();
        Organization firstOrganization = organization();
        Organization secondOrganization = organization();
        UUID firstEventId = UUID.randomUUID();
        UUID secondEventId = UUID.randomUUID();
        Event firstEvent = TestFixtures.event(firstOrganization);
        firstEvent.setOrganization(firstOrganization);
        Event secondEvent = TestFixtures.event(secondOrganization);
        secondEvent.setOrganization(secondOrganization);
        when(eventRepository.findById(firstEventId)).thenReturn(Optional.of(firstEvent));
        when(eventRepository.findById(secondEventId)).thenReturn(Optional.of(secondEvent));
        when(couponRepository.existsByOrganizationIdAndCodeIgnoreCase(firstOrganization.getId(), "SUMMER10")).thenReturn(true);
        CouponRequestDTO first = new CouponRequestDTO("SUMMER10", OffsetDateTime.now(), OffsetDateTime.now().plusDays(1), 20, null);
        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(firstEventId, first));

        CouponRequestDTO second = new CouponRequestDTO("summer10", OffsetDateTime.now(), OffsetDateTime.now().plusDays(1), 20, null);
        Coupon mapped = new Coupon();
        when(couponMapper.map(second)).thenReturn(mapped);
        when(couponRepository.save(mapped)).thenReturn(mapped);
        assertSame(mapped, couponService.addCouponToEvent(secondEventId, second));
        assertSame(secondOrganization, mapped.getOrganization());
    }

    @Test
    void shouldThrowWhenEventDoesNotExist() {
        UUID eventId = UUID.randomUUID();
        CouponRequestDTO data = new CouponRequestDTO("SUMMER10", OffsetDateTime.now(), OffsetDateTime.now().plusDays(1), 20, null);

        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(eventId, data));
        verify(couponMapper, never()).map(any());
        verify(couponRepository, never()).save(any());
    }

    @Test
    void couponListingRejectsNonOwnerAndAllowsOwner() {
        stubAdmin();
        UUID eventId = UUID.randomUUID();
        Organization org = organization();
        User owner = TestFixtures.user("owner@example.com", Role.ORGANIZER, org);
        Organization otherOrg = organization();
        User other = TestFixtures.user("other@example.com", Role.ORGANIZER, otherOrg);
        Event event = TestFixtures.event(org);
        event.setOrganization(org);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("other@example.com", "pw"));
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(other));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> couponService.getAllCouponByEvent(eventId, 0, 10));
        other.setOrganization(org);
        when(couponRepository.getAllCouponByEventId(eq(eventId), any())).thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of()));
        assertNotNull(couponService.getAllCouponByEvent(eventId, 0, 10));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("owner@example.com", "pw"));
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(owner));
        assertNotNull(couponService.getAllCouponByEvent(eventId, 0, 10));
        User viewer = TestFixtures.user("viewer@example.com", Role.CUSTOMER, null);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("viewer@example.com", "pw"));
        when(userRepository.findByEmail("viewer@example.com")).thenReturn(Optional.of(viewer));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> couponService.getAllCouponByEvent(eventId, 0, 10));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin@example.com", "pw"));
        assertNotNull(couponService.getAllCouponByEvent(eventId, 0, 10));
    }

    @Test
    void shouldThrowExceptionWhenValidFromWasAfterValidUntilInAddCouponToEvent() {
        stubAdmin();
        Event event = TestFixtures.event();
        UUID eventId = UUID.randomUUID();

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        CouponRequestDTO coupon = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now().plusDays(1),
                OffsetDateTime.now(),
                20,
                null
        );

        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(eventId, coupon));
        verify(couponRepository, never()).save(any());

    }

    @Test
    void rejectsCouponWhenValidUntilEqualsValidFrom() {
        stubAdmin();
        Event event = TestFixtures.event();
        UUID eventId = UUID.randomUUID();
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        OffsetDateTime sameTime = OffsetDateTime.now().plusDays(1);
        CouponRequestDTO coupon = new CouponRequestDTO("SAME", sameTime, sameTime, 20, null);

        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(eventId, coupon));
        verify(couponRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenValidUntilWasBeforeCurrentDateInAddCouponToEvent() {
        stubAdmin();
        Event event = TestFixtures.event();
        UUID eventId = UUID.randomUUID();

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        CouponRequestDTO coupon = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().minusDays(3),
                20,
                null
        );

        assertThrows(BusinessException.class, () -> couponService.addCouponToEvent(eventId, coupon));
        verify(couponRepository, never()).save(any());
    }

    @Test
    void shouldUpdateCouponSuccessfullyWhenDatesAreValid() {
        stubAdmin();
        Event event = TestFixtures.event();
        Coupon existingCoupon = TestFixtures.coupon(event);
        UUID couponId = UUID.randomUUID();

        when(couponRepository.findById(couponId)).thenReturn(Optional.of(existingCoupon));

        CouponRequestDTO couponRequestDTO = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().plusDays(1),
                20,
                null
        );


        when(couponRepository.save(any(Coupon.class))).thenReturn(existingCoupon);
        Coupon result = couponService.updateCoupon(couponId, couponRequestDTO);

        assertSame(existingCoupon, result);
        verify(couponMapper).updateCouponFromDTO(couponRequestDTO, existingCoupon);
        verify(couponRepository).save(existingCoupon);

    }

    @Test
    void rejectsMaxUsesBelowUsedCount() {
        stubAdmin();
        Coupon coupon = TestFixtures.coupon(TestFixtures.event());
        coupon.setUsedCount(5);
        UUID couponId = UUID.randomUUID();
        when(couponRepository.findById(couponId)).thenReturn(Optional.of(coupon));
        CouponRequestDTO update = new CouponRequestDTO("LIMITED", OffsetDateTime.now(), OffsetDateTime.now().plusDays(1), 20, 4);

        assertThrows(BusinessException.class, () -> couponService.updateCoupon(couponId, update));
        verify(couponMapper, never()).updateCouponFromDTO(any(), any());
        verify(couponRepository, never()).save(any());
    }

    @Test
    void pendingAndRejectedOrganizationsCannotCreateOrUpdateCoupons() {
        stubAdmin();
        CouponRequestDTO request = new CouponRequestDTO(
                "RESTRICTED",
                OffsetDateTime.now(),
                OffsetDateTime.now().plusDays(3),
                10,
                null);

        for (OrganizationStatus status : new OrganizationStatus[]{
                OrganizationStatus.PENDING, OrganizationStatus.REJECTED}) {
            Event event = TestFixtures.event(
                    status, OffsetDateTime.now().plusDays(10),
                    com.manager.events_api.domain.event.PublicationStatus.PUBLISHED);
            UUID eventId = UUID.randomUUID();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            assertEquals("ORGANIZATION_NOT_APPROVED", assertThrows(
                    BusinessException.class,
                    () -> couponService.addCouponToEvent(eventId, request)).getCode());

            Coupon coupon = TestFixtures.coupon(event);
            UUID couponId = UUID.randomUUID();
            when(couponRepository.findById(couponId)).thenReturn(Optional.of(coupon));
            assertEquals("ORGANIZATION_NOT_APPROVED", assertThrows(
                    BusinessException.class,
                    () -> couponService.updateCoupon(couponId, request)).getCode());
        }

        verify(couponRepository, never()).save(any(Coupon.class));
        verify(couponMapper, never()).map(any());
        verify(couponMapper, never()).updateCouponFromDTO(any(), any());
    }

    @Test
    void organizerCannotToggleCouponFromAnotherOrganization() {
        Organization eventOrganization = organization();
        Organization userOrganization = organization();
        Event event = new Event();
        event.setOrganization(eventOrganization);
        Coupon coupon = new Coupon();
        coupon.setEvent(event);
        coupon.setOrganization(eventOrganization);
        UUID couponId = UUID.randomUUID();
        User organizer = mock(User.class);
        when(organizer.getRole()).thenReturn(Role.ORGANIZER);
        when(organizer.getOrganization()).thenReturn(userOrganization);
        when(userRepository.findByEmail("organizer-b@example.com")).thenReturn(Optional.of(organizer));
        when(couponRepository.findById(couponId)).thenReturn(Optional.of(coupon));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("organizer-b@example.com", "pw"));

        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> couponService.setActive(couponId, false));
        verify(couponRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenValidFromWasAfterValidUntilInUpdateCoupon() {
        stubAdmin();
        Coupon coupon = TestFixtures.coupon(TestFixtures.event());
        UUID couponId = UUID.randomUUID();

        when(couponRepository.findById(couponId)).thenReturn(Optional.of(coupon));

        CouponRequestDTO couponUpdate = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now().plusDays(1),
                OffsetDateTime.now(),
                20,
                null
        );

        assertThrows(BusinessException.class, () -> couponService.updateCoupon(couponId, couponUpdate));
        verify(couponRepository, never()).save(any());

    }

    @Test
    void shouldThrowExceptionWhenValidUntilWasBeforeCurrentDateInUpdateCoupon() {
        stubAdmin();
        Coupon coupon = TestFixtures.coupon(TestFixtures.event());
        UUID couponId = UUID.randomUUID();

        when(couponRepository.findById(couponId)).thenReturn(Optional.of(coupon));

        CouponRequestDTO couponUpdate = new CouponRequestDTO(
                "SUMMER10",
                OffsetDateTime.now(),
                OffsetDateTime.now().minusDays(3),
                20,
                null
        );

        assertThrows(BusinessException.class, () -> couponService.updateCoupon(couponId, couponUpdate));
        verify(couponRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenUpdatingCouponThatDoesNotExist() {
        UUID couponId = UUID.randomUUID();
        CouponRequestDTO data = new CouponRequestDTO("SUMMER10", OffsetDateTime.now(), OffsetDateTime.now().plusDays(1), 20, null);

        assertThrows(BusinessException.class, () -> couponService.updateCoupon(couponId, data));
        verify(couponMapper, never()).updateCouponFromDTO(any(), any());
        verify(couponRepository, never()).save(any());
    }

    private Organization organization() {
        return TestFixtures.organizationWithId(
                com.manager.events_api.domain.organization.OrganizationStatus.APPROVED);
    }
}
