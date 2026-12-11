package com.manager.events_api.domain.event;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EventStatusTest {
    private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void statusIsUpcomingAtExactlyNow() {
        assertEquals(EventStatus.UPCOMING, eventAt(NOW).getStatus(CLOCK));
    }

    @Test
    void statusIsFinishedOneSecondBeforeNow() {
        assertEquals(EventStatus.FINISHED, eventAt(NOW.minusSeconds(1)).getStatus(CLOCK));
    }

    @Test
    void statusIsUpcomingOneSecondAfterNow() {
        assertEquals(EventStatus.UPCOMING, eventAt(NOW.plusSeconds(1)).getStatus(CLOCK));
    }

    private Event eventAt(Instant instant) {
        Event event = new Event();
        event.setDate(OffsetDateTime.ofInstant(instant, ZoneOffset.UTC));
        return event;
    }
}
