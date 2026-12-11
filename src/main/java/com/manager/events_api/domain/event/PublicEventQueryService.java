package com.manager.events_api.domain.event;

import com.manager.events_api.infra.exceptions.BusinessException;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PublicEventQueryService {
    private final EventRepository repository;
    private final TicketBatchRepository batches;
    private final Clock clock;

    public PublicEventQueryService(EventRepository repository, TicketBatchRepository batches, Clock clock) {
        this.repository = repository;
        this.batches = batches;
        this.clock = clock;
    }

    public PageResponse<EventSummaryDTO> list(String q, EventCategory category, String city, String order, int page, int size) {
        if (page < 0 || size < 1 || size > 50) throw new BusinessException("Invalid page or size");
        String normalizedOrder = order == null ? "date" : order;
        if (!List.of("date", "price_asc", "price_desc").contains(normalizedOrder)) throw new BusinessException("Invalid order");
        Specification<Event> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.greaterThanOrEqualTo(root.get("date"), OffsetDateTime.now(clock)));
            predicates.add(cb.equal(root.get("publicationStatus"), PublicationStatus.PUBLISHED));
            if (category != null) predicates.add(cb.equal(root.get("category"), category));
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.toLowerCase(Locale.ROOT) + "%";
                var addr = root.join("address", jakarta.persistence.criteria.JoinType.LEFT);
                var title = cb.function("unaccent", String.class, cb.lower(root.get("title")));
                var citySearch = cb.function("unaccent", String.class, cb.lower(addr.get("city")));
                var searchTerm = cb.function("unaccent", String.class, cb.literal(pattern));
                predicates.add(cb.or(cb.like(title, searchTerm), cb.like(citySearch, searchTerm)));
            }
            if (city != null && !city.isBlank()) {
                var addr = root.join("address", jakarta.persistence.criteria.JoinType.LEFT);
                predicates.add(cb.equal(cb.function("unaccent", String.class, cb.lower(addr.get("city"))),
                        cb.function("unaccent", String.class, cb.literal(city.toLowerCase(Locale.ROOT)))));
            }
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                if (normalizedOrder.equals("date")) {
                    query.orderBy(cb.asc(root.get("date")), cb.asc(root.get("id")));
                } else {
                    Subquery<BigDecimal> minPrice = query.subquery(BigDecimal.class);
                    var batch = minPrice.from(TicketBatch.class);
                    minPrice.select(cb.min(batch.<BigDecimal>get("price")));
                    minPrice.where(cb.equal(batch.get("event"), root));
                    query.orderBy(normalizedOrder.equals("price_asc") ? cb.asc(minPrice) : cb.desc(minPrice), cb.asc(root.get("id")));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<Event> results = repository.findAll(spec, PageRequest.of(page, size));
        List<TicketBatch> pageBatches = batches.findByEventIdIn(results.getContent().stream().map(Event::getId).toList());
        Map<UUID, List<TicketBatch>> byEvent = pageBatches.stream()
                .collect(Collectors.groupingBy(batch -> batch.getEvent().getId()));
        return new PageResponse<>(results.map(event -> summary(event, byEvent.getOrDefault(event.getId(), List.of()))).getContent(),
                results.getNumber(), results.getSize(), results.getTotalElements(), results.getTotalPages(), results.isLast());
    }

    public List<String> cities() { return repository.findUpcomingCities(OffsetDateTime.now(clock)); }

    public EventPublicDetailDTO detail(String slug) {
        Event event = repository.findBySlug(slug).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (event.getPublicationStatus() != PublicationStatus.PUBLISHED)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        List<TicketBatch> eventBatches = batches.findByEventId(event.getId());
        List<EventPublicDetailDTO.Batch> dtoBatches = eventBatches.stream().map(this::toPublicBatch).toList();
        return new EventPublicDetailDTO(event.getId(), event.getSlug(), event.getTitle(), event.getDescription(), event.getCategory(),
                event.getRemote(), event.getStatus(clock), event.getDate(), address(event), minimumPrice(eventBatches),
                eventBatches.isEmpty() || eventBatches.stream().noneMatch(batch -> batch.getAvailableQuantity() > 0), dtoBatches);
    }

    private EventSummaryDTO summary(Event event, List<TicketBatch> eventBatches) {
        return new EventSummaryDTO(event.getId(), event.getSlug(), event.getTitle(), event.getCategory(), event.getRemote(),
                event.getAddress() == null ? null : event.getAddress().getCity(),
                event.getAddress() == null ? null : event.getAddress().getVenueName(), event.getDate(), minimumPrice(eventBatches),
                eventBatches.isEmpty() || eventBatches.stream().noneMatch(batch -> batch.getAvailableQuantity() > 0));
    }

    private Long minimumPrice(List<TicketBatch> eventBatches) {
        return eventBatches.stream().map(TicketBatch::getPrice).min(BigDecimal::compareTo).map(this::cents).orElse(null);
    }

    private EventPublicDetailDTO.Batch toPublicBatch(TicketBatch batch) {
        return new EventPublicDetailDTO.Batch(batch.getId(), batch.getName(), cents(batch.getPrice()),
                batch.getAvailableQuantity(), batch.getAvailableQuantity() == 0);
    }

    private long cents(BigDecimal price) { return price.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact(); }

    private EventPublicDetailDTO.PublicAddress address(Event event) {
        if (event.getRemote() || event.getAddress() == null) return null;
        var address = event.getAddress();
        return new EventPublicDetailDTO.PublicAddress(address.getVenueName(), address.getAddressLine(), address.getCity(), address.getUf());
    }
}
