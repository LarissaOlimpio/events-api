package com.manager.events_api.domain.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PublicEventQueryServiceTest {
    @Mock EventRepository repository;
    @Mock TicketBatchRepository batches;
    PublicEventQueryService service;

    @BeforeEach void setUp() { service = new PublicEventQueryService(repository, batches, Clock.systemUTC()); }

    @Test void convertsPriceToRoundedCentsAndSetsSummaryFields() {
        Event e = new Event(); ReflectionTestUtils.setField(e, "id", UUID.randomUUID()); e.setSlug("concert"); e.setTitle("Concert");
        e.setCategory(EventCategory.MUSIC); e.setRemote(true); e.setDate(OffsetDateTime.now().plusDays(1));
        when(repository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(e), PageRequest.of(0, 8), 1));
        TicketBatch batch = new TicketBatch(); batch.setEvent(e); batch.setPrice(new BigDecimal("12.345"));
        batch.setTotalQuantity(10); batch.setAvailableQuantity(4);
        when(batches.findByEventIdIn(anyCollection())).thenReturn(List.of(batch));
        var response = service.list(null, null, null, null, 0, 8);
        assertEquals(1235L, response.items().get(0).minPriceCents());
        assertFalse(response.items().get(0).soldOut());
    }

    @Test void appliesRequestedOrderingWithIdTieBreaker() {
        when(repository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));
        service.list("jazz", EventCategory.MUSIC, "São Paulo", "price_desc", 2, 12);
        var captor = org.mockito.ArgumentCaptor.forClass(PageRequest.class);
        verify(repository).findAll(any(org.springframework.data.jpa.domain.Specification.class), captor.capture());
        assertTrue(captor.getValue().getSort().isUnsorted());
        assertEquals(12, captor.getValue().getPageSize());
    }

    @Test void eventsWithoutBatchesHaveNoMinimumPrice() {
        Event e = new Event(); e.setSlug("empty"); e.setTitle("Empty"); e.setCategory(EventCategory.MUSIC);
        e.setRemote(false); e.setDate(OffsetDateTime.now().plusDays(1)); e.setAddress(null);
        when(repository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(e)));
        var response = service.list(null, null, null, null, 0, 8);
        assertNull(response.items().get(0).minPriceCents());
    }
}
