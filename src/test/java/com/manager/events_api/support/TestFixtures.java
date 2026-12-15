package com.manager.events_api.support;

import com.manager.events_api.domain.coupon.Coupon;
import com.manager.events_api.domain.event.Event;
import com.manager.events_api.domain.event.EventCategory;
import com.manager.events_api.domain.event.PublicationStatus;
import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationStatus;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.test.util.ReflectionTestUtils;

/** Shared, seed-independent domain fixtures for service and integration tests. */
public final class TestFixtures {
    private TestFixtures() { }

    public static Organization organization() {
        return organization(OrganizationStatus.APPROVED);
    }

    /** Organization with an unset generated ID, ready for persistence. */
    public static Organization organizationForPersistence() {
        return new Organization("Test Organization", OrganizationStatus.APPROVED);
    }

    public static Organization organization(OrganizationStatus status) {
        Organization organization = new Organization("Test Organization", status);
        ReflectionTestUtils.setField(organization, "id", UUID.randomUUID());
        return organization;
    }

    public static Organization organizationWithId(OrganizationStatus status) {
        Organization organization = organization(status);
        ReflectionTestUtils.setField(organization, "id", UUID.randomUUID());
        return organization;
    }

    public static Event event() {
        return event(organizationWithId(OrganizationStatus.APPROVED),
                OffsetDateTime.now().plusDays(10), PublicationStatus.PUBLISHED);
    }

    public static Event event(Organization organization) {
        return event(organization, OffsetDateTime.now().plusDays(10), PublicationStatus.PUBLISHED);
    }

    public static User user(String email, Role role, Organization organization) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail(email);
        user.setRole(role);
        user.setOrganization(organization);
        return user;
    }

    public static Event event(
            OrganizationStatus organizationStatus,
            OffsetDateTime date,
            PublicationStatus publicationStatus) {
        return event(organizationWithId(organizationStatus), date, publicationStatus);
    }

    public static Event event(
            Organization organization,
            OffsetDateTime date,
            PublicationStatus publicationStatus) {
        Event event = new Event();
        ReflectionTestUtils.setField(event, "id", UUID.randomUUID());
        event.setTitle("Test Event");
        event.setSlug("test-event-" + UUID.randomUUID());
        event.setCategory(EventCategory.MUSIC);
        event.setRemote(true);
        event.setDate(date);
        event.setOrganization(organization);
        event.setPublicationStatus(publicationStatus);
        return event;
    }

    /** Event with an unset generated ID, ready for persistence. */
    public static Event eventForPersistence(
            Organization organization,
            OffsetDateTime date,
            PublicationStatus publicationStatus) {
        Event event = event(organization, date, publicationStatus);
        ReflectionTestUtils.setField(event, "id", null);
        return event;
    }

    public static Coupon coupon(Event event) {
        Coupon coupon = new Coupon();
        ReflectionTestUtils.setField(coupon, "id", UUID.randomUUID());
        coupon.setCode("TEST10");
        coupon.setEvent(event);
        coupon.setOrganization(event.getOrganization());
        return coupon;
    }
}
