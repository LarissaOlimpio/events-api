package com.manager.events_api.infra.seed;

import com.manager.events_api.domain.event.EventRepository;
import com.manager.events_api.domain.event.EventStatus;
import com.manager.events_api.domain.event.Event;
import com.manager.events_api.domain.event.EventCategory;
import com.manager.events_api.domain.event.PublicationStatus;
import com.manager.events_api.domain.address.Address;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.manager.events_api.infra.email.EmailSender;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.seed.enabled=true")
@AutoConfigureMockMvc
@Transactional
class DemoDataSeederIntegrationTest {
    @Autowired DemoDataSeeder seeder;
    @Autowired EventRepository events;
    @Autowired Clock clock;
    @Autowired MockMvc mockMvc;
    @MockitoBean EmailSender emailSender;

    @Test
    void seedsTwentyFourUpcomingAndTwoFinishedEventsOnlyOnce() throws Exception {
        seeder.run(null);
        OffsetDateTime now = OffsetDateTime.now(clock);

        assertEquals(24, events.countByDateGreaterThanEqual(now));
        assertEquals(2, events.countByDateLessThan(now));
        events.findAll().forEach(event -> {
            assertNotNull(event.getSlug());
            assertNotNull(event.getCategory());
            assertEquals(event.getDate().isBefore(now) ? EventStatus.FINISHED : EventStatus.UPCOMING,
                    event.getStatus(clock));
        });

        mockMvc.perform(get("/api/public/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(8))
                .andExpect(jsonPath("$.totalElements").value(24));
    }

    @Test
    void publicEndpointsHideDraftEvents() throws Exception {
        seeder.run(null);
        Event draft = new Event();
        draft.setTitle("Draft event");
        draft.setSlug("draft-event");
        draft.setCategory(EventCategory.MUSIC);
        draft.setRemote(false);
        draft.setDate(OffsetDateTime.now(clock).plusDays(3));
        draft.setOrganization(events.findAll().get(0).getOrganization());
        draft.setPublicationStatus(PublicationStatus.DRAFT);
        Address address = new Address();
        address.setCity("Draft City");
        address.setUf("ZZ");
        draft.setAddress(address);
        events.save(draft);

        mockMvc.perform(get("/api/public/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(24))
                .andExpect(jsonPath("$.items[*].slug").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("draft-event"))));
        mockMvc.perform(get("/api/public/events/draft-event")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/events/cities"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Draft City"))));
    }
}
