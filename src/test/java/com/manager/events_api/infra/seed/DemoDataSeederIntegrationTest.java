package com.manager.events_api.infra.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.manager.events_api.domain.address.Address;
import com.manager.events_api.domain.event.Event;
import com.manager.events_api.domain.event.EventCategory;
import com.manager.events_api.domain.event.EventRepository;
import com.manager.events_api.domain.event.EventStatus;
import com.manager.events_api.domain.event.PublicationStatus;
import com.manager.events_api.domain.event.TicketBatchRepository;
import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationRepository;
import com.manager.events_api.domain.organization.OrganizationStatus;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.UserRepository;
import com.manager.events_api.infra.email.EmailSender;
import com.manager.events_api.support.TestFixtures;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.seed.enabled=true")
@AutoConfigureMockMvc
@Transactional
class DemoDataSeederIntegrationTest {
    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private EventRepository events;

    @Autowired
    private TicketBatchRepository ticketBatches;

    @Autowired
    private OrganizationRepository organizations;

    @Autowired
    private UserRepository users;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private Clock clock;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmailSender emailSender;

    @Test
    void seedsEachOrganizationWithExpectedEventsAndIsIdempotent() {
        Organization demo = organization("Demo Org");
        Organization acme = organization("Acme Eventos");
        assertEquals(OrganizationStatus.APPROVED, demo.getStatus());
        assertEquals(OrganizationStatus.APPROVED, acme.getStatus());

        assertOrganizationEvents(
                demo,
                DemoDataSeeder.DEMO_UPCOMING_EVENT_COUNT,
                DemoDataSeeder.DEMO_FINISHED_EVENT_COUNT);
        assertOrganizationEvents(
                acme,
                DemoDataSeeder.ACME_UPCOMING_EVENT_COUNT,
                DemoDataSeeder.ACME_FINISHED_EVENT_COUNT);
        assertEquals(Role.ADMIN, users.findByEmail("admin@example.com").orElseThrow().getRole());
        var demoOrganizer = users.findByEmail("organizer@example.com").orElseThrow();
        var acmeOrganizer = users.findByEmail("marina@example.com").orElseThrow();
        assertEquals(Role.ORGANIZER, demoOrganizer.getRole());
        assertEquals(Role.ORGANIZER, acmeOrganizer.getRole());
        assertEquals(demo.getId(), demoOrganizer.getOrganization().getId());
        assertEquals(acme.getId(), acmeOrganizer.getOrganization().getId());

        UUID demoId = demo.getId();
        UUID acmeId = acme.getId();
        String demoContactName = demo.getContactName();
        String demoContactEmail = demo.getContactEmail();
        String acmeContactName = acme.getContactName();
        String acmeContactEmail = acme.getContactEmail();
        long countBefore = events.count();
        long organizationsBefore = organizations.count();
        long usersBefore = users.count();
        long batchesBefore = ticketBatches.count();
        seeder.run(null);
        assertEquals(countBefore, events.count());
        assertEquals(organizationsBefore, organizations.count());
        assertEquals(usersBefore, users.count());
        assertEquals(batchesBefore, ticketBatches.count());
        entityManager.clear();
        demo = organizations.findById(demoId).orElseThrow();
        acme = organizations.findById(acmeId).orElseThrow();
        assertEquals(OrganizationStatus.APPROVED, demo.getStatus());
        assertEquals(OrganizationStatus.APPROVED, acme.getStatus());
        assertEquals(demoContactName, demo.getContactName());
        assertEquals(demoContactEmail, demo.getContactEmail());
        assertEquals(acmeContactName, acme.getContactName());
        assertEquals(acmeContactEmail, acme.getContactEmail());
        assertOrganizationEvents(
                demo,
                DemoDataSeeder.DEMO_UPCOMING_EVENT_COUNT,
                DemoDataSeeder.DEMO_FINISHED_EVENT_COUNT);
        assertOrganizationEvents(
                acme,
                DemoDataSeeder.ACME_UPCOMING_EVENT_COUNT,
                DemoDataSeeder.ACME_FINISHED_EVENT_COUNT);
    }

    @Test
    void publicEndpointsHideDraftEvents() throws Exception {
        Organization organization = organizations.save(TestFixtures.organizationForPersistence());
        String unique = "fixture-" + UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(clock);

        Event published = event(organization, unique + "-published", now.plusHours(1),
                PublicationStatus.PUBLISHED, "Published Fixture City");
        Event draft = event(organization, unique + "-draft", now.plusHours(2),
                PublicationStatus.DRAFT, "Draft Fixture City");
        Event finished = event(organization, unique + "-finished", now.minusDays(2),
                PublicationStatus.PUBLISHED, "Finished Fixture City");
        events.saveAll(List.of(published, draft, finished));

        mockMvc.perform(get("/api/public/events").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].slug").value(published.getSlug()))
                .andExpect(jsonPath("$.items[*].slug", not(hasItem(draft.getSlug()))))
                .andExpect(jsonPath("$.items[*].slug", not(hasItem(finished.getSlug()))));
        mockMvc.perform(get("/api/public/events/" + draft.getSlug()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/events/" + finished.getSlug()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/public/events/cities"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(
                                "Draft Fixture City"))));
    }

    private Organization organization(String name) {
        return organizations.findAll().stream()
                .filter(item -> item.getName().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private void assertOrganizationEvents(
            Organization organization, int upcomingCount, int finishedCount) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        assertEquals(upcomingCount,
                events.countByOrganizationIdAndDateGreaterThanEqual(organization.getId(), now));
        assertEquals(finishedCount,
                events.countByOrganizationIdAndDateLessThan(organization.getId(), now));

        List<Event> organizationEvents = events.findAll().stream()
                .filter(event -> event.getOrganization().getId().equals(organization.getId()))
                .toList();
        assertEquals(upcomingCount + finishedCount, organizationEvents.size());
        for (Event event : organizationEvents) {
            assertNotNull(event.getSlug());
            assertNotNull(event.getCategory());
            assertNotNull(event.getOrganization());
            assertEquals(event.getDate().isBefore(now) ? EventStatus.FINISHED : EventStatus.UPCOMING,
                    event.getStatus(clock));
        }
    }

    private Event event(
            Organization organization,
            String title,
            OffsetDateTime date,
            PublicationStatus publicationStatus,
            String city) {
        Event event = TestFixtures.eventForPersistence(organization, date, publicationStatus);
        event.setTitle(title);
        event.setSlug(title);
        event.setRemote(false);
        Address address = new Address();
        address.setCity(city);
        address.setUf("SP");
        event.setAddress(address);
        return event;
    }
}
