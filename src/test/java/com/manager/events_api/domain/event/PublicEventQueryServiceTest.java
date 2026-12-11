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
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PublicEventQueryServiceTest {
    @Mock EventRepository repository;
    PublicEventQueryService service;

    @BeforeEach void setUp() { service = new PublicEventQueryService(repository, Clock.systemUTC()); }

    @Test void convertsPriceToRoundedCentsAndSetsSummaryFields() {
        Event e = new Event(); e.setSlug("concert"); e.setTitle("Concert");
        e.setCategory(EventCategory.MUSIC); e.setRemote(true); e.setDate(OffsetDateTime.now().plusDays(1)); e.setPrice(new BigDecimal("12.345"));
        when(repository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(e), PageRequest.of(0, 8), 1));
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
        assertEquals(Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id")), captor.getValue().getSort());
        assertEquals(12, captor.getValue().getPageSize());
    }
}
