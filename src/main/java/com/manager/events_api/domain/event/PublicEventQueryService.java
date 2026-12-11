package com.manager.events_api.domain.event;

import com.manager.events_api.infra.exceptions.BusinessException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PublicEventQueryService {
    private final EventRepository repository;
    private final Clock clock;
    public PublicEventQueryService(EventRepository repository, Clock clock) { this.repository = repository; this.clock = clock; }

    public PageResponse<EventSummaryDTO> list(String q, EventCategory category, String city, String order, int page, int size) {
        if (page < 0 || size < 1 || size > 50) throw new BusinessException("Invalid page or size");
        String normalizedOrder = order == null ? "date" : order;
        Sort sort = switch (normalizedOrder) {
            case "date" -> Sort.by(Sort.Order.asc("date"), Sort.Order.asc("id"));
            case "price_asc" -> Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));
            case "price_desc" -> Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id"));
            default -> throw new BusinessException("Invalid order");
        };
        Specification<Event> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.greaterThanOrEqualTo(root.get("date"), OffsetDateTime.now(clock)));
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
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<Event> results = repository.findAll(spec, PageRequest.of(page, size, sort));
        return new PageResponse<>(results.map(this::summary).getContent(), results.getNumber(), results.getSize(),
                results.getTotalElements(), results.getTotalPages(), results.isLast());
    }

    public List<String> cities() { return repository.findUpcomingCities(OffsetDateTime.now(clock)); }

    public EventPublicDetailDTO detail(String slug) {
        Event event = repository.findBySlug(slug).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        return new EventPublicDetailDTO(event.getId(), event.getSlug(), event.getTitle(), event.getDescription(), event.getCategory(),
                event.getRemote(), event.getStatus(clock), event.getDate(), address(event), cents(event), false);
    }

    private EventSummaryDTO summary(Event e) {
        return new EventSummaryDTO(e.getId(), e.getSlug(), e.getTitle(), e.getCategory(), e.getRemote(),
                e.getAddress() == null ? null : e.getAddress().getCity(), e.getAddress() == null ? null : e.getAddress().getVenueName(),
                e.getDate(), cents(e), false);
    }
    private EventPublicDetailDTO.PublicAddress address(Event e) {
        if (e.getRemote() || e.getAddress() == null) return null;
        var a = e.getAddress();
        return new EventPublicDetailDTO.PublicAddress(a.getVenueName(), a.getAddressLine(), a.getCity(), a.getUf());
    }
    private long cents(Event e) { return e.getPrice().movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact(); }
}
